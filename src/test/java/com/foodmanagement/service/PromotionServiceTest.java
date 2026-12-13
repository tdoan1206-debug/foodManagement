package com.foodmanagement.service;

import com.foodmanagement.dao.PromotionDeleteResult;
import com.foodmanagement.dao.PromotionRepository;
import com.foodmanagement.model.Promotion;
import com.foodmanagement.security.PasswordHasher;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class PromotionServiceTest {
    private static final LocalDateTime START = LocalDateTime.of(2030, 1, 1, 9, 0);
    private static final LocalDateTime END = LocalDateTime.of(2030, 1, 2, 9, 0);

    @Test
    void adminCanCreateReadUpdateToggleAndDeleteAnUnreferencedPromotion() throws Exception {
        Fixture fixture = new Fixture();
        fixture.admin();

        Promotion created = fixture.service.create("  Ưu đãi trưa  ", new BigDecimal("7.5"), START, END, true);
        assertEquals("Ưu đãi trưa", created.name());
        assertEquals(new BigDecimal("7.50"), created.discountPercent());
        assertTrue(created.active());
        assertEquals(created, fixture.service.findById(created.id()).orElseThrow());
        assertTrue(fixture.service.findAll().contains(created));

        assertDoesNotThrow(() -> fixture.service.update(created.id(), created.name(), new BigDecimal("100.00"),
                START.plusDays(1), END.plusDays(1), true), "Keeping the current name must be permitted");
        Promotion updated = fixture.service.findById(created.id()).orElseThrow();
        assertEquals(new BigDecimal("100.00"), updated.discountPercent());
        assertEquals(START.plusDays(1), updated.startsAt());
        assertEquals(END.plusDays(1), updated.endsAt());

        fixture.service.setActive(created.id(), false);
        assertFalse(fixture.service.findById(created.id()).orElseThrow().active());
        fixture.service.setActive(created.id(), true);
        assertTrue(fixture.service.findById(created.id()).orElseThrow().active());
        fixture.service.delete(created.id());
        assertTrue(fixture.service.findById(created.id()).isEmpty());
    }

    @Test
    void validatesNameDiscountAndDateLimitsWithoutRoundingInput() throws Exception {
        Fixture fixture = new Fixture();
        fixture.admin();

        assertThrows(BusinessException.class,
                () -> fixture.service.create("  ", BigDecimal.ONE, START, END, true));
        assertThrows(BusinessException.class,
                () -> fixture.service.create("x".repeat(101), BigDecimal.ONE, START, END, true));
        assertThrows(BusinessException.class,
                () -> fixture.service.create("Thiếu tỷ lệ", null, START, END, true));
        assertThrows(BusinessException.class,
                () -> fixture.service.create("Không giảm", BigDecimal.ZERO, START, END, true));
        assertThrows(BusinessException.class,
                () -> fixture.service.create("Giảm âm", new BigDecimal("-0.01"), START, END, true));
        assertThrows(BusinessException.class,
                () -> fixture.service.create("Vượt mức", new BigDecimal("100.01"), START, END, true));
        assertThrows(BusinessException.class,
                () -> fixture.service.create("Sai scale", new BigDecimal("5.001"), START, END, true));
        assertThrows(BusinessException.class,
                () -> fixture.service.create("Thiếu bắt đầu", BigDecimal.ONE, null, END, true));
        assertThrows(BusinessException.class,
                () -> fixture.service.create("Thiếu kết thúc", BigDecimal.ONE, START, null, true));
        assertThrows(BusinessException.class,
                () -> fixture.service.create("Cùng thời điểm", BigDecimal.ONE, START, START, true));
        assertThrows(BusinessException.class,
                () -> fixture.service.create("Ngược thời gian", BigDecimal.ONE, END, START, true));

        assertEquals(new BigDecimal("0.01"), fixture.service.create("Mức thấp nhất", new BigDecimal("0.01"),
                START, END, false).discountPercent());
        assertEquals(new BigDecimal("100.00"), fixture.service.create("Mức cao nhất", new BigDecimal("100"),
                START, END, true).discountPercent());
        Promotion future = fixture.service.create("Lịch tương lai", BigDecimal.ONE, END.plusDays(1),
                END.plusDays(2), true);
        assertEquals(END.plusDays(1), future.startsAt());
    }

    @Test
    void duplicateNamesAreRejectedForCreateAndUpdateIncludingDatabaseRace() throws Exception {
        Fixture fixture = new Fixture();
        fixture.admin();
        Promotion first = fixture.service.create("Khuyến mại A", BigDecimal.ONE, START, END, true);
        Promotion second = fixture.service.create("Khuyến mại B", BigDecimal.ONE, START, END, true);

        BusinessException duplicateCreate = assertThrows(BusinessException.class,
                () -> fixture.service.create("  Khuyến mại A  ", BigDecimal.ONE, START, END, true));
        assertEquals("Tên khuyến mại đã tồn tại.", duplicateCreate.getMessage());
        assertThrows(BusinessException.class,
                () -> fixture.service.update(second.id(), first.name(), BigDecimal.ONE, START, END, true));

        fixture.promotions.createFailure = new SQLException("duplicate key", "23000", 1062);
        BusinessException concurrentDuplicate = assertThrows(BusinessException.class,
                () -> fixture.service.create("Khuyến mại đồng thời", BigDecimal.ONE, START, END, true));
        assertEquals("Tên khuyến mại đã tồn tại.", concurrentDuplicate.getMessage());
    }

    @Test
    void onlyCurrentActiveAdminCanUsePromotionManagementOperations() throws Exception {
        Fixture fixture = new Fixture();
        assertThrows(SecurityException.class, fixture.service::findAll);
        assertThrows(SecurityException.class,
                () -> fixture.service.create("Không phiên", BigDecimal.ONE, START, END, true));

        fixture.sessions.start(new UserSession(2, "staff", "Nhân viên demo", RoleCode.STAFF));
        assertThrows(SecurityException.class, fixture.service::findAll);
        assertThrows(SecurityException.class, () -> fixture.service.findById(1));
        assertThrows(SecurityException.class,
                () -> fixture.service.create("Staff", BigDecimal.ONE, START, END, true));
        assertThrows(SecurityException.class,
                () -> fixture.service.update(1, "Staff", BigDecimal.ONE, START, END, true));
        assertThrows(SecurityException.class, () -> fixture.service.setActive(1, false));
        assertThrows(SecurityException.class, () -> fixture.service.delete(1));

        fixture.sessions.end();
        fixture.admin();
        fixture.accounts.add(4, 1, "second_admin", "Admin@123", "Quản trị khác", true);
        fixture.accounts.setActive(1, false, 4);
        assertThrows(SecurityException.class, fixture.service::findAll);
        assertTrue(fixture.sessions.current().isEmpty(), "A stale admin session must be invalidated");
    }

    @Test
    void referencedPromotionCannotBeDeletedAndDatabaseForeignKeyRaceIsActionable() throws Exception {
        Fixture fixture = new Fixture();
        fixture.admin();
        Promotion promotion = fixture.service.create("Đang được gán", BigDecimal.ONE, START, END, true);
        fixture.promotions.referenced.add(promotion.id());

        BusinessException referenced = assertThrows(BusinessException.class,
                () -> fixture.service.delete(promotion.id()));
        assertTrue(referenced.getMessage().contains("đang tham chiếu"));

        fixture.service.setActive(promotion.id(), false);
        assertTrue(fixture.promotions.referenced.contains(promotion.id()),
                "Deactivation must not detach the food reference");

        fixture.promotions.referenced.remove(promotion.id());
        fixture.promotions.deleteResult = PromotionDeleteResult.REFERENCED;
        BusinessException concurrentReference = assertThrows(BusinessException.class,
                () -> fixture.service.delete(promotion.id()));
        assertTrue(concurrentReference.getMessage().contains("đang tham chiếu"));

        fixture.promotions.deleteFailure = new SQLException("foreign key reference race", "23000", 1451);
        BusinessException foreignKeyRace = assertThrows(BusinessException.class,
                () -> fixture.service.delete(promotion.id()));
        assertTrue(foreignKeyRace.getMessage().contains("đang tham chiếu"));
    }

    @Test
    void databaseLockErrorsTellTheOperatorToRetry() throws Exception {
        Fixture fixture = new Fixture();
        fixture.admin();
        fixture.promotions.createFailure = new SQLException("lock wait timeout", "HY000", 1205);
        BusinessException timeout = assertThrows(BusinessException.class,
                () -> fixture.service.create("Khóa", BigDecimal.ONE, START, END, true));
        assertEquals("Dữ liệu đang được cập nhật đồng thời. Vui lòng thử lại.", timeout.getMessage());
    }

    @Test
    void effectiveWindowIncludesStartExcludesEndAndRequiresActiveFlag() {
        Promotion active = new Promotion(1, "Có hiệu lực", BigDecimal.TEN, START, END, true);
        assertFalse(active.isUsableAt(START.minusNanos(1)));
        assertTrue(active.isUsableAt(START));
        assertTrue(active.isUsableAt(END.minusNanos(1)));
        assertFalse(active.isUsableAt(END));
        assertFalse(new Promotion(2, "Ngừng", BigDecimal.TEN, START, END, false).isUsableAt(START));
    }

    private static final class Fixture {
        final AuthenticationServiceTest.MemoryAccounts accounts = new AuthenticationServiceTest.MemoryAccounts(
                new PasswordHasher());
        final SessionManager sessions = new SessionManager();
        final MemoryPromotions promotions = new MemoryPromotions();
        final PromotionService service = new PromotionService(promotions, accounts, sessions);

        void admin() {
            sessions.start(new UserSession(1, "admin", "Quản trị demo", RoleCode.ADMIN));
        }
    }

    private static final class MemoryPromotions implements PromotionRepository {
        final Map<Long, Promotion> rows = new LinkedHashMap<>();
        final java.util.Set<Long> referenced = new java.util.HashSet<>();
        long nextId = 1;
        SQLException createFailure;
        SQLException deleteFailure;
        PromotionDeleteResult deleteResult;

        @Override public List<Promotion> findAll() { return List.copyOf(rows.values()); }
        @Override public List<Promotion> findUsableNow() { return rows.values().stream()
                .filter(row -> row.isUsableAt(LocalDateTime.now())).toList(); }
        @Override public Optional<Promotion> findById(long id) { return Optional.ofNullable(rows.get(id)); }
        @Override public boolean isUsableNow(long id) {
            return findById(id).map(row -> row.isUsableAt(LocalDateTime.now())).orElse(false);
        }
        @Override public boolean nameExists(String name, Long exceptId) {
            return rows.values().stream().anyMatch(row -> !java.util.Objects.equals(row.id(), exceptId)
                    && row.name().equalsIgnoreCase(name));
        }
        @Override public long create(String name, BigDecimal discountPercent, LocalDateTime startsAt,
                                     LocalDateTime endsAt, boolean active) throws SQLException {
            if (createFailure != null) throw createFailure;
            long id = nextId++;
            rows.put(id, new Promotion(id, name, discountPercent, startsAt, endsAt, active));
            return id;
        }
        @Override public boolean update(long id, String name, BigDecimal discountPercent, LocalDateTime startsAt,
                                        LocalDateTime endsAt, boolean active) {
            if (!rows.containsKey(id)) return false;
            rows.put(id, new Promotion(id, name, discountPercent, startsAt, endsAt, active));
            return true;
        }
        @Override public boolean setActive(long id, boolean active) {
            Promotion old = rows.get(id);
            if (old == null) return false;
            rows.put(id, new Promotion(id, old.name(), old.discountPercent(), old.startsAt(), old.endsAt(), active));
            return true;
        }
        @Override public boolean hasFoods(long id) { return referenced.contains(id); }
        @Override public PromotionDeleteResult deleteIfUnreferenced(long id) throws SQLException {
            if (deleteFailure != null) throw deleteFailure;
            if (deleteResult != null) return deleteResult;
            if (!rows.containsKey(id)) return PromotionDeleteResult.NOT_FOUND;
            if (referenced.contains(id)) return PromotionDeleteResult.REFERENCED;
            rows.remove(id);
            return PromotionDeleteResult.DELETED;
        }
    }
}

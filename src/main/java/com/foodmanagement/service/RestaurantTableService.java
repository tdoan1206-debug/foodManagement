package com.foodmanagement.service;

import com.foodmanagement.dao.AccountRepository;
import com.foodmanagement.dao.RestaurantTableDeleteResult;
import com.foodmanagement.dao.RestaurantTableRepository;
import com.foodmanagement.dao.RestaurantTableStateChangeResult;
import com.foodmanagement.dao.RestaurantTableUpdateResult;
import com.foodmanagement.model.RestaurantTable;
import com.foodmanagement.model.RestaurantTableStatus;
import com.foodmanagement.model.UserAccountDetails;
import com.foodmanagement.security.RoleCode;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Table queries, validation, authorization, and lifecycle rules. */
public final class RestaurantTableService {
    private static final int NAME_MAX_LENGTH = 50;
    private static final int NOTE_MAX_LENGTH = 255;

    private final RestaurantTableRepository tables;
    private final AccountRepository accounts;
    private final SessionManager sessions;

    public RestaurantTableService(RestaurantTableRepository tables, AccountRepository accounts,
                                  SessionManager sessions) {
        this.tables = tables;
        this.accounts = accounts;
        this.sessions = sessions;
    }

    /** ADMIN and STAFF may view the complete board, including inactive tables and reported inconsistencies. */
    public List<RestaurantTable> findAll() throws SQLException {
        requireActiveSession();
        return tables.findAll();
    }

    public Optional<RestaurantTable> findById(long id) throws SQLException {
        requireActiveSession();
        validateId(id);
        return tables.findById(id);
    }

    public List<RestaurantTable> search(String name, RestaurantTableStatus status) throws SQLException {
        requireActiveSession();
        String query = name == null ? null : name.strip();
        return tables.search(query == null || query.isEmpty() ? null : query, status);
    }

    public List<RestaurantTable> findStatusInconsistencies() throws SQLException {
        requireActiveSession();
        return tables.findStatusInconsistencies();
    }

    public RestaurantTable create(String name, int capacity, String note) throws SQLException {
        requireActiveAdmin();
        String validName = validateName(name);
        int validCapacity = validateCapacity(capacity);
        String validNote = validateNote(note);
        if (tables.nameExists(validName, null)) throw duplicateName();
        try {
            long id = tables.create(validName, validCapacity, validNote);
            return tables.findById(id).orElseThrow(() -> new SQLException("Không tìm thấy bàn vừa tạo."));
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    public RestaurantTable update(long id, String name, int capacity, String note) throws SQLException {
        requireActiveAdmin();
        validateId(id);
        String validName = validateName(name);
        int validCapacity = validateCapacity(capacity);
        String validNote = validateNote(note);
        if (tables.findById(id).isEmpty()) throw new BusinessException("Không tìm thấy bàn cần cập nhật.");
        if (tables.nameExists(validName, id)) throw duplicateName();
        try {
            RestaurantTableUpdateResult result = tables.updateDetails(id, validName, validCapacity, validNote);
            switch (result) {
                case NOT_FOUND -> throw new BusinessException("Bàn vừa bị xóa. Vui lòng tải lại danh sách.");
                case INACTIVE_WITH_OPEN_ORDER -> throw inconsistentTable();
                case UPDATED -> { }
            }
            return tables.findById(id).orElseThrow(() -> new BusinessException(
                    "Bàn vừa bị xóa. Vui lòng tải lại danh sách."));
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    public void deactivate(long id) throws SQLException {
        requireActiveAdmin();
        validateId(id);
        try {
            applyStateChange(tables.deactivate(id), "ngừng sử dụng");
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    public void activate(long id) throws SQLException {
        requireActiveAdmin();
        validateId(id);
        try {
            applyStateChange(tables.activate(id), "kích hoạt");
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    public void delete(long id) throws SQLException {
        requireActiveAdmin();
        validateId(id);
        try {
            switch (tables.deleteIfUnused(id)) {
                case DELETED -> { }
                case NOT_FOUND -> throw new BusinessException("Không tìm thấy bàn cần xóa.");
                case HAS_OPEN_ORDER -> throw new BusinessException(
                        "Không thể xóa bàn đang có đơn phục vụ. Hãy kiểm tra đơn đang mở.");
                case INACTIVE_WITH_OPEN_ORDER -> throw inconsistentTable();
                case HAS_ORDER_HISTORY -> throw referencedTable();
            }
        } catch (SQLException exception) {
            if (hasError(exception, 1451)) throw referencedTable();
            throw translate(exception);
        }
    }

    private UserSession requireActiveAdmin() throws SQLException {
        UserSession session = requireActiveSession();
        if (session.role() != RoleCode.ADMIN) {
            throw new SecurityException("Bạn không có quyền thay đổi thông tin bàn.");
        }
        return session;
    }

    private UserSession requireActiveSession() throws SQLException {
        UserSession session = sessions.requireSession();
        UserAccountDetails current = accounts.findById(session.accountId()).orElse(null);
        if (current == null || !current.user().active()
                || !session.role().name().equals(current.role().code())) {
            sessions.endIfCurrent(session);
            throw new SecurityException("Tài khoản hoặc quyền truy cập đã thay đổi. Vui lòng đăng nhập lại.");
        }
        sessions.requireCurrent(session);
        return session;
    }

    private static String validateName(String name) {
        String value = name == null ? "" : name.strip();
        int length = value.codePointCount(0, value.length());
        if (length == 0) throw new BusinessException("Tên bàn là bắt buộc.");
        if (length > NAME_MAX_LENGTH) throw new BusinessException("Tên bàn không được vượt quá 50 ký tự.");
        return value;
    }

    private static int validateCapacity(int capacity) {
        if (capacity < 1 || capacity > 100) {
            throw new BusinessException("Sức chứa phải nằm trong khoảng từ 1 đến 100 người.");
        }
        return capacity;
    }

    private static String validateNote(String note) {
        if (note == null || note.isBlank()) return null;
        String value = note.strip();
        if (value.codePointCount(0, value.length()) > NOTE_MAX_LENGTH) {
            throw new BusinessException("Ghi chú không được vượt quá 255 ký tự.");
        }
        return value;
    }

    private static void validateId(long id) {
        if (id <= 0) throw new BusinessException("Mã bàn không hợp lệ.");
    }

    private static void applyStateChange(RestaurantTableStateChangeResult result, String action)
            throws BusinessException {
        switch (result) {
            case CHANGED, ALREADY_IN_STATE -> { }
            case NOT_FOUND -> throw new BusinessException("Không tìm thấy bàn cần " + action + ".");
            case HAS_OPEN_ORDER -> throw new BusinessException(
                    "Không thể ngừng sử dụng bàn vì bàn đang có đơn phục vụ.");
            case INACTIVE_WITH_OPEN_ORDER -> throw inconsistentTable();
        }
    }

    private static BusinessException duplicateName() {
        return new BusinessException("Tên bàn đã tồn tại.");
    }

    private static BusinessException inconsistentTable() {
        return new BusinessException("Dữ liệu bàn bất nhất: bàn đang ngừng hoạt động nhưng vẫn có đơn OPEN. "
                + "Không tự động thay đổi dữ liệu; vui lòng kiểm tra đơn hàng.");
    }

    private static BusinessException referencedTable() {
        return new BusinessException("Không thể xóa bàn vì đã có đơn hàng tham chiếu. "
                + "Hãy ngừng sử dụng bàn để bảo toàn lịch sử.");
    }

    private static RuntimeException translate(SQLException exception) throws SQLException {
        if (hasError(exception, 1062)) return duplicateName();
        if (hasError(exception, 1451)) return referencedTable();
        if (hasError(exception, 1452)) {
            return new BusinessException("Không thể hoàn tất thao tác vì dữ liệu tham chiếu không còn tồn tại. "
                    + "Vui lòng tải lại dữ liệu.");
        }
        if (hasError(exception, 1205) || hasError(exception, 1213)) {
            return new BusinessException("Dữ liệu bàn đang được cập nhật đồng thời. Vui lòng tải lại rồi thử lại.");
        }
        throw exception;
    }

    private static boolean hasError(SQLException exception, int errorCode) {
        for (SQLException current = exception; current != null; current = current.getNextException()) {
            if (current.getErrorCode() == errorCode) return true;
            for (Throwable cause = current.getCause(); cause != null; cause = cause.getCause()) {
                if (cause instanceof SQLException nested && nested.getErrorCode() == errorCode) return true;
            }
        }
        return false;
    }
}

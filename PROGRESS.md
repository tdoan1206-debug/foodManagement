# Ngày 9 — Prompt 4 — Tài liệu và nghiệm thu cuối

Đã cập nhật README, kế hoạch 11 ngày, kiến trúc AI, use case chatbot/POS, UI/UX backlog và phần tổng kết này. `docs/erd.md` được đối chiếu với schema và giữ nguyên vì không có thay đổi cấu trúc database trong Ngày 9.

- Ngày 9 gồm Gemini Interactions API (`gemini-3.1-flash-lite` mặc định), backend gợi ý, chatbot JavaFX, local fallback, xác thực dữ liệu và transaction POS; người dùng xác nhận nghiệm thu thủ công Prompt 2.3 10/10, 2.4 12/12, 2.5 14/14. Smoke test Gemini là do người dùng xác nhận riêng; automated tests dùng fake AI và gọi Gemini thật 0 lần.
- Kết quả kế thừa Prompt 3.3: compile 153 source files thành công; 297 tests full integration PASS, 0 failure/error/skip; trước/sau 18/18 fingerprint khớp; `INV-2098` và `INV-131` nguyên vẹn; fixture được dọn. Baseline DB được ghi như snapshot nghiệm thu, không phải seed bắt buộc. `AUTO_INCREMENT` không đo riêng trước/sau.
- Giữ lịch sử Prompt 3.1 bị chặn do sandbox JDBC; Prompt 3.2 khôi phục probe read-only ngoài sandbox; Prompt 3.3 chạy full regression ngoài sandbox. Không viết lại những lượt blocked thành thành công ngay từ đầu.
- Tài liệu ghi rõ cấu hình key/model, model override, test-database profile, fallback trên PowerShell process, kịch bản demo, giới hạn runtime, bảo mật, dị ứng/chế độ ăn, phân quyền, flow Gemini/fallback/POS và backlog Ngày 10. Quota/model availability tùy chính sách provider; không cam kết miễn phí.
- `REQUIREMENTS.md` giữ nguyên hash `BACEADF11B1B7656F945C0C09E198A2014A0EA6EE18A7E8F3C69DB87765F1482`; file có diff sẵn của người dùng, không được stage hoặc commit. Chưa triển khai Ngày 10.

# Ngày 9 — Prompt 3.3 — Hoàn tất full regression

**Kết luận Prompt 3 / 3.1 / 3.2 / 3.3: PASS WITH WARNINGS.** Full regression hoàn tất sau khi baseline test 144 hàng được người dùng chấp thuận; `INV-131` được giữ nguyên. Review trước đó giữ nguyên ba sửa lỗi Prompt 3. Không gọi Gemini thật.

- Trước test: fingerprint 18/18 khớp Prompt 3.2; main 170 hàng, 37 PAID, 2 OPEN, doanh thu 2.531.800.00; test 144 hàng, 31 PAID, 0 OPEN, doanh thu 2.151.000.00. `INV-2098` và `INV-131` cùng các dòng chi tiết đã được đọc trực tiếp và đúng baseline. Grants/principals đúng schema. Không có tiến trình JavaFX/FoodManagement đang chạy.
- Rà soát assumption: test thống kê/dashboard so sánh kết quả với fixture hoặc trạng thái DB đang đọc, không hardcode 141 hàng / 30 invoices / doanh thu cũ / order 131 OPEN. Test POS tạo bàn/đơn fixture riêng và dọn theo ID; test seed riêng vẫn kiểm tra file seed. Không đổi seed, schema hay assertion.
- Mở rộng duy nhất `src/test/java/com/foodmanagement/dao/AIRecommendationIntegrationTest.java`: fake provider có cấu hình thiếu key dẫn tới local fallback; đọc menu DB thật, kiểm tra source/ngân sách; tạo preview; chọn bàn active không có OPEN order; xác nhận qua `RecommendationOrderService`; truy vấn lại xác nhận transaction đã ghi đúng bàn, order OPEN, food IDs, quantity, snapshot unit price và không có invoice. `finally` xóa chi tiết theo đúng order fixture ID rồi chỉ xóa order fixture đang OPEN, trước khi dọn food/promotion fixture. Test này PASS trong full suite, chứng minh ghi thật và cleanup.
- Transaction/rollback coverage hiện có được chạy lại: atomic combo, rollback sau dòng đã ghi, stale price/promotion, session guard, operation UUID, concurrency một OPEN order/bàn và không tạo invoice đều PASS trong `OrderItemAddIntegrationTest` 26/26; invoice, statistics, table, order, FXML và POS UI integration cũng PASS.
- `mvn -o clean compile`: BUILD SUCCESS, 153 main sources.
- `mvn -o test`: 297 tests, 206 PASS, 0 failure, 0 error, 91 skipped (integration opt-in).
- `mvn -o '-Dfoodmanagement.integrationTest=true' test` ngoài sandbox: **297 tests, 297 PASS, 0 failure, 0 error, 0 skipped**, BUILD SUCCESS. Gemini API thật: 0 lời gọi.
- Sau test, probe ngoài sandbox cùng Connector/J 9.1.0/serializer chụp fingerprint mới và so trực tiếp output trước/sau: **18/18 khớp**. Main vẫn 170 / 39 orders / 44 details / 37 invoices / 37 PAID / 2 OPEN / 2.531.800 VNĐ; test vẫn 144 / 31 orders / 33 details / 31 invoices / 31 PAID / 0 OPEN / 2.151.000 VNĐ. Không còn fixture; không cần cleanup bổ sung.
- Sau test, `INV-2098` vẫn invoice 473/order 2098/Bàn 06/PAID/CASH, subtotal 154.000, discount 13.200, total 140.800 VNĐ; details 1225 (food 1 ×2, 55.000) và 1226 (food 16 ×2, 22.000). `INV-131` vẫn invoice 1244/order 131/Bàn 07/PAID/TRANSFER_SIMULATED, subtotal 155.000, discount 7.000, total 148.000 VNĐ; details 131 (food 1 ×1, 55.000, note “Ít cay”), 2081 (food 9 ×2, 35.000), 2082 (food 17 ×2, 15.000). Main không chứa INV-131; test không chứa INV-2098.
- Giữ cảnh báo lịch sử hash promotions: hiện khớp Prompt 2.5/3 (`…ed91`), giá trị Prompt 2.4.1 (`…ed71`) nhiều khả năng là lỗi chép nhưng chưa thể chứng minh do thiếu snapshot thô. Foods được đối chiếu bằng Connector/J 9.1.0 như đã chốt.
- Giới hạn còn lại: heuristic nhóm món theo tên danh mục; fallback cần DB; tối đa 8 khách/30 ứng viên/3 gợi ý; dị ứng/thành phần chưa có metadata xác minh; idempotency trong tiến trình; JavaFX cảnh báo unnamed module/deprecated/unchecked. Đây là warnings/backlog, không chặn full regression.
- `REQUIREMENTS.md` giữ nguyên hash `BACEADF11B1B7656F945C0C09E198A2014A0EA6EE18A7E8F3C69DB87765F1482`. Chưa commit/push, chưa bắt đầu Prompt 4.

# Ngày 9 — Prompt 3.2 — Khôi phục kết nối kiểm thử MySQL

**Kết quả tại Prompt 3.2: PASS cho xác minh read-only.** Dùng quyền chạy Java ngoài sandbox với Connector/J 9.1.0. Mỗi tiến trình probe bị giới hạn 20 giây; JDBC connection timeout 5 giây, socket/network timeout 8 giây và query timeout 5 giây. Prompt 3.2 không chạy integration, không gọi Gemini, không ghi DB. Prompt 3.3 sau đó hoàn tất full regression như mục trên.

- Kết nối main: `SELECT DATABASE()`=`food_management`, `CURRENT_USER()`=`food_app@localhost`; grants gồm `USAGE ON *.*` và `ALL PRIVILEGES ON food_management.*`.
- Kết nối test: `SELECT DATABASE()`=`food_management_test`, `CURRENT_USER()`=`food_test@localhost`; grants gồm `USAGE ON *.*` và `ALL PRIVILEGES ON food_management_test.*`. Không dùng root; credential không được in.
- Counts/summary khớp: main 170 hàng, 37 invoice/PAID, 2 OPEN, doanh thu 2.531.800.00; test 144 hàng, 31 invoice/PAID, 0 OPEN, doanh thu 2.151.000.00.
- Truy vấn riêng main xác nhận invoice 473 / `INV-2098`, order 2098, Bàn 06, PAID, subtotal 154.000, discount 13.200, total 140.800 VNĐ, CASH; chi tiết order giữ 2 Cơm gà nướng ×55.000 và 2 Trà tắc ×22.000. Test DB không có `INV-2098`, như mong đợi.
- Truy vấn riêng test xác nhận invoice 1244 / `INV-131`, order 131, Bàn 07, PAID, subtotal 155.000, discount 7.000, total 148.000 VNĐ, TRANSFER_SIMULATED; chi tiết giữ Cơm gà nướng ×1 (55.000, “Ít cay”), Gỏi cuốn tôm thịt ×2 (35.000), Nước suối ×2 (15.000). Main DB không có `INV-131`.
- Fingerprint cả 9 bảng của hai DB khớp chính xác snapshot Prompt 3 sau khi dùng cùng serializer của `InvoiceDaoIntegrationTest.snapshot()` (null marker + độ dài 4-byte big-endian + UTF-8; Connector/J 9.1.0):

| Bảng | Main rows / SHA-256 | Test rows / SHA-256 |
|---|---|---|
| roles | 2 / `cffe0cd7ede14846f21c6e9920d5b40d3587b552cc8a62a9094ec63afcff7896` | 2 / `cffe0cd7ede14846f21c6e9920d5b40d3587b552cc8a62a9094ec63afcff7896` |
| users | 4 / `9e67eff18749c7f895b2485a7ca12202b1cf6c73aeffbb8713e531a28cb3c468` | 4 / `58d912e28e2f746694a78c5f15e47230bd3739a62ead2f5aca1d84aef7d4e83a` |
| restaurant_tables | 12 / `70d1e17401bd20c4240e1f45dc15dc8c82c7ff57cf1b31c8bf1e4b99d53460bd` | 12 / `4bd05e87774ef9a1fa16f231a10d9fbeaec7d05667156130da5569f5afd340d2` |
| categories | 5 / `a650ad0d10749e7f3b261154d226f0965d1040899395341f01993521098d1a72` | 5 / `cfa998520645e8ce7892e2d866a6e89223d26b41681c510de348bb4f3f46b242` |
| promotions | 3 / `02277d9d30ad3a4e0bb55f04586b5aeac72796f60fbf7657c831d6ec05e766bf` | 2 / `3480f2996723535568d0e41ed3e7477afd9adf8cbafbaccb1dd42bd63f14ed91` |
| foods | 24 / `ac8697d6544d217baeec4954aeb51655b0f83b1c5a7a43e074b613fd4fe3a8b2` | 24 / `dbf27a25abb8abd209a61065b36a7605b135eabd6b2e3b27690a42779832c26b` |
| orders | 39 / `165ee0e5e489dd6e892c8329ea9048c080a3454f2d011cabdf630c2a4edca620` | 31 / `b20ac82c23d13dab480fbd886e1221239065eef4ce1f23a97694d994e0c4fc7d` |
| order_details | 44 / `9a0fb869d42fa97a8ffa9dd8dbecb6b6d9ca5b51fdf58bd903cd09f9453baf8a` | 33 / `1a657810d5ab48929823542bebc2160c1374af5f49f5c27ac0889f989515a960` |
| invoices | 37 / `70b5ef2d63067c40e589a96524a07280d96e94ba181e1a5ca15ea78ff7d5b9c9` | 31 / `a034fc16e7c921164e361dc3ec613bf423faca18c9ea9c9265e301c125c8dc9d` |

- Bất nhất promotions lịch sử vẫn chỉ có thể được đánh giá là nhiều khả năng lỗi chép ở Prompt 2.4.1 (`…ed71`), vì hiện tại khớp Prompt 2.5/3 (`…ed91`) và thiếu snapshot thô cũ. Hash foods hiện tại khớp các snapshot cùng Connector/J 9.1.0.
- Tại thời điểm Prompt 3.2 chưa chạy full integration theo phạm vi prompt đó. Blocker Prompt 3.1 về sau được giải quyết trong Prompt 3.3; xem báo cáo đầu tài liệu.

# Ngày 9 — Prompt 3.1 — Regression sau khi chốt baseline test

**Kết luận: BLOCKED / chưa nghiệm thu full regression.** Người dùng xác nhận order 131 / `INV-131` tại Bàn 07 là giao dịch thử nghiệm có chủ ý và yêu cầu giữ nguyên. Kế thừa baseline test mới 144 hàng từ Prompt 3; không khôi phục baseline 141 hoặc sửa/xóa giao dịch đó.

- `mvn -o clean compile`: BUILD SUCCESS, 153 source files.
- `mvn -o test`: **297 tests, 206 PASS, 0 failures, 0 errors, 91 skipped** theo chế độ integration opt-in. Đây là unit/default suite, không phải full regression.
- Test classes thuộc ba bản sửa Prompt 3 đều PASS trong suite: `LocalRecommendationEngineTest` 9/9, `AIRecommendationServiceTest` 12/12; parser/validator cùng service cũng PASS.
- Full integration chưa chạy. Probe JDBC fingerprint Connector/J 9.1.0 bị treo khi sandbox kết nối MySQL loopback ngay cả với timeout; đã dừng probe. Không thể lập fingerprint đầu vào mới hoặc xác minh riêng hai invoice trước khi test. Kiểm tra tiến trình JavaFX bằng CIM cũng bị từ chối quyền, nên không thể xác nhận chắc chắn không có app người dùng đang chạy. Để giữ điều kiện Prompt 3.1 về snapshot trước/sau, grants và không chạy đồng thời với thao tác người dùng, không mở test có thể ghi DB trong lần này. Không có integration test nào được chạy trong Prompt 3.1 và không có DB write nào do lượt này thực hiện.
- Do không có snapshot đầu vào/kết quả sau integration, chưa nghiệm thu Local Fallback→POS có transaction thật, cleanup fixture, 18 fingerprint trước/sau hoặc INV-2098/INV-131 sau regression. Dữ liệu test giữ nguyên theo xác nhận người dùng.
- `REQUIREMENTS.md` không sửa trong lượt này; hash xác nhận `BACEADF11B1B7656F945C0C09E198A2014A0EA6EE18A7E8F3C69DB87765F1482`. Không commit/push, không bắt đầu Prompt 4.

# Ngày 9 — Prompt 3 — Review tổng thể, bảo mật và regression

**Kết luận: FAIL (regression integration bị chặn bởi dữ liệu test ngoài baseline).** Phần review, compile, unit suite và các kiểm tra JavaFX chỉ đọc đã hoàn tất; không thể xác nhận tiêu chí full integration hoặc không còn fixture. Dừng tại đây để người dùng review, không bắt đầu Prompt 4.

### Nghiệm thu và giới hạn thực hiện

- Người dùng xác nhận nghiệm thu thủ công Prompt 2.5: **14/14 PASS**; người dùng nói không thêm món hoặc thanh toán trong đợt nghiệm thu đó. Đây là xác nhận thủ công của người dùng, không phải thao tác do Codex thực hiện.
- Trước khi chạy test có thể ghi, kiểm tra ban đầu cho thấy `food_management` khớp baseline Prompt 2.5 nhưng `food_management_test` đã đổi: 141→144 hàng; order details 31→33; invoices 30→31; PAID 30→31; OPEN 1→0; doanh thu 2.003.000→2.151.000 VNĐ. Orders vẫn 31. Không có row-level baseline đủ để quy nguồn thay đổi; do đó không chạy các integration test ghi dữ liệu và không sửa/xóa bản ghi không rõ nguồn.
- Thay đổi được quan sát ở test DB gồm order 131, bàn 07, `PAID`, mở lúc `2026-12-15 16:55:48`, đóng lúc `2026-12-16 19:31:12`, người tạo `nhanvien1`; invoice 1244 / `INV-131`, `TRANSFER_SIMULATED`, subtotal 155.000, giảm 7.000, tổng 148.000 VNĐ, paid lúc `2026-12-16 19:31:12`. Chi tiết hiện tại: detail 131, món 1 Cơm gà nướng ×1, 55.000 VNĐ, ghi chú “Ít cay”; detail 2081 món 9 Gỏi cuốn tôm thịt ×2, 35.000 VNĐ; detail 2082 món 17 Nước suối ×2, 15.000 VNĐ. Không có cột thời gian ở `order_details`; không thể xác định chính xác lúc thêm hai dòng hay ai đã thêm chúng. Không kết luận order này chắc chắn là thao tác nghiệm thu Prompt 2.5.
- Không chạy schema/seed/reset, không gọi Gemini thật, không ghi MySQL trong lượt review này. Hai smoke test JavaFX được chạy có chọn lọc theo luồng chỉ đọc: `AIRecommendationChatIntegrationTest` 1/1 PASS với fake AI; FXML đăng nhập/điều hướng trên test DB 1/1 PASS. Không chạy test Local Fallback→POS cần transaction/fixture.

### Review, sửa lỗi và kiểm thử an toàn

- Sửa phân nhóm món không nhận diện được: thay vì gán sai thành `MAIN`, engine dùng nhóm `UNKNOWN` và không để món đó thỏa nhóm bắt buộc.
- Sửa parser số khách để từ chối số 0, âm, thập phân, số lớn hơn giới hạn 8 và yêu cầu mơ hồ/nhiều số người; không còn âm thầm kẹp yêu cầu 9/20/100 người về 8. Thêm regression tests cho các trường hợp này và nhóm món không nhận diện.
- Sửa guard dị ứng/chế độ ăn để kiểm tra cả ngữ cảnh local query nối tiếp; câu “gợi ý món khác” không gọi Gemini khi lượt trước có yêu cầu dị ứng. Bổ sung test đảm bảo provider không được gọi.
- Test liên quan sau sửa: 24/24 PASS. Lặp `AIRecommendationServiceTest` 3 lần (12/12 mỗi lượt) và `DashboardUiTest` 2 lần (5/5 mỗi lượt), không phát sinh lỗi. `mvn -o clean compile`: BUILD SUCCESS (153 main sources). `mvn -o test`: 297 phát hiện, 206 PASS, 0 failure, 0 error, 91 skip do integration opt-in. Full integration 297 test **không chạy** vì DB test lệch baseline; đây là gate bảo vệ dữ liệu, không phải test thất bại.
- Các điểm review kiến trúc/bảo mật được xác nhận trong phạm vi source: Gemini client không có JDBC/POS/filesystem capability; gọi tối đa một lần, không retry/đổi model tự động; API key lấy từ biến môi trường và được che khỏi `toString()`/log; Structured Output được validate và Java tự tính giá; local fallback không ghi DB; API/Gemini không nhận thông tin đăng nhập hay dữ liệu hóa đơn không liên quan; dữ liệu dị ứng chưa có metadata xác minh nên hướng dẫn hỏi nhân viên.
- Profile `test-database` truyền JVM flags cho JavaFX; `DatabaseConnection` fail-closed kiểm tra URL `/food_management_test`, `SELECT DATABASE()`, từ chối `root`. Tệp cấu hình local bị ignore; không in password. Đã xác minh grants ở snapshot trước: `food_app@localhost` có quyền trên main schema; `food_test@localhost` chỉ trên test schema. Lệnh fingerprint chốt sau test bị treo khi sandbox kết nối loopback MySQL và đã dừng; không có lệnh ghi nào gửi. Vì vậy “sau” dưới đây là trạng thái đọc gần nhất đã quan sát trong cùng lượt trước các test chỉ đọc; không tuyên bố có đo DB sau suite.

### Fingerprint đọc được và baseline

Baseline là Prompt 2.5; snapshot hiện tại ban đầu bằng snapshot sau đó dùng cho các smoke test đọc-only. Mỗi hash là SHA-256 64 ký tự hex với Connector/J 9.1.0, `SELECT * ORDER BY id`, null marker, độ dài UTF-8 4 byte big-endian và UTF-8 value.

| Bảng | Main rows / hash hiện tại (baseline khớp) | Test rows / hash hiện tại (Prompt 2.5 → hiện tại) |
|---|---|---|
| roles | 2 / `cffe0cd7ede14846f21c6e9920d5b40d3587b552cc8a62a9094ec63afcff7896` | 2 / `cffe0cd7ede14846f21c6e9920d5b40d3587b552cc8a62a9094ec63afcff7896` |
| users | 4 / `9e67eff18749c7f895b2485a7ca12202b1cf6c73aeffbb8713e531a28cb3c468` | 4 / `58d912e28e2f746694a78c5f15e47230bd3739a62ead2f5aca1d84aef7d4e83a` |
| restaurant_tables | 12 / `70d1e17401bd20c4240e1f45dc15dc8c82c7ff57cf1b31c8bf1e4b99d53460bd` | 12 / `4bd05e87774ef9a1fa16f231a10d9fbeaec7d05667156130da5569f5afd340d2` |
| categories | 5 / `a650ad0d10749e7f3b261154d226f0965d1040899395341f01993521098d1a72` | 5 / `cfa998520645e8ce7892e2d866a6e89223d26b41681c510de348bb4f3f46b242` |
| promotions | 3 / `02277d9d30ad3a4e0bb55f04586b5aeac72796f60fbf7657c831d6ec05e766bf` | 2 / `3480f2996723535568d0e41ed3e7477afd9adf8cbafbaccb1dd42bd63f14ed91` |
| foods | 24 / `ac8697d6544d217baeec4954aeb51655b0f83b1c5a7a43e074b613fd4fe3a8b2` | 24 / `dbf27a25abb8abd209a61065b36a7605b135eabd6b2e3b27690a42779832c26b` |
| orders | 39 / `165ee0e5e489dd6e892c8329ea9048c080a3454f2d011cabdf630c2a4edca620` | 31 / `b20ac82c23d13dab480fbd886e1221239065eef4ce1f23a97694d994e0c4fc7d` |
| order_details | 44 / `9a0fb869d42fa97a8ffa9dd8dbecb6b6d9ca5b51fdf58bd903cd09f9453baf8a` | 33 / `1a657810d5ab48929823542bebc2160c1374af5f49f5c27ac0889f989515a960` |
| invoices | 37 / `70b5ef2d63067c40e589a96524a07280d96e94ba181e1a5ca15ea78ff7d5b9c9` | 31 / `a034fc16e7c921164e361dc3ec613bf423faca18c9ea9c9265e301c125c8dc9d` |

- Main fingerprint/summary khớp baseline đã nêu: 170 hàng; orders 39, details 44, invoices/PAID 37, OPEN 2, doanh thu 2.531.800 VNĐ. Không có bằng chứng thay đổi main. Giao dịch `INV-2098` vẫn được bảo vệ; chưa chạy được truy vấn chốt riêng trong bước đọc sau cùng do loopback connection timeout, nhưng hash toàn bộ bảng `orders`, `order_details`, `invoices` khớp baseline.
- Test DB hiện tại 144 hàng (2 roles, 4 users, 12 tables, 5 categories, 2 promotions, 24 foods, 31 orders, 33 details, 31 invoices); 31 PAID, 0 OPEN, doanh thu 2.151.000 VNĐ. Promotions hash hiện tại khớp giá trị Prompt 2.5 (`…ed91`), không khớp chữ số cuối trong báo cáo Prompt 2.4.1 (`…ed71`). Bằng chứng gợi ý lỗi chép báo cáo cũ, nhưng thiếu raw snapshot Prompt 2.4.1 để chứng minh nguyên nhân tuyệt đối. Foods hash hiện tại khớp các lần ghi nhận cùng Connector/J 9.1.0 ở Prompt 2.2/2.3/2.5; hash cũ dùng Connector/J 9.7 không thể so sánh trực tiếp.
- Không dọn `INV-131` hay bản ghi nào khác. Cần người dùng xác nhận nguồn gốc/ý định giữ hoặc cho phép dọn chính xác các dòng đã nhận diện trước khi mở lại test ghi DB.

### Giới hạn và trạng thái Git

- Không kiểm chứng được Fallback→POS transaction end-to-end, full MySQL integration, UI manual/DPI hoặc lệnh chốt fingerprint sau test. Các cảnh báo JavaFX unnamed module còn tồn tại. Phân nhóm local vẫn dựa heuristic tên danh mục; fallback cần DB; tối đa 8 khách/30 ứng viên/3 gợi ý; thành phần/dị ứng không được xác nhận khi thiếu metadata; UUID chống gửi lặp chỉ trong tiến trình.
- `REQUIREMENTS.md` không được sửa trong lượt review; SHA-256 vẫn `BACEADF11B1B7656F945C0C09E198A2014A0EA6EE18A7E8F3C69DB87765F1482` (đã có thay đổi người dùng từ trước và được giữ nguyên). `git diff --check` không phát hiện lỗi whitespace; chỉ có cảnh báo chuẩn hóa CRLF. Mã nguồn có các thay đổi Ngày 9 chưa commit và được giữ nguyên; không commit/push. Không bắt đầu Prompt 4.

# Ngày 9 — Prompt 2.5 — Bảo mật, local fallback và khả năng chịu lỗi

**Kết luận: PASS WITH WARNINGS.** Prompt 2.4: người dùng đã xác nhận 12/12 hạng mục nghiệm thu thủ công PASS. Prompt 2.4.1 đã chốt baseline mới sau giao dịch demo có chủ ý tại Bàn 06: order 2098 / invoice `INV-2098`, giữ nguyên không sửa/xóa. Baseline được người dùng nêu trong Prompt 2.5 và được xác minh lại trước/sau kiểm thử: database chính 170 hàng, 39 orders, 44 order details, 37 invoices/PAID, 2 OPEN, doanh thu 2.531.800 VNĐ; database test 141 hàng, 31 orders, 31 details, 30 invoices/PAID, 1 OPEN, doanh thu 2.003.000 VNĐ.

### Thiết kế và giới hạn

- Tích hợp deterministic `LocalRecommendationEngine` vào `AIRecommendationService` hiện tại. Không tạo chatbot/service độc lập, không gọi dịch vụ ngoài khi fallback. Fallback vẫn cần đọc menu từ MySQL; không tuyên bố ứng dụng hoạt động hoàn toàn offline.
- Fallback chạy khi thiếu/cấu hình provider sai, lỗi provider có mã kiểu (authentication, 429, 5xx/not found, network, timeout, empty/oversize/invalid response), hoặc structured output/food ID/validation nghiệp vụ không hợp lệ. Gemini được gọi tối đa một lần mỗi lượt, không retry và không đổi model tự động.
- Không fallback nếu input sai/vượt 500 Unicode code points, chưa đăng nhập/không có quyền ADMIN hoặc STAFF, logout/session đổi/hết hiệu lực, hủy/reset/dispose, request đang chạy, cooldown 3 giây, hoặc menu/database không thể xác minh. Database/menu lỗi trả lỗi an toàn và không dùng snapshot cũ.
- Local algorithm chỉ nhận tối đa 30 ứng viên hợp lệ từ FoodService/CategoryService, không hardcode món/giá/ID. Dùng parser ngân sách và ngữ cảnh tiếp nối hiện có, phân nhóm món qua tên danh mục hiện hành, lọc món/ngân sách/khuyến mại, ước tính qua `OrderPricingService` với BigDecimal, xếp hạng ổn định và giới hạn 3 phương án. Mỗi phương án tối đa các nhóm cần thiết; tối đa 8 khách; tối đa 90 phương án trung gian (30 anchors × 3 biến thể), không dò toàn bộ tổ hợp. Kết quả vẫn qua `AIRecommendationValidator` chung.
- Khuyến mại chỉ được tính theo trạng thái/thời điểm hiện tại. `RecommendationOrderService.preview()` xử lý promotion đã hết hạn như giá không khuyến mại; khi thêm vào POS tiếp tục dùng preview và transaction hiện có để xác nhận lại giá/khuyến mại. Thông tin giá trong gợi ý không bị coi là giá cố định.
- Metadata `Source` do Java xác định (`GEMINI`, `LOCAL_FALLBACK`, `NONE`); UI dùng cùng card và thêm nhãn nguồn nhỏ, không banner lỗi lớn. Thiếu key hiển thị chế độ gợi ý từ thực đơn; lỗi provider hiển thị thông báo ngắn. Yêu cầu dị ứng/chay/halal/gluten/đường/cay được chuyển sang hỏi nhân viên vì menu không có thành phần đã xác minh.

### Bảo mật, session và database launch

- API key chỉ lấy từ `GEMINI_API_KEY`; không đưa vào prompt/payload, không ghi log, `toString()` che key. Prompt builder chỉ gửi lịch sử giới hạn, món whitelist, ngân sách đã parse và nội dung user; đánh dấu menu/lịch sử/user là dữ liệu không tin cậy, không cho quyền SQL/POS/tiết lộ secrets. Không tin source do model trả về.
- Session/role được kiểm tra trước và sau provider/fallback, hội thoại gắn theo identity session và xóa khi đổi tài khoản. Cancellation hủy future; reset/logout ngăn callback muộn cập nhật ngữ cảnh. Một worker/request tại một thời điểm; cooldown áp dụng cả fallback. Không lưu hội thoại vào database.
- Profile Maven `test-database` đã được chạy và quan sát command line JavaFX child process thực tế có `-Dfoodmanagement.integrationTest=true` và `-Dfoodmanagement.testConfig=database-test.properties`. `DatabaseConnection` xác minh URL chính xác, `SELECT DATABASE(), CURRENT_USER()` và cấm root; profile fail-closed, không đổi cấu hình chạy mặc định. Lệnh dùng cho nghiệm thu test là `mvn -o -Ptest-database javafx:run`.
- Trước/sau integration: `food_app@localhost` chỉ có `USAGE ON *.*` và `ALL PRIVILEGES ON food_management.*`; `food_test@localhost` chỉ có `USAGE ON *.*` và `ALL PRIVILEGES ON food_management_test.*`. Probe fingerprint dùng Connector/J 9.1.0 và cùng serializer `InvoiceDaoIntegrationTest.snapshot()`; không chạy schema/seed/reset. Không ghi database chính.

### Kiểm thử và database fingerprint

- `mvn -o clean compile`: BUILD SUCCESS, 153 main sources.
- `mvn -o test`: 295 test, 0 failures, 0 errors, 91 skipped (integration opt-in; các test đã skip do chế độ mặc định). BUILD SUCCESS.
- `mvn -o '-Dfoodmanagement.integrationTest=true' test`: 295/295 PASS, 0 failures, 0 errors, 0 skipped. Bao gồm fallback đọc menu MySQL thật, không gọi provider khi thiếu key, xác thực giá/ngân sách, preview POS read-only, cleanup fixture và JavaFX integration. Unit/UI dùng fake AI.
- Lượt full integration đầu tiên có 2 test failure: assertion hủy future không chờ latch dù service đã hủy theo lifecycle, và integration test cũ kỳ vọng stale recommendation trả SERVICE_ERROR thay vì local fallback. Đồng bộ assertion bằng latch sự kiện hủy (không sleep, không bỏ assertion); cập nhật regression để yêu cầu fallback dùng menu mới sau khi món ngừng bán. Hai lớp test chạy lại 12/12 PASS và full regression sau đó 295/295 PASS.
- Tổng số lời gọi Gemini thật trong tất cả test: **0**. JavaFX chạy dưới test profile chỉ kiểm tra command-line propagation; không đăng nhập, không gọi Gemini, không ghi dữ liệu.

| Bảng | Main rows / SHA-256 trước = sau | Test rows / SHA-256 trước = sau |
|---|---|---|
| roles | 2 / `cffe0cd7ede14846f21c6e9920d5b40d3587b552cc8a62a9094ec63afcff7896` | 2 / `cffe0cd7ede14846f21c6e9920d5b40d3587b552cc8a62a9094ec63afcff7896` |
| users | 4 / `9e67eff18749c7f895b2485a7ca12202b1cf6c73aeffbb8713e531a28cb3c468` | 4 / `58d912e28e2f746694a78c5f15e47230bd3739a62ead2f5aca1d84aef7d4e83a` |
| restaurant_tables | 12 / `70d1e17401bd20c4240e1f45dc15dc8c82c7ff57cf1b31c8bf1e4b99d53460bd` | 12 / `4bd05e87774ef9a1fa16f231a10d9fbeaec7d05667156130da5569f5afd340d2` |
| categories | 5 / `a650ad0d10749e7f3b261154d226f0965d1040899395341f01993521098d1a72` | 5 / `cfa998520645e8ce7892e2d866a6e89223d26b41681c510de348bb4f3f46b242` |
| promotions | 3 / `02277d9d30ad3a4e0bb55f04586b5aeac72796f60fbf7657c831d6ec05e766bf` | 2 / `3480f2996723535568d0e41ed3e7477afd9adf8cbafbaccb1dd42bd63f14ed91` |
| foods | 24 / `ac8697d6544d217baeec4954aeb51655b0f83b1c5a7a43e074b613fd4fe3a8b2` | 24 / `dbf27a25abb8abd209a61065b36a7605b135eabd6b2e3b27690a42779832c26b` |
| orders | 39 / `165ee0e5e489dd6e892c8329ea9048c080a3454f2d011cabdf630c2a4edca620` | 31 / `80e3885c24289227de30b3d7982c6a943408025da2184d48334e914be2e3312c` |
| order_details | 44 / `9a0fb869d42fa97a8ffa9dd8dbecb6b6d9ca5b51fdf58bd903cd09f9453baf8a` | 31 / `431f51309a04c8c5ac3291198a7dcfb9b521778e9f3d843919b662d84e0b70b9` |
| invoices | 37 / `70b5ef2d63067c40e589a96524a07280d96e94ba181e1a5ca15ea78ff7d5b9c9` | 30 / `2a6393ace0e0d959f66284f06dbab6b899dd839bbbbc49b71dc0f7b64b9ed71f` |

### Files và nghiệm thu thủ công

- Prompt 2.5 thêm/cập nhật local engine, fallback orchestration, typed result source/failures, POS preview xử lý promotion hết hạn, source label CSS/UI, Maven `test-database` profile, cùng unit/integration/UI tests cho parser, engine, failure mapping, prompt safety, session lifecycle, fallback, POS preview và fail-closed database. Tài liệu này được cập nhật; `REQUIREMENTS.md` giữ nguyên (SHA-256 hiện tại vẫn `BACEADF11B1B7656F945C0C09E198A2014A0EA6EE18A7E8F3C69DB87765F1482`). Không đổi schema/seed.
- Đã đọc và áp dụng `$unslop` (`SKILL.md`, `references/signs.md`, `references/tokens.md`): giữ Warm Bistro Desktop, chỉ thêm nhãn nguồn muted nhỏ vào card hiện tại, không redesign.
- Nghiệm thu Gemini: chạy app bình thường bằng `mvn -o javafx:run`, gửi một yêu cầu và kiểm tra nhãn Gemini/giá thực đơn. Nghiệm thu local: trong PowerShell tiến trình riêng, bỏ `GEMINI_API_KEY` chỉ ở process đó rồi chạy `mvn -o -Ptest-database javafx:run`; yêu cầu combo và kiểm tra nhãn/thông báo, món, giá, khuyến mại, ngân sách; mở POS preview rồi Hủy. Không nhấn thêm/xác nhận hoặc thanh toán. Không xóa biến môi trường lưu lâu dài.
- Cảnh báo: phân nhóm món local dựa tên danh mục nên là heuristic; không xác nhận thành phần/dị ứng/chay/halal khi dữ liệu chưa có. Fallback không hoạt động nếu DB/menu không đọc được. JavaFX test log vẫn có cảnh báo unnamed module đã tồn tại.
- Chưa commit/push; chưa bắt đầu Prompt 3/Ngày 10. Giữ nguyên mọi chỉnh sửa Git có trước Prompt 2.5 và nội dung người dùng đang sửa trong `REQUIREMENTS.md`.

# Ngày 9 — Prompt 2.4 — Tích hợp gợi ý AI vào POS

**Kết quả kỹ thuật: PASS WITH WARNINGS.** Báo cáo ban đầu chờ nghiệm thu UI; sau đó người dùng xác nhận cả 12 hạng mục nghiệm thu thủ công Prompt 2.4 đều PASS. Ghi nhận Prompt 2.3: người dùng cũng xác nhận cả 10 hạng mục đều PASS. Các kết quả thủ công tách biệt với kiểm thử Maven/fake AI. Prompt 2.4 không gọi Gemini, không sửa `REQUIREMENTS.md`, schema hoặc seed; trạng thái chưa bắt đầu Prompt 2.5 trong báo cáo lịch sử đã được thay bằng phần nghiệm thu Prompt 2.5 ở đầu tài liệu.

### Luồng và bảo vệ nghiệp vụ

- Mỗi card gợi ý đã được backend xác thực, có danh sách món, thêm nút **Thêm vào đơn**. Bấm nút chỉ tải lại bàn/giá/khuyến mại và mở dialog; không ghi DB. Dialog không tự chọn bàn, cho bàn trống và bàn có đơn OPEN hợp lệ; bỏ bàn inactive hoặc dữ liệu OPEN không nhất quán. Hiển thị số lượng, giá đơn vị hiện tại, tên/giảm khuyến mại, tổng và cảnh báo khi giá/khuyến mại khác gợi ý.
- Giá và trạng thái khuyến mại được đọc lại. Transaction khóa promotion, food và các detail liên quan; nếu giá/khuyến mại thay đổi, trả trạng thái làm mới và mở lại preview, yêu cầu người dùng xác nhận lần nữa. Món lỗi không bị thay bằng món khác. DTO hiện không có ngân sách parser đáng tin; dialog không tuyên bố combo phù hợp ngân sách.
- `OrderService` xác thực ADMIN/STAFF và session; callback xác minh lại session ngay trước commit. Mã bàn/đơn OPEN dự kiến được gửi cùng xác nhận. Nếu bàn chuyển trạng thái hoặc đơn đổi sau preview, transaction rollback và yêu cầu tải lại.
- `OrderDao.addRecommendationToTable` dùng đúng một connection/transaction. Thứ tự khóa: table → order → category ID tăng dần → promotion ID tăng dần → food ID tăng dần → order detail ID tăng dần. Không gọi các hàm POS riêng lẻ có commit trong vòng lặp. Bàn AVAILABLE được tạo đơn và thêm combo trong cùng transaction; bàn OCCUPIED dùng đúng đơn OPEN đã xem trước. Khuyến mại vẫn động cho đến lúc thanh toán; unit price/name của dòng mới được snapshot.
- Gộp món giữ điều kiện POS hiện có: cùng food ID, tên snapshot, unit price snapshot và note `NULL`; không ghi đè ghi chú hoặc snapshot cũ. Món trùng trong combo được chuẩn hóa, tổng quantity/tiền được kiểm tra. UUID chống thao tác lặp trong tiến trình; UUID đã hoàn tất bị từ chối, operation ID mới được phép thêm lại. Nếu commit không xác định, UI không tự retry và yêu cầu tải lại.
- Thành công điều hướng đến Sales chỉ bằng thao tác đọc đơn đã commit, xác thực đúng bàn/đơn ID và reload nội dung/tổng từ DB. Điều hướng không gọi mở/tạo đơn. Lỗi route không gửi lại lệnh ghi. Không có luồng thanh toán.

### `$unslop` và kiểm thử

- Đã đọc `C:\Users\vuman\.agents\skills\unslop\SKILL.md`, `references/signs.md`, `references/tokens.md`. Giữ Warm Bistro, spacing/controls/màu hiện có; chỉ thêm dialog JavaFX gọn bên trong chatbot, không redesign sidebar/chatbot/POS, không thêm HTML/WebView hoặc CSS/FXML mới cho dialog.
- UI test fake: `AIChatUiTest` 8/8 PASS, gồm nút chỉ xuất hiện với card recommendation hợp lệ. Các kiểm thử POS database trong `OrderItemAddIntegrationTest` 26/26 PASS: thêm combo bàn trống, dùng lại đơn OCCUPIED, gộp/snapshot/note, stale bàn/giá/khuyến mại, cạnh tranh hai thao tác, chống lặp cùng operation ID nhưng cho phép thao tác mới, rollback sau khi dòng thứ hai thực sự INSERT, và rollback khi session kết thúc trước commit. Không tạo hóa đơn.
- `mvn -o clean compile`: BUILD SUCCESS. `mvn -o test`: **283 test**, 0 failures, 0 errors, **91 skipped** (integration opt-in). Lượt đầu unit có một assertion timing ở `AIRecommendationServiceTest` cancellation đã tồn tại từ trước; test được đồng bộ bằng latch theo sự kiện hủy (không dùng sleep/giảm assertion), chạy riêng 8/8 và full suite chạy lại PASS. `mvn -o '-Dfoodmanagement.integrationTest=true' test`: **283/283 PASS**, 0 skipped.
- Test tự động gọi Gemini thật: **0**. UI test không gọi Gemini; integration UI dùng fake AI. Rollback test ghi tạm trong test database rồi xác nhận DB rollback/fixture cleanup.

### Database và đối chiếu `foods`

- JDBC guard yêu cầu URL `food_management_test`, xác nhận `SELECT DATABASE(), CURRENT_USER()` là `food_management_test / food_test@localhost` và cấm root. `SHOW GRANTS` chỉ có `USAGE ON *.*` và `ALL PRIVILEGES ON food_management_test.*`; tài khoản test không được cấp database chính. Database chính được snapshot chỉ đọc bằng `food_app@localhost`.
- Fingerprint dùng cùng Connector/J 9.1 và serializer của `InvoiceDaoIntegrationTest.snapshot()` (`SELECT * ORDER BY id`, SHA-256 trên null marker, độ dài UTF-8 big-endian 4 byte, rồi chuỗi UTF-8). Snapshot trước/sau giống hệt đủ 9 bảng. Main giữ 166 hàng, 36 invoice/đơn PAID, 2 đơn OPEN, doanh thu 2.391.000 VNĐ. Test giữ 141 hàng (30 PAID, 1 OPEN, 2.003.000 VNĐ doanh thu hóa đơn).
- Soát hash lịch sử: Prompt 2.2 và Prompt 2.3 trong `PROGRESS.md` đều ghi `foods` test = `dbf27a25abb8abd209a61065b36a7605b135eabd6b2e3b27690a42779832c26b`. Snapshot hiện tại với đúng Connector/J 9.1 khớp giá trị đó trước/sau. Hash `94782c...` từng xuất hiện khi dùng helper ngoài phiên bản Connector/J 9.7; phép đo đó không dùng để kết luận dữ liệu đổi. Đây là sai khác của công cụ/driver fingerprint, không phải sai khác giữa hai báo cáo Prompt 2.2 và 2.3. Không sửa/xóa dữ liệu để ép hash.

| Bảng | Main: hàng / SHA-256 trước = sau | Test: hàng / SHA-256 trước = sau |
|---|---|---|
| roles | 2 / `cffe0cd7ede14846f21c6e9920d5b40d3587b552cc8a62a9094ec63afcff7896` | 2 / `cffe0cd7ede14846f21c6e9920d5b40d3587b552cc8a62a9094ec63afcff7896` |
| users | 4 / `9e67eff18749c7f895b2485a7ca12202b1cf6c73aeffbb8713e531a28cb3c468` | 4 / `58d912e28e2f746694a78c5f15e47230bd3739a62ead2f5aca1d84aef7d4e83a` |
| restaurant_tables | 12 / `70d1e17401bd20c4240e1f45dc15dc8c82c7ff57cf1b31c8bf1e4b99d53460bd` | 12 / `4bd05e87774ef9a1fa16f231a10d9fbeaec7d05667156130da5569f5afd340d2` |
| categories | 5 / `a650ad0d10749e7f3b261154d226f0965d1040899395341f01993521098d1a72` | 5 / `cfa998520645e8ce7892e2d866a6e89223d26b41681c510de348bb4f3f46b242` |
| promotions | 3 / `02277d9d30ad3a4e0bb55f04586b5aeac72796f60fbf7657c831d6ec05e766bf` | 2 / `3480f2996723535568d0e41ed3e7477afd9adf8cbafbaccb1dd42bd63f14ed91` |
| foods | 24 / `ac8697d6544d217baeec4954aeb51655b0f83b1c5a7a43e074b613fd4fe3a8b2` | 24 / `dbf27a25abb8abd209a61065b36a7605b135eabd6b2e3b27690a42779832c26b` |
| orders | 38 / `0f1da59ae311da4b794d5a2a503cdf3d30f0eefcf41831dfa60363d612a8c9ba` | 31 / `80e3885c24289227de30b3d7982c6a943408025da2184d48334e914be2e3312c` |
| order_details | 42 / `794d0dc21824fce5cd0c59df08737114e0b81f9b0824270df0b8713c604d1522` | 31 / `431f51309a04c8c5ac3291198a7dcfb9b521778e9f3d843919b662d84e0b70b9` |
| invoices | 36 / `0f038a6c3d4489723ecda4dbea356ea1f664c7546540a454d8f3d9e6ab319caf` | 30 / `2a6393ace0e0d959f66284f06dbab6b899dd839bbbbc49b71dc0f7b64b9ed71f` |

### Files and manual acceptance

- Prompt 2.4 changes: `src/main/java/com/foodmanagement/dao/{OrderDao,OrderRepository,RecommendationLineRequest,RecommendationOrderAddResult,RecommendationCommitGuard}.java`; `src/main/java/com/foodmanagement/service/{OrderService,RecommendationOrderService,RecommendationOrderPreview}.java`; `src/main/java/com/foodmanagement/dao/RestaurantTableDao.java`; `src/main/java/com/foodmanagement/ui/AppControllerFactory.java`; `src/main/java/com/foodmanagement/ui/controller/{AIChatController,MainController,SalesController}.java`; `src/test/java/com/foodmanagement/dao/OrderItemAddIntegrationTest.java`; `src/test/java/com/foodmanagement/ui/AIChatUiTest.java`; and cancellation synchronization in `src/test/java/com/foodmanagement/ai/AIRecommendationServiceTest.java`. No schema/seed change.
- **Cập nhật sau nghiệm thu:** người dùng xác nhận 12/12 hạng mục thủ công Prompt 2.4 PASS. Tiếp đó Prompt 2.4.1 xác định giao dịch tại Bàn 06 là demo có chủ ý và giữ nguyên order 2098 / `INV-2098`; số liệu 166/36/2 ở bảng lịch sử phía trên là baseline trước giao dịch, được thay bằng baseline mới 170/37/2 ghi ở phần Prompt 2.5 đầu tài liệu. Giao dịch và dữ liệu hiện tại không bị reset hoặc dọn.
- Cảnh báo Prompt 2.4 tại thời điểm nghiệm thu: test UI tự động không thay thế kiểm tra giao diện thủ công; người dùng sau đó đã xác nhận đầy đủ 12/12 hạng mục. Cách chạy test database được cải tiến và kiểm chứng thực tế trong Prompt 2.5 bằng Maven profile `test-database`.

# Tiến độ dự án

## Ngày 9 — Prompt 2.3 — Giao diện trợ lý AI gợi ý món ăn

**Hoàn thành kiểm thử tự động và nghiệm thu thủ công của người dùng.** Người dùng xác nhận cả 10 hạng mục nghiệm thu Prompt 2.3 đều PASS. Xác nhận thủ công này được ghi riêng, không thay thế kết quả Maven hay kiểm thử fake AI nêu dưới đây. Tạo màn hình JavaFX/FXML trong vùng nội dung chính và thêm điều hướng sidebar cho ADMIN/STAFF. Không sửa `REQUIREMENTS.md`, schema hoặc seed; không commit/push.

### Giao diện, luồng và bảo mật

- Thêm `ai-chat.fxml` và controller mỏng gọi `AIRecommendationGateway`/`AIRecommendationService`. Một service/client dùng chung cấp ứng dụng, đóng trong `Main.stop()`; không gọi JDBC hay HTTP trên JavaFX Application Thread.
- Sidebar có mục Trợ lý AI, toggle trạng thái đang chọn và vector line icon cùng bộ hiện hành. `MainController` và `AppControllerFactory` kiểm tra session và chỉ cho ADMIN/STAFF. Các mục cũ giữ nguyên; STAFF không có đường vào thống kê/quản trị từ chatbot.
- Màn hình có header, Hội thoại mới, ScrollPane, lời mở đầu/câu hỏi mẫu, TextArea, bộ đếm Unicode code point, Gửi/Dừng và trạng thái. Câu hỏi mẫu chỉ điền input. Enter gửi, Shift+Enter xuống dòng; rỗng và trên 500 code point không gửi.
- Render văn bản và DTO đã được validator/backend xác minh; không hiển thị JSON. Card tối đa ba phương án thể hiện tên món, số lượng, giá, khuyến mại và tổng bằng `InvoiceHistoryPresentation.money()`. Ngân sách không hiện vì `AIRecommendationResult` hiện không mang trường ngân sách đã phân tích; UI không tự kết luận phù hợp ngân sách. Không có nút POS.
- Lỗi backend được ánh xạ thành tiếng Việt ngắn, không đưa raw HTTP, API key, system prompt hay stack trace lên UI. Loading không khóa sidebar; Dừng hủy future backend. Callback có identity/lifecycle guard. Transcript UI và backend ở RAM, tối đa sáu lượt đã hoàn tất, được giữ khi điều hướng trong cùng session; request đang chờ bị hủy mà không xóa lượt đã hoàn tất. Hội thoại mới xóa cả UI/backend context; logout/chuyển session xóa state cũ.
- Không dùng WebView/HTML, không tự mở URL, không truyền dữ liệu nhạy cảm. Khóa API chỉ tiếp tục lấy từ `GEMINI_API_KEY`; không có ô nhập key.

### UI/UX review theo `$unslop`

- Đã đọc `C:\Users\vuman\.agents\skills\unslop\SKILL.md`, `references/signs.md` và `references/tokens.md`. Hướng thiết kế: bistro ấm, rõ ràng, thực dụng; giữ Segoe UI và màu gỗ Warm Bistro, chrome yên tĩnh, đường viền gỗ mảnh ở phản hồi trợ lý; điểm nhấn nằm ở giá/ưu đãi thật của phương án.
- Review screenshot JavaFX tại `target/ui-review/ai-chat.png`: hierarchy header → hội thoại → composer rõ; tiếng Việt xuống dòng; nội dung phương án nằm trong vùng đọc rộng; số tiền căn thẳng, có giá gốc/giảm/tổng; composer không che nội dung. Không thấy gradient, emoji, HTML, tràn ngang hoặc nút giả. Screenshot dùng fixture fake để kiểm tra hiển thị, không phải dữ liệu Gemini thật.
- Chỉ bổ sung CSS cho màn hình chatbot và một icon line mới; không redesign sidebar/dashboard hoặc CSS toàn hệ thống.

### Kiểm thử và database

- Test UI fake: 7/7 PASS — câu hỏi mẫu, Unicode 500/501, Enter/Shift+Enter, chống gửi lặp, card VNĐ, loading/cancel, hội thoại mới, callback muộn, lỗi thiếu key và chuyển session.
- Integration UI: `AIRecommendationChatIntegrationTest` 1/1 PASS trên `food_management_test`: JavaFX Controller → service thật → menu/khuyến mại DB → fake AI → validator → render UI. So sánh toàn bộ hàng `orders`, `order_details`, `invoices`, `restaurant_tables` trước/sau, không thay đổi. `FxmlSmokeIntegrationTest` điều hướng ADMIN/STAFF qua chatbot và các route cũ đều PASS.
- `mvn -o clean compile`: BUILD SUCCESS. `mvn -o test`: 275 test, 0 failure, 0 error, 84 skipped (integration opt-in). `mvn -o '-Dfoodmanagement.integrationTest=true' test`: 275 test, 0 failure, 0 error, 0 skipped. **Gemini API thật được gọi 0 lần** trong mọi test.
- Lần unit suite đầu có 1 assertion race trong test cancellation (assert đọc trạng thái trước khi fake future hoàn tất cancellation). Đổi sang latch theo sự kiện cancellation, test riêng PASS và full unit suite chạy lại PASS. Không bỏ test hoặc giảm assertion.
- Lần đầu integration trong sandbox timeout khi mở MySQL loopback. Sau đó chạy bằng quyền truy cập MySQL cục bộ; `DatabaseConnection` tiếp tục guard URL/database/principal. Kết nối kiểm tra xác nhận URL chọn `food_management`/`food_management_test`, `SELECT DATABASE(), CURRENT_USER()` là `food_management/food_app@localhost` và `food_management_test/food_test@localhost`. `SHOW GRANTS`: `food_test` chỉ có `USAGE ON *.*` và `ALL PRIVILEGES ON food_management_test.*`; tài khoản nhìn thấy **0 bảng main**.
- Fingerprint trước/sau full regression khớp chính xác cả 9 bảng. Main giữ 166 hàng, gồm 36 hóa đơn PAID, 2 đơn OPEN, doanh thu 2.391.000 VNĐ; test giữ 141 hàng. Integration fixture được dọn; không reset, chạy schema/seed hoặc ghi main.

| Bảng | Main: hàng / SHA-256 | Test: hàng / SHA-256 |
|---|---|---|
| roles | 2 / `cffe0cd7ede14846f21c6e9920d5b40d3587b552cc8a62a9094ec63afcff7896` | 2 / `cffe0cd7ede14846f21c6e9920d5b40d3587b552cc8a62a9094ec63afcff7896` |
| users | 4 / `9e67eff18749c7f895b2485a7ca12202b1cf6c73aeffbb8713e531a28cb3c468` | 4 / `58d912e28e2f746694a78c5f15e47230bd3739a62ead2f5aca1d84aef7d4e83a` |
| restaurant_tables | 12 / `70d1e17401bd20c4240e1f45dc15dc8c82c7ff57cf1b31c8bf1e4b99d53460bd` | 12 / `4bd05e87774ef9a1fa16f231a10d9fbeaec7d05667156130da5569f5afd340d2` |
| categories | 5 / `a650ad0d10749e7f3b261154d226f0965d1040899395341f01993521098d1a72` | 5 / `cfa998520645e8ce7892e2d866a6e89223d26b41681c510de348bb4f3f46b242` |
| promotions | 3 / `02277d9d30ad3a4e0bb55f04586b5aeac72796f60fbf7657c831d6ec05e766bf` | 2 / `3480f2996723535568d0e41ed3e7477afd9adf8cbafbaccb1dd42bd63f14ed91` |
| foods | 24 / `ac8697d6544d217baeec4954aeb51655b0f83b1c5a7a43e074b613fd4fe3a8b2` | 24 / `dbf27a25abb8abd209a61065b36a7605b135eabd6b2e3b27690a42779832c26b` |
| orders | 38 / `0f1da59ae311da4b794d5a2a503cdf3d30f0eefcf41831dfa60363d612a8c9ba` | 31 / `80e3885c24289227de30b3d7982c6a943408025da2184d48334e914be2e3312c` |
| order_details | 42 / `794d0dc21824fce5cd0c59df08737114e0b81f9b0824270df0b8713c604d1522` | 31 / `431f51309a04c8c5ac3291198a7dcfb9b521778e9f3d843919b662d84e0b70b9` |
| invoices | 36 / `0f038a6c3d4489723ecda4dbea356ea1f664c7546540a454d8f3d9e6ab319caf` | 30 / `2a6393ace0e0d959f66284f06dbab6b899dd839bbbbc49b71dc0f7b64b9ed71f` |

### Nghiệm thu thủ công Prompt 2.3

- Người dùng xác nhận toàn bộ 10 hạng mục nghiệm thu thủ công Prompt 2.3: PASS. Đây là nghiệm thu do người dùng thực hiện; Codex không gọi Gemini thật trong Maven test và không suy rộng kết quả đó thành kiểm chứng nguyên nhân lỗi model Gemini 3.8.

## Ngày 9 — Prompt 2.2 — Backend trợ lý AI gợi ý món ăn

**Hoàn thành, nghiệm thu kỹ thuật PASS WITH WARNINGS.** Chỉ thêm backend; chưa kết nối UI/chatbot. Model mặc định và AI Client của Prompt 2.1.2 được giữ nguyên.

### Kiến trúc và luồng xử lý

- Thêm `AIRecommendationService` làm đầu mối bất đồng bộ. `AIRecommendationRequest` nhận nội dung người dùng; `AIRecommendationResult` phân biệt câu trả lời, có gợi ý, không phù hợp, cần làm rõ, menu rỗng, lỗi, bận, cooldown, phiên hết hiệu lực và hủy. `AIRecommendationOption`/`AIRecommendedItem` chỉ mang ID và lựa chọn đã xác minh; nguồn có `AI`/`LOCAL_FALLBACK` để dành cho Prompt 2.5.
- `FoodService.findAvailableForSales()` và `CategoryService.findActiveForSales()` cấp menu đọc-only. Menu chỉ giữ ID món, tên, danh mục, mô tả, giá và ưu đãi đang hiệu lực; không chứa account, lịch sử bán, ảnh hoặc dữ liệu xác thực. `AIMenuSelector` giới hạn 30 món theo cách xác định, chấm mức liên quan/ngân sách và luân phiên qua danh mục.
- `AIPromptBuilder` đặt chỉ dẫn hệ thống trong `system_instruction` riêng của Gemini Interactions API. Phần `input` là JSON do Gson serialize, gồm riêng menu, tối đa sáu lượt lịch sử, ngân sách đã phân tích và câu hiện tại. Tên/mô tả món, lịch sử và nội dung người dùng được coi là dữ liệu không tin cậy.
- Schema Structured Outputs chỉ nhận kind/message/đề xuất, tối đa ba phương án, tám món mỗi phương án; không sinh giá, discount, SQL hay thao tác POS. `AIRecommendationValidator` kiểm tra shape, trường dư/thiếu, kiểu, giới hạn, ID trong menu gửi đi và trạng thái menu đọc lại sau khi Gemini hoàn tất. Phương án sai bị loại; không tự thay món. Khi có gợi ý, message hiển thị là câu do Java tạo, không dùng văn bản AI thô có thể mâu thuẫn giá.
- `OrderPricingService.estimate()` được dùng chung cho đơn hàng và gợi ý: BigDecimal, discount trên từng dòng, HALF_UP, giới hạn số lượng/tổng tiền hiện hành. Java tính lại giá gốc, giá sau ưu đãi và tổng theo menu mới đọc; kiểm tra lại ngân sách đã phân tích. Không tạo/sửa khuyến mại hoặc ghi order.
- `AIBudgetParser` nhận 100000, 100.000 đồng/VNĐ, 100k, 100 nghìn/ngàn; không coi số người hoặc ID món là ngân sách. Số mơ hồ yêu cầu làm rõ; ngân sách vượt giới hạn bị từ chối.
- Hội thoại ở RAM, gắn bằng identity của `UserSession`, tối đa sáu lượt hoàn chỉnh; service có clear/start-new/cancel. Listener của `SessionManager` hủy việc đang chờ và xóa context khi logout/đổi session. Quyền ADMIN/STAFF và account active/role được kiểm tra trước khi đọc menu và trước khi trả kết quả.
- Một worker daemon riêng đọc menu/kiểm tra kết quả; worker không chờ mạng. Tối đa một yêu cầu AI đang chạy toàn service; cooldown 3 giây đo bằng nano clock có thể thay thế trong test; không xếp hàng/retry. Hủy future truyền xuống request; `close()` hủy tác vụ, gỡ listener, đóng executor và client có thể đóng.
- Ví dụ unit với fake menu: AI chọn Phở (50.000đ) có ưu đãi 10%; backend trả dòng đã tính lại là tổng 45.000đ. Đây là fixture kiểm thử, không phải dữ liệu hardcode trong nghiệp vụ. Integration test tạo món/khuyến mại mang marker riêng trong DB test, kiểm tra số lượng 2, giá 12.345,67đ, giảm 4.938,27đ, tổng 19.753,07đ rồi xác minh món ngừng bán khi request đang chờ sẽ bị loại.

### Kiểm thử và database

- Unit groups: budget parser 3/3; menu selector 1/1; prompt serialization 1/1; service/session/async/cooldown/cancel 8/8; validator/pricing 5/5; Gemini client wire format/error/security 37/37. Tất cả dùng fake client, fake repositories hoặc HTTP loopback; **Gemini API thật được gọi 0 lần**.
- Integration MySQL `AIRecommendationIntegrationTest`: 1/1 PASS trên `food_management_test`, dùng service/DAO thật và fake AI. So sánh orders/order_details/invoices, trạng thái bàn trước/sau; dọn chỉ hai bản ghi marker riêng. Xác nhận không thêm order, detail, invoice hay thay bàn.
- `mvn -o clean compile`: BUILD SUCCESS. `mvn -o test`: 267 test, 0 failure, 0 error, 83 skipped (các integration test opt-in). `mvn -o '-Dfoodmanagement.integrationTest=true' test`: 267 test, 0 failure, 0 error, 0 skipped.
- Trước/sau full regression, URL chính/test lần lượt trỏ `food_management`/`food_management_test`; `SELECT DATABASE(), CURRENT_USER()` cho `food_app@localhost`/`food_test@localhost`. Grant test chỉ là `USAGE ON *.*` và `ALL PRIVILEGES ON food_management_test.*`; account test nhìn thấy 0 bảng main.
- Fingerprint SHA-256 cả 9 bảng ở main và test giống hoàn toàn trước/sau. Main giữ 166 hàng, 36 hóa đơn PAID, 2 đơn OPEN, doanh thu 2.391.000 VNĐ; test giữ 141 hàng. Không còn fixture AI; không reset DB, chạy schema/seed hoặc ghi main.

| Bảng | Main: hàng / SHA-256 | Test: hàng / SHA-256 |
|---|---|---|
| roles | 2 / `cffe0cd7ede14846f21c6e9920d5b40d3587b552cc8a62a9094ec63afcff7896` | 2 / `cffe0cd7ede14846f21c6e9920d5b40d3587b552cc8a62a9094ec63afcff7896` |
| users | 4 / `9e67eff18749c7f895b2485a7ca12202b1cf6c73aeffbb8713e531a28cb3c468` | 4 / `58d912e28e2f746694a78c5f15e47230bd3739a62ead2f5aca1d84aef7d4e83a` |
| restaurant_tables | 12 / `70d1e17401bd20c4240e1f45dc15dc8c82c7ff57cf1b31c8bf1e4b99d53460bd` | 12 / `4bd05e87774ef9a1fa16f231a10d9fbeaec7d05667156130da5569f5afd340d2` |
| categories | 5 / `a650ad0d10749e7f3b261154d226f0965d1040899395341f01993521098d1a72` | 5 / `cfa998520645e8ce7892e2d866a6e89223d26b41681c510de348bb4f3f46b242` |
| promotions | 3 / `02277d9d30ad3a4e0bb55f04586b5aeac72796f60fbf7657c831d6ec05e766bf` | 2 / `3480f2996723535568d0e41ed3e7477afd9adf8cbafbaccb1dd42bd63f14ed91` |
| foods | 24 / `ac8697d6544d217baeec4954aeb51655b0f83b1c5a7a43e074b613fd4fe3a8b2` | 24 / `dbf27a25abb8abd209a61065b36a7605b135eabd6b2e3b27690a42779832c26b` |
| orders | 38 / `0f1da59ae311da4b794d5a2a503cdf3d30f0eefcf41831dfa60363d612a8c9ba` | 31 / `80e3885c24289227de30b3d7982c6a943408025da2184d48334e914be2e3312c` |
| order_details | 42 / `794d0dc21824fce5cd0c59df08737114e0b81f9b0824270df0b8713c604d1522` | 31 / `431f51309a04c8c5ac3291198a7dcfb9b521778e9f3d843919b662d84e0b70b9` |
| invoices | 36 / `0f038a6c3d4489723ecda4dbea356ea1f664c7546540a454d8f3d9e6ab319caf` | 30 / `2a6393ace0e0d959f66284f06dbab6b899dd839bbbbc49b71dc0f7b64b9ed71f` |

### Cảnh báo và ranh giới

- Một lần chạy `mvn -o test` đầu tiên gặp lỗi UI hiện hữu/flaky tại `DashboardUiTest` do lookup nút nhanh trả null. Test đó chạy riêng PASS và toàn bộ unit suite chạy lại PASS; UI không được sửa trong Prompt 2.2.
- Không gọi Gemini API thật trong Prompt 2.2. Integration kiểm tra riêng cấu trúc request bằng HTTP loopback/fake. Tài liệu Gemini nêu `response_format` nhận JSON Schema; `maxLength` bị bỏ qua nên độ dài chuỗi được validator Java ép buộc. [Structured Outputs](https://ai.google.dev/gemini-api/docs/structured-output), [Interactions API](https://ai.google.dev/gemini-api/docs/interactions).
- Chưa triển khai local fallback thật, chatbot/UI, thêm món vào POS, hoặc wiring trong `Main`; chưa bắt đầu Prompt 2.3. Không sửa `REQUIREMENTS.md`, schema/seed; không commit/push.

## Ngày 9 — Prompt 2.1.2 — Chốt model Gemini và nghiệm thu AI Client

**Hoàn thành triển khai và kiểm thử.** Model mặc định của AI Client được chốt là `gemini-3.1-flash-lite`; có thể ghi đè bằng `GEMINI_MODEL`. Giữ nguyên endpoint Interactions API, Java HttpClient + Gson, Structured Outputs, timeout kết nối 5 giây, timeout yêu cầu 15 giây, giới hạn response 64 KB và output tối đa 2.048 token. Client không tự đổi model khi gặp lỗi.

### Prompt 2.1 — triển khai

- Thêm `GeminiConfig`, interface `AIClient`, `GeminiAIClient`, DTO JSON, lỗi phân loại an toàn và body subscriber giới hạn response khi đang nhận. Dependency duy nhất mới là Gson 2.13.2.
- 41 test AI ban đầu đã đạt PASS bằng khóa giả và HTTP server loopback. Không gọi Gemini thật trong Maven test.
- `mvn -o clean compile` thành công; full suite trước khi chốt model đạt **245/245 PASS**, trong đó có 204 test baseline.
- Đã chuẩn bị `scripts/GeminiSmoke.java` để người dùng chủ động thử kết nối bằng một request giả lập. Không chạy request smoke thật trong Prompt 2.1 ở phiên Codex.

### Prompt 2.1.1 — chẩn đoán kết nối

- Codex ghi nhận `GEMINI_API_KEY` **NOT AVAILABLE** trong tiến trình hiện hành nên không thể gửi request thật hoặc xác minh mạng từ phiên đó. Lỗi `SERVICE_UNAVAILABLE` và `TIMEOUT` do người dùng báo chưa đủ bằng chứng xác định nguyên nhân chính xác phía Google.
- Người dùng đã kiểm tra và xác nhận: API danh sách model trả HTTP 200; `gemini-3.8-flash` tồn tại nhưng request sinh nội dung không thành công. Java smoke hai lần báo `SERVICE_UNAVAILABLE` và `TIMEOUT`; PowerShell `generateContent` gặp `KeepAliveFailure`; curl model 3.8 hết thời gian chờ sau 90,012633 giây và nhận HTTP 000.
- Người dùng thử `gemini-3.1-flash-lite` bằng curl `generateContent` và xác nhận HTTP 200, nội dung OK, mất 6,028008 giây, tổng 4 token. Smoke test Java với biến môi trường model này được người dùng xác nhận PASS.
- Các phép thử thực tế trên do người dùng chạy và xác nhận. Codex không lặp lại request Gemini thật trong Prompt 2.1.2.

### Prompt 2.1.2 — model và nghiệm thu

- Đổi hằng mặc định trong `GeminiConfig` sang `gemini-3.1-flash-lite`. Cập nhật test mặc định và kiểm tra JSON gửi đi dùng model đã cấu hình. `GEMINI_MODEL` vẫn cho phép chọn model hợp lệ; giá trị rỗng dùng mặc định hiện hành, giá trị sai tiếp tục bị từ chối theo validation hiện có.
- Các ghi nhận về lỗi và kết quả trước đây của `gemini-3.8-flash` được giữ ở phần lịch sử này. Chưa xác định nguyên nhân chính xác khiến request model 3.8 không phản hồi. Không xác nhận hạn mức Free Tier cụ thể của project.
- `mvn -o clean compile`: BUILD SUCCESS. `mvn -o test`: 247 test, 0 failure, 0 error, 82 skipped (các integration test opt-in). Full regression `mvn -o '-Dfoodmanagement.integrationTest=true' test`: 247 test, 0 failure, 0 error, 0 skipped. Tổng gồm 204 test baseline và 43 test AI/config; không có test nào gọi Gemini API thật.
- Integration test chỉ chạy sau khi xác minh JDBC URL, `SELECT DATABASE()` và principal `food_test@localhost`. Grant của account test chỉ có `USAGE ON *.*` và `ALL PRIVILEGES ON food_management_test.*`; account không nhìn thấy bảng database chính. Fingerprint SHA-256 đủ 9 bảng của cả hai database trước/sau giống hệt. Database chính giữ 166 hàng, 36 invoice PAID, 2 order OPEN, doanh thu 2.391.000 VNĐ; database test giữ 141 hàng. Không phát hiện hàng test tồn đọng mới.
- Fingerprint dưới đây là kết quả trước kiểm thử; sau kiểm thử cả số hàng và SHA-256 từng bảng trùng khớp chính xác.

| Bảng | Hàng chính | SHA-256 chính | Hàng test | SHA-256 test |
|---|---:|---|---:|---|
| roles | 2 | `cffe0cd7ede14846f21c6e9920d5b40d3587b552cc8a62a9094ec63afcff7896` | 2 | `cffe0cd7ede14846f21c6e9920d5b40d3587b552cc8a62a9094ec63afcff7896` |
| users | 4 | `9e67eff18749c7f895b2485a7ca12202b1cf6c73aeffbb8713e531a28cb3c468` | 4 | `58d912e28e2f746694a78c5f15e47230bd3739a62ead2f5aca1d84aef7d4e83a` |
| restaurant_tables | 12 | `70d1e17401bd20c4240e1f45dc15dc8c82c7ff57cf1b31c8bf1e4b99d53460bd` | 12 | `4bd05e87774ef9a1fa16f231a10d9fbeaec7d05667156130da5569f5afd340d2` |
| categories | 5 | `a650ad0d10749e7f3b261154d226f0965d1040899395341f01993521098d1a72` | 5 | `cfa998520645e8ce7892e2d866a6e89223d26b41681c510de348bb4f3f46b242` |
| promotions | 3 | `02277d9d30ad3a4e0bb55f04586b5aeac72796f60fbf7657c831d6ec05e766bf` | 2 | `3480f2996723535568d0e41ed3e7477afd9adf8cbafbaccb1dd42bd63f14ed91` |
| foods | 24 | `ac8697d6544d217baeec4954aeb51655b0f83b1c5a7a43e074b613fd4fe3a8b2` | 24 | `dbf27a25abb8abd209a61065b36a7605b135eabd6b2e3b27690a42779832c26b` |
| orders | 38 | `0f1da59ae311da4b794d5a2a503cdf3d30f0eefcf41831dfa60363d612a8c9ba` | 31 | `80e3885c24289227de30b3d7982c6a943408025da2184d48334e914be2e3312c` |
| order_details | 42 | `794d0dc21824fce5cd0c59df08737114e0b81f9b0824270df0b8713c604d1522` | 31 | `431f51309a04c8c5ac3291198a7dcfb9b521778e9f3d843919b662d84e0b70b9` |
| invoices | 36 | `0f038a6c3d4489723ecda4dbea356ea1f664c7546540a454d8f3d9e6ab319caf` | 30 | `2a6393ace0e0d959f66284f06dbab6b899dd839bbbbc49b71dc0f7b64b9ed71f` |
- Một lần chạy integration trong sandbox không kết nối được MySQL và được dừng; lần chạy chính thức với quyền truy cập MySQL cục bộ đã BUILD SUCCESS như trên. Lần unit đầu có 1 assertion sai do test chưa khớp hợp đồng model rỗng; đã sửa test để xác nhận giá trị rỗng dùng default, sau đó cả unit suite và full regression đều PASS.
- `GEMINI_API_KEY` được đọc từ môi trường, không in hoặc ghi vào tài liệu. Không đổi schema/seed, không gọi Gemini API từ test, không sửa `REQUIREMENTS.md`, không commit/push. Chưa bắt đầu Prompt 2.2.

## Ngày 8 — Prompt 4 — Nghiệm thu cuối

**Hoàn thành, PASS WITH WARNINGS.** Prompt 1, 2.1–2.5, 3 và 3.1 đã hoàn tất. Người dùng xác nhận lịch sử hóa đơn, thống kê, Dashboard ADMIN/STAFF và thao tác đăng xuất, đăng nhập, chuyển tài khoản hoạt động bình thường.

### Lịch sử và thống kê

- ADMIN và STAFF xem lịch sử của mọi hóa đơn PAID, tìm theo mã, lọc ngày và phương thức, phân trang tại database, xem chi tiết và xuất lại PDF. Tên, giá món và tổng lấy dữ liệu đã lưu. Tên bàn và nhân viên dùng nhãn hiện hành theo schema.
- ADMIN xem doanh thu trước giảm, tổng giảm giá, doanh thu thực, số hóa đơn, trung bình hóa đơn, số lượng món, phương thức thanh toán và top món. Biểu đồ nhóm ngày/tháng, khoảng tối đa 366 ngày theo Asia/Ho_Chi_Minh. Doanh thu thực là tổng tiền phải trả đã lưu, không tính tiền khách đưa hoặc tiền thừa. Top món dùng giá snapshot trước giảm giá hóa đơn.
- Dashboard ADMIN hiển thị KPI kinh doanh, doanh thu 7 ngày, top 5 món tháng, trạng thái bàn, đơn OPEN và 5 hóa đơn gần nhất. Dashboard STAFF hiển thị dữ liệu vận hành và lịch sử gần nhất, có điều hướng nhanh và làm mới, không tải doanh thu hoặc top món.

### Review và kiểm thử

- Luồng POS, tiền mặt, chuyển khoản mô phỏng, lịch sử, PDF, thống kê và Dashboard đã được kiểm tra trên database riêng. Kiểm tra quyền ở Service và route, chống thanh toán trùng, rollback và bảo toàn snapshot.
- Đã sửa kết quả phân quyền đến muộn khi đổi phiên qua `SessionManager`, `SalesAccess` và các Service liên quan. `SessionSwitchAccessTest` kiểm tra phiên cũ không thể kết thúc hoặc cấp quyền cho phiên mới. Smoke JavaFX đã đăng nhập, điều hướng và đăng xuất ADMIN/STAFF. Người dùng đã nghiệm thu lại chuyển tài khoản.
- Full suite Prompt 3 đạt **204/204 PASS**, 0 failure, 0 error, 0 skipped. Default suite đạt 122 PASS và 82 skipped. Prompt 4 chỉ cập nhật Markdown, giữ nguyên mã nguồn và cấu hình nên sử dụng kết quả suite đã xác nhận.

| Giai đoạn | Full suite PASS |
| --- | ---: |
| Kết thúc Ngày 7 | 162 |
| Prompt 2.1 | 170 |
| Prompt 2.2 | 176 |
| Prompt 2.3 | 182 |
| Prompt 2.4 | 187 |
| Prompt 2.5 | 200 |
| Prompt 3 | 204 |

Tăng 42 test so với Ngày 7. Integration dùng `food_management_test` với tài khoản giới hạn quyền và guard kiểm tra database. Không dùng tài khoản root cho integration.

### Database và bàn giao

- Baseline được người dùng chấp nhận gồm 9 bảng, 166 dòng, 38 đơn, 42 chi tiết, 36 hóa đơn, 36 PAID, 2 OPEN và doanh thu 2.391.000 VNĐ. INV-1741 và INV-635 tổng 144.000 VNĐ là hai giao dịch nghiệm thu có chủ ý. Nguyên nhân tăng một dòng chi tiết chưa được xác định.
- Fingerprint SHA-256 của 9 bảng khớp giữa Prompt 3, 3.1 và lần kiểm tra trước commit. Không chạy schema/seed hoặc ghi database chính.
- Không còn thư mục audit tạm. Giữ nguyên chỉnh sửa cục bộ của `REQUIREMENTS.md` và loại khỏi commit.
- Cảnh báo còn lại gồm JavaFX unnamed module, API deprecated/unchecked, kiểm tra DPI 125% và bàn phím trong Ngày 10, chưa benchmark thống kê quy mô lớn. Xem [UI backlog](docs/ui-backlog.md) và [báo cáo review](docs/day8-prompt3-review.md).
- Ngày 9–11 giữ nguyên kế hoạch và chưa triển khai. Trợ lý AI chưa được tích hợp.

## Ngày 1 — Khởi tạo dự án và phân tích thiết kế

### Đã hoàn thành

- Xác nhận thư mục gốc là `D:\FoodManagement`; đã đọc `REQUIREMENTS.md` và báo cáo gốc.
- Phân tích sơ bộ chức năng, kiến trúc MVC + Service/DAO và mô hình dữ liệu trong `docs/`.
- Xác nhận Git 2.53.0 và Java/Javac 21.0.9; khởi tạo repository nhánh `main`, cấu hình remote `origin`.
- Tạo `pom.xml`, lớp khởi động JavaFX, `.gitignore`, cấu hình MySQL mẫu và tài liệu khởi đầu.
- Đưa file DOCX báo cáo gốc vào `.gitignore` trước khi stage.

### Kiểm thử / môi trường

- Đã xác nhận Java 21 bằng đường dẫn JDK cài sẵn.
- Maven 3.9.12 có trong cache Maven Wrapper của máy (không có lệnh `mvn` trong PATH).
- Ban đầu lệnh ngoài sandbox bị DNS chặn; sau khi được phép chạy Maven ngoài sandbox, dependency/plugin đã tải được vào cache `.m2/` cục bộ của dự án.
- Build `mvn -Dmaven.repo.local=D:/FoodManagement/.m2/repository clean compile`: BUILD SUCCESS, biên dịch 1 source file với Java release 21.
- Chạy `org.openjfx:javafx-maven-plugin:0.0.8:run`: cửa sổ JavaFX mở thành công, tiến trình có tiêu đề `Food Management | Quản lý cửa hàng đồ ăn`; đã đóng phiên chạy thử.
- MySQL Server 8.0 có thư mục cài đặt; chưa xác nhận trạng thái dịch vụ hay kết nối do quyền truy cập Service Control Manager bị từ chối.
- GitHub remote đã truy cập được ngoài sandbox; `git ls-remote origin HEAD` không trả ref, xác nhận remote chưa có commit branch mặc định.
- Ban đầu `git add` bị Windows từ chối tạo `.git/index.lock`; không có tiến trình Git hoạt động và hiện không có lock tồn dư. Sẽ thử stage lại.
- Báo cáo DOCX, cache `.m2/` và cấu hình `database.properties` được xác nhận ignore.
- Đã stage danh sách file ngày 1 sau khi được cấp quyền ghi Git index ngoài sandbox; danh sách gồm 12 file, không chứa báo cáo gốc, cache build hoặc cấu hình bí mật.
- `git diff --cached --check` chỉ báo dòng trống cuối trong `REQUIREMENTS.md` do người dùng cung cấp; giữ nguyên tài liệu đầu vào.

### Trạng thái tại thời điểm kết thúc Ngày 1

- MySQL chưa được xác nhận chạy/kết nối ở thời điểm này do giới hạn quyền của phiên đó; kết nối JDBC thực tế đã được xác minh trong kiểm thử Ngày 2.
- Đã tạo commit `c099a67` (`Day 01 - Project initialization`) trên `main` và push thành công lên `origin/main`.

### Kết quả Git

- Remote `origin`: `https://github.com/tdoan1206-debug/foodManagement.git`.
- `origin/main` đã được xác minh trỏ tới `c099a674cbe643089339e1f5d7798260ff1b14b0`.
- Working tree sạch sau push.

### Chưa triển khai (ngoài phạm vi ngày 1)

- Schema/seed SQL, DAO/service nghiệp vụ, đăng nhập, bán hàng, thanh toán, PDF, thống kê và các chức năng khác.

## Ngày 2 — MySQL, schema, JDBC và model nền

**Trạng thái nghiệm thu: PASS WITH WARNINGS — Ngày 2 hoàn thành.**

### Đã triển khai

- Tạo `database/schema.sql` với 9 bảng InnoDB/utf8mb4, khóa ngoại RESTRICT, CHECK, UNIQUE và index.
- Tạo `database/seed.sql`: 1 admin, 3 nhân viên demo, 12 bàn, 5 danh mục, 24 món, 2 khuyến mại, 30 hóa đơn đã thanh toán, 30 đơn lịch sử và 1 đơn đang mở. Seed dùng ID cố định, xử lý trùng theo kiểu no-op để chạy lại không thêm trùng hoặc ghi đè.
- Thêm `DatabaseConfig` và `DatabaseConnection`; cấu hình local tại `database.properties` ngoài mã nguồn, có thông báo lỗi không chứa mật khẩu.
- Thêm model cho role, user, bàn, category, promotion, food, order, chi tiết đơn và invoice; tiền dùng `BigDecimal`.
- Thêm `DatabaseHealthDao` và `CategoryDao`, dùng `PreparedStatement`/try-with-resources.
- Thêm unit test cấu hình và xác nhận BCrypt cho các tài khoản mẫu; thêm kiểm thử JDBC/DAO có bật tường minh.
- Cập nhật README hướng dẫn DB và tài liệu ERD; không sửa `REQUIREMENTS.md` hay `PLAN.md`.

### Kiểm thử Ngày 2

- **PASS** — Maven `clean compile` bằng JDK 21: BUILD SUCCESS, biên dịch 16 source files.
- **PASS** — `mvn -Dmaven.repo.local=D:/FoodManagement/.m2/repository -Dfoodmanagement.integrationTest=true -o clean test`: 6 test, 0 lỗi, 0 skip.
- **PASS** — 3 test cấu hình JDBC và 1 test hash demo BCrypt.
- **PASS** — Kết nối JDBC thực tế thành công tới MySQL 8.0.44; `DatabaseHealthDao` và `CategoryDao` integration tests đều chạy và qua.
- **PASS** — JavaFX vẫn mở cửa sổ `Food Management | Quản lý cửa hàng đồ ăn` sau thay đổi Ngày 2.
- **PASS** — `schema.sql` và `seed.sql` đã thực thi trên database phát triển; xác nhận 9 bảng, dữ liệu demo tiếng Việt, khóa/ràng buộc và seed lặp không nhân bản/ghi đè.
- **PASS** — Thử nghiệm ràng buộc/rollback giữ nguyên dữ liệu demo; JavaFX mở cửa sổ khởi động bình thường.
- **Cảnh báo không chặn nghiệm thu** — Một truy vấn MySQL CLI bổ sung dùng PowerShell truyền host không đúng và không chạy. Kết nối JDBC, schema/seed, test ràng buộc và DAO đã được xác minh độc lập nên cảnh báo này không ảnh hưởng kết quả nghiệm thu.
- Lần chạy test đầu tiên phát hiện regex trong test BCrypt chưa khớp cấu trúc INSERT; đã sửa test và chạy lại thành công.

### Điều kiện và bước tiếp theo

- Ngày 2 đã nghiệm thu hoàn tất; bước tiếp theo là bắt đầu Ngày 3 sau khi người dùng xác nhận phiên làm việc mới.
- Mục tiêu Ngày 3 theo `PLAN.md`: đăng nhập, đăng xuất, BCrypt và phân quyền/tài khoản.
- Đã hoàn tất commit và push Ngày 2; các chỉnh sửa có trước của người dùng trong tài liệu được bảo toàn ngoài commit.

## Ngày 3 — Đăng nhập, phân quyền và quản lý tài khoản

**Trạng thái triển khai: HOÀN THÀNH — nghiệm thu PASS WITH WARNINGS ngày 10/12/2026.** Chưa triển khai nghiệp vụ của Ngày 4 trở đi.

### Đã triển khai

- Thêm `UserAccountDao`/`AccountRepository` cho tìm kiếm username, tải vai trò, lọc danh sách, kiểm tra username, tạo/cập nhật hồ sơ, đổi/đặt lại mật khẩu và bật/tắt tài khoản. DAO dùng `PreparedStatement`, try-with-resources và transaction cho thay đổi vai trò/trạng thái.
- Bổ sung BCrypt với cost 10, kiểm tra hash lỗi an toàn, giới hạn đầu vào theo 72 byte UTF-8 và che hash khỏi `UserAccount.toString()`.
- Thêm `AuthenticationService`, `AccountManagementService`, `SessionManager` và `UserSession` không lưu password/hash. ADMIN/STAFF đăng nhập, đăng xuất và tự đổi mật khẩu; quyền quản lý được xác minh ở service.
- Ngăn tài khoản đang đăng nhập tự vô hiệu hóa hoặc tự đổi vai trò; transaction serialize thay đổi ADMIN và giữ ít nhất một ADMIN hoạt động.
- Tạo màn hình login, khung điều hướng, danh sách/lọc tài khoản, form thêm/sửa, đặt lại và tự đổi mật khẩu bằng FXML; JDBC chạy nền.
- Tạo JavaFX CSS dùng chung và `docs/ui-guidelines.md` theo hướng ấm, trung tính, thao tác nghiệp vụ rõ; không có dashboard hay số liệu giả.
- Cải thiện `DatabaseConnection` để giữ exception gốc làm cause, đồng thời giữ thông báo người dùng không chứa thông tin kết nối.
- Cập nhật README, kiến trúc và Use Case; schema/database không thay đổi.

### Kiểm thử Ngày 3

- **PASS** — `mvn -o clean test`: 18 test, 0 lỗi; 4 test tích hợp bị bỏ qua theo cấu hình mặc định.
- **PASS** — Bật `foodmanagement.integrationTest=true` ngoài sandbox: 18 test, 0 lỗi, 0 bỏ qua; gồm JDBC login ADMIN/STAFF, tạo/tìm/sửa tài khoản, kiểm quyền STAFF, đổi/đặt lại mật khẩu, khóa/mở và tải các FXML trên JavaFX.
- Test MySQL chỉ tạo tài khoản ngẫu nhiên `testday3_` và xóa đúng tài khoản tạm; kiểm tra sau test còn 4 tài khoản ban đầu, không còn tài khoản test.
- **PASS** — Pha compile trong `mvn -o clean test`: biên dịch Java 21 thành công.
- **PASS** — Ứng dụng JavaFX mở cửa sổ `Đăng nhập | Food Management`; đã xem bố cục login. JavaFX integration smoke tải login, shell, accounts, account form và password form. Chưa thao tác thủ công qua toàn bộ màn hình bằng chuột/bàn phím do cửa sổ không thể được đưa lên foreground an toàn trong phiên desktop này.
- JavaFX smoke test có cảnh báo runtime về lớp JavaFX trên unnamed module; test vẫn qua. Dự án chưa dùng `module-info.java`.

### Git và bước tiếp theo

- Không commit/push. `REQUIREMENTS.md` và `PROGRESS.md` có thay đổi người dùng từ trước; nội dung cũ được giữ, phần tiến độ Ngày 3 được nối thêm.
- Ở thời điểm ghi nhận tiến độ triển khai, Ngày 3 chờ review/nghiệm thu riêng; trạng thái nghiệm thu mới nhất được ghi ở phần Review bên dưới.

### Tinh chỉnh UI/UX trước nghiệm thu — 10/12/2026

- Chốt định hướng **Warm Bistro Desktop** và cập nhật quy chuẩn chính thức tại `docs/ui-guidelines.md`: màu, chữ, nhịp khoảng cách, icon, component, CRUD, dialog, focus và resize. Các module tiếp theo cần dùng lại quy chuẩn này.
- Sửa nguyên nhân layout: thu sidebar về 232px; header dùng vùng co giãn và menu người dùng bên phải; bỏ ScrollPane ngoài danh sách; đặt nút thêm cạnh tiêu đề; để bảng co giãn, ẩn cột ngày tạo khi hẹp và đặt thao tác trong menu theo hàng.
- Thay FM bằng nhận diện đĩa/nĩa nhất quán trong JavaFX vector và PNG cửa sổ. Thêm icon outline chức năng; đưa trang tổng quan về lời chào và thao tác thật theo vai trò, không có dữ liệu giả hay copy tiến độ.
- Chuẩn hóa login, trường mật khẩu hiện/ẩn, trạng thái tải, form thêm/sửa và đổi/đặt lại mật khẩu. Dialog theo nội dung, hỗ trợ Escape/Enter, giữ nội dung khi validation lỗi và không cho hủy giữa lúc gửi thay đổi.
- Bổ sung scene-graph UI smoke/layout audit cho login, shell, CRUD, dialog và điều hướng STAFF/logout. Ảnh QA được tạo trong `target/ui-review/`, không phải tài nguyên phát hành.
- **PASS** — Maven 3.9.12 offline `clean compile` với Java 21.
- **PASS** — `mvn -o test`: 18 test, 0 lỗi, 4 integration test bị skip theo cấu hình mặc định.
- **PASS** — Integration test ngoài sandbox với MySQL: 18 test, 0 lỗi, 0 skip; gồm FXML/layout audit tại 1280×800, 1366×768, 1600×900 và 1920×1080, kiểm tra dialog và ẩn menu ADMIN với STAFF. Tài khoản thử nghiệm được dọn theo test; không đổi tài khoản demo hoặc schema.
- JavaFX hiện mở ở màn hình đăng nhập; cửa sổ bản mới nhất đang ở foreground để người dùng review. Scene graph snapshots đã được xem trực quan và smoke test đã điều hướng qua ADMIN/STAFF/logout; chưa tự gửi thao tác chuột/bàn phím trên desktop và chưa xác nhận scaling 125%.
- Tại thời điểm hoàn tất đợt tinh chỉnh UI, chưa commit/push và Ngày 3 còn chờ review; kết quả nghiệm thu mới nhất được ghi ở phần Review bên dưới. Không thay đổi database và chưa bắt đầu Ngày 4.

## Review chức năng Ngày 3 — 10/12/2026

**Kết quả review: PASS WITH WARNINGS — người dùng đã xác nhận nghiệm thu chức năng Ngày 3.**

- Sửa việc giữ session cũ khi ADMIN/STAFF thử đổi mật khẩu sau khi tài khoản bị vô hiệu hóa, không còn tồn tại hoặc đã đổi vai trò. Service xóa session và yêu cầu đăng nhập lại; bổ sung unit/integration test bằng tài khoản tạm.
- Sửa kiểm tra mật khẩu tối thiểu để đếm Unicode code point thay vì UTF-16 code unit; kiểm thử mật khẩu 4 emoji bị từ chối và giới hạn 72 byte UTF-8 vẫn đúng.
- Mở rộng JavaFX integration smoke: xác nhận trạng thái tải vai trò ban đầu khóa nút Lưu, sau đó ComboBox tải đủ ADMIN/STAFF và chọn đúng STAFF trong cả form thêm và form sửa; xác nhận getter hai PasswordInput của form tạo đã khởi tạo.
- “Đang tải vai trò…” là trạng thái bất đồng bộ tạm thời, không phải lỗi tải. Integration test MySQL xác nhận dữ liệu vai trò tải thành công và nút Lưu được bật.
- **PASS** — Maven 3.9.12 offline `clean compile` với Java 21.
- **PASS** — `mvn -o test`: 22 test, 0 lỗi, 0 thất bại; 6 test tích hợp bị skip theo cấu hình mặc định.
- **PASS** — `mvn -o -Dfoodmanagement.integrationTest=true test` ngoài sandbox: 22 test, 0 lỗi, 0 bỏ qua; gồm 3 integration test MySQL và JavaFX/FXML smoke. Kiểm thử chỉ tạo/xóa tài khoản `testday3_`; không sửa 4 tài khoản demo.
- **PASS** — Truy vấn chỉ đọc sau kiểm thử: `food_management` còn 9 bảng, 2 vai trò, 4/4 tài khoản demo hoạt động với hash BCrypt cost 10; không còn tài khoản test. Dữ liệu Ngày 2 giữ nguyên: 12 bàn, 5 danh mục, 24 món, 31 đơn (30 đã thanh toán, 1 đang mở), 31 chi tiết đơn và 30 hóa đơn. Không chạy schema/seed và không thay đổi database.
- **PASS** — Đã khởi chạy bản mới nhất bằng `mvn -o javafx:run`; cửa sổ `Đăng nhập | Food Management` đang mở để người dùng review. Không đóng các cửa sổ phiên trước.
- Chưa thực hiện thao tác chuột/bàn phím thủ công xuyên toàn bộ ứng dụng. Integration test xác nhận service với MySQL, FXML, vai trò, session, bố cục và đăng xuất; không mô phỏng mọi thao tác nhập/lưu trực tiếp từ cửa sổ.
- Không chạy bài kiểm thử đồng thời thực sự để đưa hệ thống tới tình trạng chỉ còn một ADMIN, vì việc đó đòi hỏi thay đổi vai trò/trạng thái tài khoản demo. DAO đã được review: các cập nhật vai trò/trạng thái serialize bằng khóa dòng role ADMIN trong transaction; unit test xác nhận chính sách chặn bỏ ADMIN cuối cùng.
- JavaFX phát cảnh báo cấu hình unnamed module và compiler báo API TableView deprecated; không làm thất bại build/test. Không có lỗi thẩm mỹ cụ thể được ghi nhận; đợt polish toàn diện vẫn hoãn theo định hướng mới.
- Không sửa schema/seed, không reset/revert; `REQUIREMENTS.md` và nội dung tiến độ trước review được giữ nguyên. Chưa bắt đầu Ngày 4.

## Ngày 4 — Quản lý danh mục và món ăn

**Trạng thái nghiệm thu: PASS — 11/12/2026.**

### Đã triển khai

- Hoàn thiện backend danh mục: tải tất cả/trạng thái hoạt động, tìm theo ID/tên/trạng thái, thêm/sửa, kích hoạt/ngừng sử dụng và xóa có kiểm tra tham chiếu; quyền ADMIN và validation ở service.
- Ngừng sử dụng danh mục bị từ chối khi còn ít nhất một món đang bán. Không tự sửa món. Xóa cứng chỉ khi không có món tham chiếu, kể cả món đã ngừng bán. DAO dùng transaction/khóa phù hợp khi kiểm tra và cập nhật trạng thái.
- Hoàn thiện backend món ăn: tìm kiếm/lọc, thêm/sửa, bật/tắt bán, kiểm tra danh mục/khuyến mại và bảo vệ món đã được tham chiếu trong chi tiết đơn hàng. Không xóa món có lịch sử bán.
- Thêm màn hình danh mục, form danh mục, danh sách món và form món trong FXML; controller được nối qua `AppControllerFactory`, điều hướng theo quyền và CSS hiện hành. Không thay schema, seed hoặc kiến trúc MVC + Service + DAO.
- Đối ứng nhất quán: tạo hoặc chuyển món sang trạng thái đang bán yêu cầu danh mục đang hoạt động; thao tác món và danh mục không thay đổi chi tiết đơn/hóa đơn lịch sử.

### Kiểm thử và dữ liệu

- `mvn -o clean test`: **39 test**, 25 thành công, 14 integration test được skip theo cấu hình mặc định, 0 thất bại/lỗi.
- `mvn -o -Dfoodmanagement.integrationTest=true test`: **39/39 thành công**, 0 thất bại, lỗi hoặc bỏ qua; gồm unit/service, DAO/MySQL và JavaFX/FXML integration. Test FXML danh sách món dùng baseline thực tế và fixture theo ID, không phụ thuộc số món demo cố định; tìm kiếm và lọc vẫn được xác minh.
- Người dùng đã tự chạy ứng dụng và xác nhận kiểm thử thủ công chức năng quản lý danh mục, món ăn và giới hạn quyền STAFF.
- Theo xác nhận của người dùng, đã sao lưu trước khi dọn đúng Category 166 `TEST_NGAY4`, Food 168 `fdgsgs` và User 71 `tien`; khôi phục Category 3, Food 12 và Food 19 về đúng giá trị seed đã đối chiếu. Xóa món trước danh mục; transaction kiểm tra khóa ngoại và giữ nguyên bảng đơn hàng, chi tiết đơn, hóa đơn.
- Kiểm tra chỉ đọc sau test: 9 bảng, 5 danh mục, 24 món, 31 đơn, 31 chi tiết đơn, 30 hóa đơn và 4 tài khoản; không còn fixture đã nhận diện, không có danh mục ngừng hoạt động chứa món đang bán. Category 3 và Food 12/19 khớp seed; dữ liệu lịch sử không đổi.

### Cảnh báo và bàn giao

- Còn cảnh báo JavaFX unnamed module và API `TableView` deprecated đã ghi tại [docs/ui-backlog.md](docs/ui-backlog.md); không ảnh hưởng build/test.
- Hoãn kiểm thử chuột/bàn phím toàn diện và Windows DPI 125%; tiếp tục theo kế hoạch polish cuối dự án. Người dùng đã xác nhận thao tác thủ công trong phạm vi danh mục, món ăn và quyền STAFF.
- README được bổ sung hướng dẫn chạy `mvn -o javafx:run`, trạng thái, nghiệp vụ và kiểm thử. `REQUIREMENTS.md` được giữ nguyên; thay đổi tiến độ Ngày 1 có trước vẫn được bảo toàn.
- Theo `PLAN.md`, ngày tiếp theo là quản lý bàn và trạng thái phục vụ. Chưa bắt đầu Ngày 5.

## Ngày 5 — Quản lý bàn và trạng thái phục vụ

**Trạng thái nghiệm thu: PASS WITH WARNINGS — Ngày 5 hoàn thành ngày 12/12/2026.**

### Mục tiêu và kết quả

- Hoàn thiện repository/DAO, RestaurantTableService, trạng thái bàn suy ra, màn hình Bàn phục vụ, form dùng chung thêm/sửa, thao tác đổi trạng thái/xóa, điều hướng và phân quyền.
- AVAILABLE: bàn hoạt động, không có đơn OPEN. OCCUPIED: bàn hoạt động, có đơn OPEN. INACTIVE: bàn ngừng hoạt động. Trạng thái không được lưu dư thừa trong database; PAID/CANCELLED không làm bàn bận.
- ADMIN có thể CRUD theo quy tắc nghiệp vụ. STAFF chỉ xem, tìm kiếm, lọc và làm mới; Service từ chối ghi. Người chưa đăng nhập không vào màn hình bàn.
- Không ngừng/xóa bàn đang có đơn OPEN; không xóa bàn có lịch sử đơn; mọi liên kết lịch sử đơn/hóa đơn được bảo toàn. Bàn inactive có đơn OPEN được nhận diện và báo rõ, không tự sửa.
- Người dùng xác nhận nghiệm thu thủ công thành công. Kiểm thử luồng JavaFX → Controller → Service → DAO → MySQL dùng fixture ngẫu nhiên và cleanup; không ghi lên dữ liệu bàn demo.

### Kiến trúc

- RestaurantTableDao/RestaurantTableRepository dùng PreparedStatement, try-with-resources, tổng hợp số đơn OPEN trong một truy vấn và thứ tự bàn ổn định.
- RestaurantTableService áp dụng quyền, kiểm tra session, tên trùng, sức chứa 1–100, giới hạn trường và quy tắc tham chiếu lịch sử.
- Đổi trạng thái và xóa khóa dòng bàn trong transaction. UNIQUE trên orders.active_table_id cùng khóa ngoại tiếp tục là lớp bảo vệ cuối.
- Điều hướng sidebar và form được nối qua AppNavigator, MainController và AppControllerFactory; controller không truy cập JDBC trực tiếp.
- Không sửa schema.sql hoặc seed.sql; không thêm cột trạng thái phục vụ.

### Kiểm thử và dữ liệu

- Tổng test từ đầu Ngày 5: 39 trước triển khai; Prompt 2.1: 45; Prompt 2.2: 56; Prompt 2.3: 57; Prompt 2.4: 58; Prompt 3: 59 — tổng cộng 20 test bổ sung.
- mvn -o clean compile: BUILD SUCCESS; biên dịch 61 source file.
- mvn -o test: 59 test, 0 lỗi/thất bại; 24 integration test bị skip theo cấu hình mặc định.
- mvn -o -Dfoodmanagement.integrationTest=true test: 59/59 test thành công, 0 lỗi, thất bại hoặc skip; gồm UI-to-MySQL và các fixture tích hợp.
- Snapshot sau nghiệm thu: 9 bảng khớp baseline; 12 bàn hoạt động, 1 đơn OPEN, 30 đơn PAID, 0 CANCELLED, 30 hóa đơn; không có bàn inactive chứa đơn OPEN hoặc lệch đơn/hóa đơn. Không còn fixture nhận diện. Không reset database hoặc chạy seed.

### Cảnh báo và bàn giao

- JavaFX vẫn cảnh báo lớp được nạp từ unnamed module; AccountsController dùng API TableView deprecated; Git cảnh báo chuẩn hóa LF/CRLF trên một số file. Không ảnh hưởng build/test.
- Khi ứng dụng khởi chạy từ Codex, kết nối MySQL từng thất bại dù MySQL80 đang chạy. Người dùng chạy trực tiếp bằng PowerShell và kết nối thành công; sandbox là nguyên nhân khả dĩ, chưa được xác minh tuyệt đối. Hướng dẫn chạy trực tiếp được ghi trong README.
- Các hạng mục grid 2–4 cột, mật độ thẻ, spacing form, menu thao tác, tương phản, bàn phím vật lý và DPI 125% được ghi trong docs/ui-backlog.md để đánh giá tập trung Ngày 10.
- Hợp đồng Ngày 6: khóa dòng bàn bằng SELECT ... FOR UPDATE, xác nhận bàn đang hoạt động và chưa có đơn OPEN, tạo đơn OPEN trong cùng transaction và tận dụng UNIQUE trên active_table_id. Chưa triển khai nghiệp vụ tạo đơn, CRUD khuyến mại, bán hàng, thanh toán hoặc AI.

## Quyết định bổ sung phạm vi — Trợ lý AI gợi ý món ăn

- Người dùng chính thức bổ sung trợ lý AI tiếng Việt vào phạm vi đồ án; dự kiến triển khai trong Ngày 9 theo kế hoạch 11 ngày.
- **Trạng thái: CHƯA TRIỂN KHAI.** Chưa có AI Client, chatbot hay API/model được cấu hình; phiên cập nhật này chỉ thay đổi tài liệu, không gọi API AI và không yêu cầu API key.
- Phạm vi yêu cầu gồm gợi ý món/combo dựa trên ngân sách, số khách và sở thích; chỉ lấy thực đơn đang bán thuộc danh mục hoạt động; xác minh giá, khuyến mại, quyền và đơn đang mở bằng service trước khi ghi món sau xác nhận của người dùng. Có chế độ gợi ý theo quy tắc khi AI không khả dụng.
- Unit/integration test mặc định phải chạy không cần API AI thật và không phát sinh chi phí; test API thật chỉ khi có cấu hình và cho phép rõ ràng.
- Rà soát mã hiện tại: có truy vấn danh sách/khuyến mại còn hiệu lực để phục vụ món ăn, nhưng chưa có CRUD khuyến mại. Theo quyết định chính thức của người dùng, CRUD khuyến mại được đưa vào đầu Ngày 6, trước bán hàng/gọi món; trạng thái vẫn là **CHƯA TRIỂN KHAI**.
- Phạm vi Ngày 6 gồm quản lý khuyến mại, bán hàng, tạo/mở đơn, thêm món, cập nhật số lượng/ghi chú và tích hợp khuyến mại. Chia thành các prompt nhỏ theo nhóm nghiệp vụ; kiểm thử sau từng nhóm, báo cáo và dừng để người dùng review.
- Kế hoạch Ngày 5–11 được đồng bộ trong `PLAN.md`; không bắt đầu Ngày 5 hoặc Ngày 9 trong phiên cập nhật tài liệu này.

## Cập nhật triển khai — Ngày 6, Prompt 2.1: Backend quản lý khuyến mại

- **Trạng thái: ĐÃ HOÀN THÀNH, CHỜ NGƯỜI DÙNG NGHIỆM THU.** Chỉ triển khai DAO, service và test cho CRUD khuyến mại; chưa bắt đầu Prompt 2.2 hoặc nghiệp vụ bán hàng/gọi món/thanh toán. Không sửa `schema.sql`, `seed.sql` hoặc `REQUIREMENTS.md`.
- `PromotionDao` và `PromotionRepository` hỗ trợ truy vấn, tạo, sửa, kích hoạt/vô hiệu hóa và xóa khuyến mại. Các thao tác thay đổi khóa dòng khuyến mại; xóa từ chối nếu còn món tham chiếu, đồng thời xử lý tranh chấp khóa ngoại. Thời hạn dùng giờ DB cho truy vấn hiện hành; ánh xạ DATETIME dùng `LocalDateTime`.
- `PromotionService` chỉ cho ADMIN thao tác quản trị, kiểm tra lại tài khoản/role từ DB, xác thực tên, phần trăm giảm và khoảng hiệu lực; xử lý tên trùng, liên kết món và lỗi khóa/deadlock. Vô hiệu hóa không gỡ liên kết khỏi món.
- Bổ sung kiểm thử unit cho CRUD, validate, phân quyền, phiên cũ, liên kết và lỗi cạnh tranh; bổ sung kiểm thử MySQL cho CRUD, khung thời gian, vô hiệu hóa và quy tắc giữ liên kết. Kiểm thử hồi quy xác nhận món đã gán khuyến mại cũ vẫn bán được và giữ liên kết khi khuyến mại hết hạn; không cho gán mới khuyến mại chưa hiệu lực/hết hạn. Không cần sửa `FoodService` vì hành vi hiện hữu đã đáp ứng quy tắc này.
- `mvn -o clean compile`: BUILD SUCCESS, 63 source file. Unit suite: 70 test, 0 lỗi/thất bại, 28 test tích hợp/UI được skip theo cấu hình mặc định. Bộ integration có liên quan chạy với MySQL: 11/11 test thành công, 0 lỗi/thất bại/skip.
- Sau integration, truy vấn chỉ đọc xác nhận baseline dữ liệu: 9 bảng; 12 bàn; 5 danh mục; 24 món; 2 khuyến mại; 1 đơn OPEN, 30 PAID, 0 CANCELLED; 31 chi tiết, 30 hóa đơn. Không còn fixture `testday6promo`; không chạy schema hoặc seed.
- `REQUIREMENTS.md` vẫn giữ nguyên thay đổi có sẵn của người dùng. Không commit hoặc push. Git vẫn ở `main`, HEAD đồng bộ `origin/main` tại commit `48bf9a1` trước phần triển khai; thay đổi Prompt 2.1 chưa commit.
- **Cảnh báo chuyển tiếp Prompt 3:** deadlock khi dọn dẹp fixture của FXML smoke test và lần chạy integration tổng thể bị treo ở Prompt 1 vẫn chưa được xử lý; lần retry cô lập trước đó thành công. Không chạy lại FXML integration trong Prompt 2.1. Cần giữ cảnh báo này cho review/kiểm thử tích hợp Prompt 3.
- Git có cảnh báo chuẩn hóa LF/CRLF trên một số file. Không phát hiện lỗi `git diff --check`.

## Cập nhật triển khai — Ngày 6, Prompt 2.2: Giao diện quản lý khuyến mại

- **Trạng thái: ĐÃ HOÀN THÀNH, CHỜ NGƯỜI DÙNG NGHIỆM THU.** Chỉ bổ sung màn hình quản lý khuyến mại; không bắt đầu Prompt 2.3, bán hàng, tích hợp khuyến mại vào đơn hoặc thanh toán. Không sửa `schema.sql`, `seed.sql` hay `REQUIREMENTS.md`.
- Tệp mới: `src/main/java/com/foodmanagement/ui/controller/PromotionsController.java`, `src/main/java/com/foodmanagement/ui/controller/PromotionFormController.java`, `src/main/resources/fxml/promotions.fxml`, `src/main/resources/fxml/promotion-form.fxml`, `src/test/java/com/foodmanagement/ui/PromotionUiIntegrationTest.java`.
- Tệp tích hợp đã sửa: `src/main/java/com/foodmanagement/Main.java`, `src/main/java/com/foodmanagement/ui/AppControllerFactory.java`, `src/main/java/com/foodmanagement/ui/IconFactory.java`, `src/main/java/com/foodmanagement/ui/controller/MainController.java`, `src/main/resources/fxml/main.fxml`, `src/main/resources/css/app.css`, `src/test/java/com/foodmanagement/ui/FxmlSmokeIntegrationTest.java` (cập nhật constructor factory), cùng tệp tiến độ này.
- ADMIN mở được mục Khuyến mại từ sidebar; STAFF không thấy mục này, không tải được FXML qua factory và bị từ chối ở service. Controller chỉ gọi `PromotionService`, thao tác JDBC chạy qua `UiTaskRunner`; lỗi SQL thô không hiển thị.
- Danh sách có tìm theo tên không phân biệt dấu, lọc theo trạng thái kích hoạt, làm mới, trạng thái rỗng/lỗi và thao tác sửa, bật/tắt, xóa có xác nhận. Cột kích hoạt tách biệt với hiệu lực theo thời gian. Ngày giờ được rút gọn tại cửa sổ 1000px, đầy đủ ở 1280px và giữ giá trị đầy đủ trong tooltip.
- Form tạo/sửa có tên, phần trăm giảm, ngày và giờ bắt đầu/kết thúc, trạng thái kích hoạt; kiểm tra bắt buộc, mức giảm, thời gian, tên trùng và lưu không làm mất dữ liệu khi lỗi. Form sửa tải dữ liệu mới nhất, phát hiện bản ghi đã bị đổi hoặc xóa trước khi ghi. Vô hiệu hóa giữ nguyên `promotion_id`; xóa vẫn do `PromotionService` từ chối khi món tham chiếu.
- Áp dụng `$unslop` theo Warm Bistro hiện hữu: giữ nền giấy ngà, nâu chủ đạo, font Segoe UI, icon nét mảnh và kiểu bảng/nút chung; không thêm gradient, card trang trí hay hiệu ứng. Render đã xem ở Stage 1000×640 và 1280×720; form FXML cũng đã render để kiểm tra cắt chữ và bố cục. Không redesign màn hình cũ.
- `mvn -o clean compile`: BUILD SUCCESS, 65 source file. `mvn -o test`: 72 test, 0 lỗi/thất bại, 30 integration/UI test bỏ qua theo cấu hình mặc định. UI integration cô lập chạy với `-Dfoodmanagement.integrationTest=true`: 2/2 test thành công, có timeout; bao phủ FXML/điều hướng, lọc/trạng thái, tạo hợp lệ, dữ liệu sai/trùng tên, dữ liệu sửa cũ/mất, lỗi tải và chặn STAFF.
- Kiểm thử nghiệp vụ/MySQL chạy riêng: `PromotionManagementIntegrationTest` 4/4, `PromotionServiceTest` 7/7, `FoodServiceTest` 4/4; tổng 15 test, không lỗi/thất bại/skip. Không chạy lại full integration FXML đã có cảnh báo treo.
- Truy vấn MySQL chỉ đọc sau kiểm thử xác nhận baseline như trước: 12 bàn, 5 danh mục, 24 món, 2 khuyến mại, 1 OPEN, 30 PAID, 0 CANCELLED, 31 chi tiết, 30 hóa đơn; không còn fixture `testday6promo`. Không chạy schema hoặc seed.
- Kiểm tra DPI 125%, thao tác bàn phím vật lý và review thủ công trên máy người dùng vẫn thuộc backlog UI/UX cuối dự án. Cảnh báo deadlock khi dọn FXML fixture và lần treo integration tổng thể từ Prompt 1 vẫn mở để review ở Prompt 3.
- `REQUIREMENTS.md` giữ nguyên thay đổi sẵn có của người dùng. Không commit hoặc push; các thay đổi Prompt 2.1 và 2.2 vẫn chưa commit.

## Ngày 6 — Prompt 2.3: Backend tạo và mở đơn hàng theo bàn

- **Trạng thái: CHỜ NGHIỆM THU.** Bổ sung `OrderRepository`, `OrderDao`, `OrderOpenResult`, `OrderDataIntegrityException` và `OrderService`; chưa nối giao diện bán hàng.
- Service xác minh session và đọc lại trạng thái/vai trò tài khoản ở DB. Theo `docs/requirements.md` và UC-07, ADMIN và STAFF có thể mở/tạo đơn; `created_by` luôn lấy từ session.
- `openOrCreateForTable(tableId)` xác nhận ID, khóa dòng bàn bằng `SELECT is_active ... FOR UPDATE`, rồi khóa/đọc các đơn OPEN trên cùng Connection. Bàn không tồn tại hoặc inactive bị từ chối; inactive có OPEN và nhiều OPEN được báo là dữ liệu bất nhất, không tự sửa. Nếu có một OPEN thì trả đúng bản ghi cũ, giữ nguyên người tạo/thời gian; nếu chưa có thì insert OPEN và đọc lại bằng generated key trong cùng transaction.
- Transaction dùng cùng thứ tự khóa với `RestaurantTableDao` (dòng bàn trước, đơn sau), rollback khi lỗi, đóng tài nguyên bằng try-with-resources. UNIQUE `orders.active_table_id` giữ vai trò ràng buộc cuối. Deadlock/lock timeout được đổi thành lỗi nghiệp vụ tiếng Việt, không retry vô hạn. Không đổi schema/seed; bàn vẫn suy ra trạng thái từ đơn OPEN.
- API cho Prompt 2.4: `OrderService.openOrCreateForTable(long)`, `findById(long)`, `findOpenByTableId(long)`, `hasOpenOrder(long)`, `findDetailsByOrderId(long)`. Mọi API kiểm tra phân quyền tại Service; đọc chi tiết chưa thực hiện thêm/sửa/xóa món.
- Tệp thêm: `src/main/java/com/foodmanagement/dao/OrderDao.java`, `OrderRepository.java`, `OrderOpenResult.java`, `OrderDataIntegrityException.java`, `src/main/java/com/foodmanagement/service/OrderService.java`, `src/test/java/com/foodmanagement/service/OrderServiceTest.java`, `src/test/java/com/foodmanagement/dao/OrderManagementIntegrationTest.java`.
- `mvn clean compile`: BUILD SUCCESS, 70 source file. `mvn test`: 88 test, 0 lỗi/thất bại, 36 integration/UI test bỏ qua theo cấu hình mặc định; 10 `OrderServiceTest` đều qua.
- MySQL integration trong sandbox ban đầu timeout ở bước mở socket. Chạy lại ngoài sandbox theo quyền đã cấp cho kiểm thử: `OrderManagementIntegrationTest` 6/6 và `RestaurantTableManagementIntegrationTest` 6/6, đều qua; xác nhận 2 session/kết nối mở cùng bàn hội tụ về một đơn OPEN, race mở đơn/ngừng bàn giữ trạng thái nhất quán, insert lỗi rollback và lịch sử PAID/CANCELLED không đổi. Audit read-only riêng sau đó 1/1 qua.
- Snapshot chỉ đọc sau test: 12 bàn, 5 danh mục, 24 món, 3 khuyến mại, 1 đơn OPEN, 30 PAID, 0 CANCELLED, 31 chi tiết, 30 hóa đơn; không còn fixture `testday6order_`. **Số khuyến mại hiện tại là 3 so với 2 trong snapshot Prompt 2.2 trước đó**; Prompt 2.3 và các test này không ghi bảng khuyến mại, nên giữ nguyên dữ liệu hiện có, không xóa hoặc hiệu chỉnh.
- Không chạy lại full FXML integration đã có cảnh báo deadlock/treo từ trước. Git vẫn có thay đổi Prompt 2.1/2.2 và chỉnh sửa `REQUIREMENTS.md` sẵn có; đã giữ nguyên, không commit/push. Không triển khai gọi món, cập nhật chi tiết, tính tiền, khuyến mại trên đơn hoặc thanh toán.

## Ngày 6 — Prompt 2.4: Giao diện bán hàng và gọi món

- **Trạng thái: HOÀN THÀNH, CHỜ NGƯỜI DÙNG NGHIỆM THU.** Bổ sung màn hình POS và nghiệp vụ thêm món có ghi MySQL thật. Chưa triển khai Prompt 2.5/2.6, thanh toán, hóa đơn, giảm khuyến mại, sửa ghi chú, xóa món hoặc điều chỉnh số lượng thủ công. Không sửa `database/schema.sql`, `database/seed.sql` hoặc `REQUIREMENTS.md`.
- Sidebar có mục Bán hàng cho ADMIN/STAFF. `SalesController` dùng `AppNavigator`, `UiTaskRunner` và các service; không truy cập JDBC. Bàn được tải từ trạng thái suy ra hiện có: thao tác chủ động mới mở/tạo đơn, bàn đang phục vụ mở lại đơn OPEN, bàn inactive hoặc có trạng thái bất nhất bị chặn. Rời màn hình không hủy đơn.
- POS có vùng thực đơn và vùng đơn hiện tại; đọc món đang bán và danh mục hoạt động từ DB, tìm kiếm không phân biệt dấu, lọc danh mục, trạng thái tải/rỗng/lỗi, giá VND, số lượng/đơn giá snapshot/thành tiền/tạm tính. Gọi món gửi Service chạy nền và chỉ cập nhật giao diện khi nhận dòng đã ghi thành công. Quay lại bàn rồi mở lại đọc được đúng dữ liệu đã lưu.
- API thêm mới: `OrderRepository.addFoodToOpenOrder(orderId, foodId, quantity)`, `OrderDao.addFoodToOpenOrder(...)`, `OrderService.addFoodToOpenOrder(...)` và kết quả `OrderItemAddResult`. Service kiểm tra ADMIN/STAFF, session/tài khoản còn hiệu lực, mã và số lượng 1–1000; giá luôn lấy tại backend trong transaction. Thêm `CategoryService.findActiveForSales()` chỉ đọc cho ADMIN/STAFF; các API quản trị danh mục vẫn ADMIN-only.
- Transaction khóa theo thứ tự bàn → đơn → danh mục → món → dòng chi tiết. Trước khi ghi, kiểm tra bàn còn hoạt động, đơn OPEN và đúng bàn, món còn kinh doanh, danh mục đang hoạt động. Rollback được kiểm thử bằng lỗi xảy ra sau INSERT nhưng trước khi đọc lại dòng. Không retry tự động.
- Quy tắc gộp: chỉ tăng số lượng của cùng food ID khi tên snapshot khớp chính xác theo byte, đơn giá hiện tại bằng đơn giá snapshot và ghi chú là NULL. Giá/tên đã đổi hoặc dòng có ghi chú sẽ được giữ riêng; không cập nhật lại giá hay tên lịch sử. Khuyến mại hết hạn/vô hiệu hóa không ngăn gọi món đủ điều kiện và không tự động giảm giá. Kiểu tiền dùng `BigDecimal` và `DECIMAL`; không có cột tổng đơn cần đồng bộ trong schema hiện tại.
- Tệp mới cho Prompt 2.4: `src/main/java/com/foodmanagement/dao/OrderConnectionProvider.java`, `src/main/java/com/foodmanagement/dao/OrderItemAddResult.java`, `src/main/java/com/foodmanagement/ui/controller/SalesController.java`, `src/main/resources/fxml/sales.fxml`, `src/test/java/com/foodmanagement/dao/OrderItemAddIntegrationTest.java`, `src/test/java/com/foodmanagement/ui/SalesUiIntegrationTest.java`. Tệp tích hợp/được mở rộng: `OrderDao`, `OrderRepository`, `OrderService`, `CategoryService`, `Main.java`, `AppControllerFactory`, `IconFactory`, `MainController`, `main.fxml`, `app.css`, `OrderServiceTest`, `CategoryServiceTest`, và tiến độ này. Các thay đổi chưa commit của Prompt 2.1–2.3 cùng nội dung người dùng có sẵn trong `REQUIREMENTS.md` vẫn được giữ.
- Áp dụng `$unslop` cho JavaFX/FXML/CSS theo Warm Bistro Desktop: nền ngà, nâu chủ đạo, Segoe UI, icon nét mảnh và CSS dùng chung; không thêm gradient/hiệu ứng trang trí, không redesign phần khác. Đã render và xem POS ở Stage 1000×640 và 1280×720; bố cục hai vùng, nút gọi món, trạng thái đơn, giá và tạm tính đọc rõ. Không phát hiện clipping hoặc nút bị che. Không phát sinh mục UI backlog mới.
- `mvn clean compile`: BUILD SUCCESS, biên dịch 73 source file. `mvn test`: 101 test được phát hiện; 56 chạy, 0 lỗi/thất bại; 45 integration/UI test được bỏ qua theo cấu hình mặc định. MySQL integration gọi món: 7/7; hồi quy tạo/mở đơn, bàn, món, danh mục và khuyến mại: 24/24; JavaFX → Service → DAO → MySQL cho ADMIN/STAFF: 2/2. Các test có fixture UUID riêng, timeout hữu hạn, dọn fixture do test tạo và đối chiếu baseline trước/sau.
- Baseline chỉ đọc trước và sau các fixture Prompt 2.4: 12 bàn, 5 danh mục, 24 món, 3 khuyến mại, 1 đơn OPEN, 30 PAID, 0 CANCELLED, 31 chi tiết, 30 hóa đơn. Giữ nguyên số khuyến mại 3; không xóa hoặc khôi phục bản ghi. Không chạy schema/seed.
- `git diff --check` sạch. Không commit hoặc push. Cảnh báo còn lại: JavaFX unnamed module, API TableView deprecated sẵn có, cảnh báo LF/CRLF và các integration FXML tổng thể từng có deadlock/treo vẫn chưa chạy lại ở chế độ toàn bộ; các nhóm nghiệp vụ cần thiết đã chạy riêng có timeout/cleanup. Chưa bắt đầu Prompt 2.5 hoặc 2.6.

## Ngày 6 — Prompt 2.5: Cập nhật đơn hàng và tính tiền

- **Trạng thái: HOÀN THÀNH, CHỜ NGƯỜI DÙNG NGHIỆM THU.** Bổ sung chỉnh sửa dòng món và tính tạm tính vào POS; không triển khai giảm khuyến mại, thanh toán, hóa đơn, hủy đơn hoặc Prompt 2.6. Không sửa `database/schema.sql`, `database/seed.sql` hoặc `REQUIREMENTS.md`.
- API thêm: `OrderRepository/OrderDao.changeDetailQuantity(orderId, detailId, delta)`, `updateDetailNote(...)`, `deleteDetail(...)`, `findSummaryByOrderId(...)`; Service tương ứng xác thực phiên, tài khoản còn hoạt động và role ADMIN/STAFF trước mọi thao tác. Thay đổi số lượng là tương đối `+1/-1`, giới hạn 1–1000; không nhận số lượng tuyệt đối từ giao diện cũ.
- Tăng món chỉ được phép khi bàn còn hoạt động, đơn vẫn OPEN, danh mục/món hiện tại đủ điều kiện kinh doanh và tên cùng giá hiện hành khớp snapshot của dòng đã gọi. Nếu đổi tên/giá, tăng dòng cũ bị từ chối để nhân viên gọi món mới theo giá hiện hành. Giảm hoặc xóa vẫn được phép nếu món/danh mục đã ngừng hoạt động; luôn giữ `food_id`, tên snapshot và giá snapshot của dòng còn lại.
- Ghi chú được `strip`, lưu NULL khi rỗng, hỗ trợ Unicode và giới hạn 255 code point theo cột `VARCHAR(255)`. Sửa ghi chú không thay đổi số lượng/đơn giá/tổng. Xóa kiểm tra đúng đơn OPEN và chỉ xóa dòng chi tiết. Xóa dòng cuối giữ đơn OPEN, tạm tính `0.00` và bàn OCCUPIED; không hủy đơn hoặc giải phóng bàn.
- `orders` không có cột lưu tổng tiền. `OrderDetail.lineTotal()` dùng `unit_price × quantity` không làm tròn; `OrderSummary` đọc header và các dòng trong một truy vấn nhất quán, rồi tính tạm tính bằng `BigDecimal`. Tạm tính phải nằm trong giới hạn `DECIMAL(14,2)` dùng cho `invoices.subtotal`; khi thêm/tăng, DAO đọc khóa các dòng hiện tại sau dòng đơn và kiểm tra khoản tiền dự kiến trước khi ghi. Không có VAT/phụ phí/khuyến mại. UI hiển thị thành tiền từ cùng công thức và lấy tạm tính do backend trả về.
- Các mutation dùng cùng connection/transaction; khóa theo thứ tự bàn → đơn → danh mục → món → chi tiết (các thao tác không cần món bỏ qua hai khóa giữa). Khóa dòng đơn tuần tự hóa thay đổi từ các kết nối độc lập; các dòng chi tiết khi kiểm tra giới hạn được khóa theo ID. Deadlock/lock timeout dùng thông báo nghiệp vụ có timeout hữu hạn, không retry vô hạn. Có kiểm thử rollback sau khi mutation đã ghi nhưng bước đọc lại chi tiết phát sinh lỗi.
- POS có nút tăng/giảm, giá snapshot, thành tiền, sửa ghi chú và xóa có xác nhận; giảm bị khóa ở số lượng 1. Dialog ghi chú giữ nội dung và mở khi lưu lỗi. JDBC chạy trên `UiTaskRunner`; trong khi mutation, các điều khiển bị khóa, rồi giao diện nạp lại summary từ DB sau cả thành công lẫn xung đột/lỗi. Request sequence và order ID chặn kết quả cũ ghi đè bàn/đơn khác. Trạng thái đơn rỗng hiển thị tạm tính 0.
- Tệp mới cho Prompt 2.5: `src/main/java/com/foodmanagement/dao/OrderDetailMutationResult.java`, `src/main/java/com/foodmanagement/model/OrderSummary.java`. Tệp mở rộng: `OrderDao.java`, `OrderRepository.java`, `OrderItemAddResult.java`, `OrderService.java`, `OrderDetail.java`, `SalesController.java`, `app.css`, `OrderServiceTest.java`, `OrderItemAddIntegrationTest.java`, `OrderManagementIntegrationTest.java`, `SalesUiIntegrationTest.java` và tài liệu tiến độ này. Không cần sửa `sales.fxml`; không phát sinh vấn đề cần thêm vào `docs/ui-backlog.md`.
- Áp dụng `$unslop` phù hợp JavaFX/FXML/CSS, giữ Warm Bistro Desktop hiện tại: nền ngà, nâu chủ đạo, Segoe UI, icon outline và nút gọn; không redesign. Đã render và xem ảnh POS ở 1000×640, 1280×720. Không thấy clipping, ghi chú dài dùng cell tự co giãn/cuộn danh sách. Ảnh: `target/ui-review/sales-1000.png`, `target/ui-review/sales-1280.png`.
- `mvn clean compile`: BUILD SUCCESS. `mvn test`: 115 test phát hiện, 59 chạy thành công, 56 integration/UI test skip theo cấu hình mặc định, 0 lỗi/thất bại. Integration chạy riêng trên MySQL: `OrderItemAddIntegrationTest` 17/17; `OrderManagementIntegrationTest` 6/6; `SalesUiIntegrationTest` 3/3. Hồi quy riêng cũng qua: `FoodManagementIntegrationTest`, `CategoryManagementIntegrationTest`, `PromotionManagementIntegrationTest`, `RestaurantTableManagementIntegrationTest`, `RestaurantTableDaoIntegrationTest`. UI integration bao phủ ADMIN/STAFF, tăng/giảm, ghi chú Unicode, hủy/xác nhận xóa, xóa dòng cuối, đơn rỗng, trạng thái bàn và mở lại đơn.
- Snapshot ban đầu và sau các fixture Prompt 2.5 được đối chiếu chỉ đọc, gồm số lượng bản ghi và tổng tiền: 12 bàn, 5 danh mục, 24 món, 3 khuyến mại, 3 đơn OPEN, 30 PAID, 0 CANCELLED, 36 chi tiết, 30 hóa đơn; giá trị chi tiết `2,316,000.00`, giá trị chi tiết OPEN `313,000.00`, tổng subtotal hóa đơn `2,003,000.00`, tổng tiền hóa đơn `2,003,000.00`. So sánh động trước/sau bằng nhau; fixture test đã dọn, dữ liệu nghiệm thu Prompt 2.4 và 3 khuyến mại được giữ nguyên. Không chạy schema/seed.
- `git diff --check` sạch. Git vẫn ở `main`, `HEAD` bằng `origin/main` tại `48bf9a1`; các thay đổi Prompt 2.1–2.5 và nội dung có sẵn của người dùng trong `REQUIREMENTS.md` còn chưa commit. Không commit/push. Cảnh báo LF/CRLF và JavaFX unnamed module vẫn hiện; không chạy full FXML integration tổng thể do cảnh báo deadlock/treo đã ghi từ trước, thay vào đó đã chạy các lớp liên quan riêng có timeout.

## Ngày 6 — Prompt 2.6: Tích hợp khuyến mại vào đơn hàng

- **Trạng thái: HOÀN THÀNH, CHỜ NGƯỜI DÙNG NGHIỆM THU.** Chỉ tính/hiển thị khuyến mại trên đơn OPEN và cập nhật tài liệu; không thêm thanh toán hoặc tạo hóa đơn Ngày 7. Không sửa `database/schema.sql`, `database/seed.sql` hay `REQUIREMENTS.md`.
- `OrderDao` đọc header, dòng chi tiết, liên kết khuyến mại hiện tại của món và một `CURRENT_TIMESTAMP` trong cùng SELECT. `OrderPricingService` dùng một thời điểm DB cho toàn đơn; chỉ dùng liên kết hiện tại nếu promotion hợp lệ, đang bật và thời gian thuộc `[starts_at, ends_at)`. `Promotion.isUsableAt` là predicate dùng chung cho menu, danh sách quản trị và đơn hàng. Dữ liệu liên kết/phần trăm không hợp lệ báo lỗi nghiệp vụ.
- Giá gốc lấy từ `unit_price` snapshot × số lượng. Giảm phần trăm tính bằng `BigDecimal`, làm tròn `HALF_UP` đến hai số lẻ theo từng dòng, rồi cộng subtotal/discount/total. Hạn mức đã được người dùng chấp thuận là `999999999999.99`. Tóm tắt đơn không ghi DB và không áp dụng lại khuyến mại cho PAID/CANCELLED; invoice cũ giữ nguyên.
- POS hiển thị ưu đãi còn hiệu lực ở menu; từng dòng có giá gốc, mức tiết kiệm, thành tiền sau ưu đãi; footer có tạm tính, giảm giá và tổng dự kiến. Không thêm điều khiển thanh toán. Giữ Warm Bistro Desktop và `$unslop`; render/đã xem ở 1000×640 và 1280×720, không thấy clipping.
- API lưu giá gốc khi gọi món không đổi. Do `order_details` hiện không có snapshot promotion và đơn OPEN được tính động, thay đổi trạng thái promotion hoặc liên kết món làm thay đổi lần đọc giá tiếp theo của đơn OPEN. Tài liệu `docs/architecture.md` ghi rõ chính sách và hợp đồng Ngày 7: thanh toán phải khóa order và tính lại từ snapshot dòng món trong transaction; không lấy tổng trên UI làm nguồn ghi invoice.
- Unit test mới kiểm tra ranh giới bắt đầu inclusive/kết thúc exclusive, làm tròn từng dòng, promotion tắt/hết hạn, link/phần trăm lỗi, đơn rỗng và giới hạn tổng. MySQL integration kiểm tra đổi link, phần trăm, trạng thái bật/tắt, đọc đồng thời với thay đổi promotion và giữ baseline tiền hóa đơn. JavaFX integration kiểm tra hiển thị mức giảm/tổng và refresh khi promotion bị tắt.
- Kiểm tra cuối: `mvn clean compile` BUILD SUCCESS (82 source file); `mvn test` 124 test phát hiện, 0 lỗi/thất bại, 59 integration/UI test bỏ qua theo cấu hình mặc định. Chạy MySQL riêng: `OrderItemAddIntegrationTest` 19/19, `OrderManagementIntegrationTest` 6/6, regression nhóm tài khoản/danh mục/món/khuyến mại/bàn và Promotion UI 34/34, `SalesUiIntegrationTest` 4/4; tất cả không lỗi/thất bại/skip. Không chạy lại full FXML integration tổng thể do cảnh báo treo/deadlock từ phiên trước.
- Audit DB chỉ đọc sau integration: 12 bàn, 5 danh mục, 24 món, 3 khuyến mại, 3 OPEN, 30 PAID, 0 CANCELLED, 31 dòng chi tiết, 30 invoice; tổng giá snapshot dòng `2,058,000.00`, dòng OPEN `55,000.00`, invoice subtotal `2,003,000.00`, invoice discount `0.00`, invoice total `2,003,000.00`. Snapshot Prompt 2.5 ghi 36 chi tiết / `2,316,000.00` / OPEN `313,000.00`; chênh lệch không được tự khôi phục vì có thể là thay đổi thủ công. Các DB fixture test chụp baseline động trước/sau và xác nhận không để lại thay đổi.
- `REQUIREMENTS.md` và các thay đổi Prompt 2.1–2.5 của người dùng được giữ nguyên. Không chạy schema/seed, không commit/push. Git vẫn ở `main`, `HEAD` bằng `origin/main` tại `48bf9a1`; Prompt 2.6 đang chờ nghiệm thu. Cảnh báo JavaFX unnamed module, API TableView deprecated sẵn có và LF/CRLF vẫn còn.

## Ngày 6 — Prompt 3: Review và tổng kiểm thử

- **Kết luận tại Prompt 3: PASS WITH WARNINGS.** Người dùng đã nghiệm thu để tiếp tục Prompt 4. Không thêm nghiệp vụ, không triển khai thanh toán/hóa đơn/PDF/AI, không sửa `database/schema.sql` hoặc `database/seed.sql`, không tạo migration, không commit/push ở bước đó.
- Nguyên nhân suite UI không chạy liền mạch được tái hiện: `FxmlSmokeIntegrationTest` gọi `Platform.exit()` sau lớp, trong khi `PromotionUiIntegrationTest` và `SalesUiIntegrationTest` lại gọi `Platform.startup()` trong cùng Surefire JVM; hai lớp sau lỗi `IllegalStateException: Platform.exit has been called`. Đã cấu hình Surefire `reuseForks=false` để mỗi lớp sở hữu vòng đời JavaFX riêng và `forkedProcessTimeoutInSeconds=180`. Sau sửa, ba lớp UI chạy liền mạch 10/10 và full suite thành công 124/124 trong 1 phút 17 giây.
- Deadlock lịch sử khi dọn FXML fixture không được tái hiện. `FxmlSmokeIntegrationTest` chạy 4/4 trong bốn lượt (riêng, trước và sau sửa Surefire, và full suite); các lượt hoàn tất cleanup. Đã kiểm tra đóng Stage trước khi cleanup và thứ tự xóa fixture food → promotion → category. Không còn dump/thread dump cũ đủ thông tin để xác định nguyên nhân của lần deadlock trước, nên không tuyên bố đã sửa deadlock đó.
- Kiểm tra khóa bằng hai connection MySQL với fixture riêng mô phỏng promotion → food `FOR UPDATE` và food → cập nhật cùng liên kết promotion; không nhận deadlock `1213` hoặc lock timeout. Fixture riêng được dọn. Không sửa thứ tự khóa production khi chưa có bằng chứng. Luồng đơn tiếp tục theo hợp đồng bàn → đơn → danh mục → món → chi tiết; mutations dùng cùng transaction, try-with-resources và rollback khi lỗi. Integration bao phủ mở bàn đồng thời, mở đơn/ngừng bàn, gọi món/cập nhật chi tiết và rollback.
- Review tính tiền xác nhận `BigDecimal`, không dùng `float`/`double` cho tiền; tính giảm từng dòng `HALF_UP`, áp dụng khuyến mại động chỉ cho đơn OPEN với một `CURRENT_TIMESTAMP` trong truy vấn tính giá, điều kiện `[bắt đầu, kết thúc)`. Đơn giá/tên snapshot không bị ghi đè. Giới hạn `999999999999.99` tương thích `DECIMAL(14,2)` của hóa đơn. Không tìm thấy đường ghi tiền hoặc cập nhật lịch sử hóa đơn trong Ngày 6.
- Review quyền xác nhận `PromotionService` giới hạn ADMIN; API bán hàng kiểm tra session, tài khoản còn hoạt động và vai trò ADMIN/STAFF ở Service; Controller dùng Service, không truy cập JDBC trực tiếp. SQL dùng `PreparedStatement`. Không thấy mật khẩu/cấu hình DB bị thêm vào Git hoặc log.
- Áp dụng `$unslop` cho JavaFX/FXML/CSS: đã xem ảnh khuyến mại và POS ở 1000×640, 1280×720 cùng form khuyến mại; giữ Warm Bistro Desktop, không thấy cắt chữ hoặc nút bị che, không phát sinh mục thẩm mỹ mới cho `docs/ui-backlog.md`. UI integration dùng Stage thật, MySQL và kiểm tra route ADMIN/STAFF, khuyến mại, POS, mở đơn, gọi món và cập nhật summary. Không có công cụ điều khiển desktop tương tác trong phiên, nên chưa thao tác thủ công trực tiếp trên cửa sổ ứng dụng OS.
- Kiểm thử: `mvn -o clean compile` BUILD SUCCESS, biên dịch 82 source file; `mvn -o test` mặc định phát hiện 124 test, 65 pass, 59 integration/UI skip theo property mặc định, không lỗi/thất bại. Nhóm DAO/MySQL chạy 51/51; FXML 4/4; Promotion UI 2/2; Sales UI 4/4. Sau sửa harness, full suite với `-Dfoodmanagement.integrationTest=true` chạy đủ 124/124, 0 failure/error/skip. Property dùng đúng theo README. Không có test bị vô hiệu hóa.
- Baseline JDBC chỉ đọc trước/sau giống hệt trên cả 9 bảng: 2 role, 4 user, 12 bàn, 5 danh mục, 3 khuyến mại, 24 món, 33 đơn (3 OPEN, 30 PAID, 0 CANCELLED), 31 chi tiết, 30 hóa đơn. Tổng snapshot chi tiết `2,058,000.00`, phần OPEN `55,000.00`, invoice subtotal `2,003,000.00`, discount `0.00`, total `2,003,000.00`. Hash dữ liệu các bảng khớp; trùng OPEN/bàn, bàn inactive có OPEN, orphan FK, số lượng/đơn giá và công thức hóa đơn sai đều bằng 0. Không còn fixture `testday6promo`, `testday6pos` hoặc `testday6lockprobe`. Không chạy schema/seed và không chỉnh dữ liệu demo.
- Cảnh báo: JavaFX vẫn nạp từ unnamed module; `AccountsController` có API `TableView` deprecated sẵn có; Git tiếp tục cảnh báo LF/CRLF nhưng `git diff --check` không có lỗi whitespace. Deadlock lịch sử nêu trên chưa có nguyên nhân gốc xác minh; suite hiện tại không tái hiện.
- Bàn giao Ngày 7: có `OrderSummary` và `OrderPricingService` để tái sử dụng phép tính; thanh toán cần nạp snapshot/tính lại trong cùng transaction giữ khóa đơn. API đọc snapshot hiện mở connection riêng và không khóa order, nên chưa thể dùng nguyên trạng làm giao dịch thanh toán nguyên tử. Schema lưu tổng discount trong invoice nhưng không lưu promotion/discount snapshot theo từng dòng; nếu PDF cần lịch sử ưu đãi chi tiết thì cần quyết định nghiệp vụ/schema ở Ngày 7. Chưa triển khai thanh toán hoặc hóa đơn.
- Tệp Prompt 3 thay đổi: `pom.xml`, mục này của `PROGRESS.md`. Các thay đổi Prompt 2.1–2.6 và thay đổi có sẵn của người dùng trong `REQUIREMENTS.md` được giữ nguyên. Tại thời điểm đó Git ở `main`, HEAD bằng `origin/main` tại `48bf9a1`, chưa commit/push.

## Ngày 6 — Prompt 4: Hoàn thiện tài liệu và kết thúc

- **Trạng thái: HOÀN TẤT, PASS WITH WARNINGS.** Các Prompt 2.1–2.6 đã được nghiệm thu; Prompt 3 đạt PASS WITH WARNINGS. Ngày 6 kết thúc tại đây; không triển khai thanh toán, hóa đơn/PDF, dashboard hoặc AI của các ngày sau.
- Cập nhật `README.md` về tính năng, chạy app và test; `PLAN.md` đánh dấu Ngày 6 hoàn tất; `docs/architecture.md`, `docs/erd.md` và `docs/usecase.md` mô tả mô hình/luồng Ngày 6, phép tính khuyến mại và giới hạn bàn giao thanh toán. `REQUIREMENTS.md` trong workspace được cập nhật trạng thái Ngày 6 trong khi giữ nguyên các nội dung chỉnh sửa sẵn có của người dùng. Không sửa `docs/ui-backlog.md`; hạng mục polish được giữ cho Ngày 10.
- Xác nhận lại bằng `mvn -o clean compile`: BUILD SUCCESS, 82 source file. Full suite `mvn -o '-Dfoodmanagement.integrationTest=true' test`: 124/124 pass, 0 failure/error/skip, BUILD SUCCESS trong 1 phút 23 giây. JavaFX unnamed-module warning và API `TableView` deprecated có sẵn vẫn được ghi nhận.
- Baseline JDBC chỉ đọc trước và sau suite khớp fingerprint SHA-256 trên cả 9 bảng, tổng 144 dòng. Số liệu giữ nguyên: 12 bàn, 5 danh mục, 24 món, 3 khuyến mại, 33 đơn (3 OPEN, 30 PAID, 0 CANCELLED), 31 chi tiết và 30 hóa đơn. Tổng giá snapshot dòng `2,058,000.00`, phần OPEN `55,000.00`; invoice subtotal `2,003,000.00`, discount `0.00`, total `2,003,000.00`. Không chạy schema/seed và không chỉnh dữ liệu demo.
- Cảnh báo còn lại: lần deadlock lịch sử khi dọn FXML fixture chưa tái hiện và không có dump để xác định nguyên nhân gốc; không kết luận rằng nguyên nhân đã được sửa. Chưa thao tác trực tiếp cửa sổ OS trong phiên này. Bàn giao Ngày 7 giữ nguyên: phải tính lại trong cùng transaction khóa đơn; không dùng snapshot API hiện tại như giao dịch nguyên tử; schema chưa lưu lịch sử ưu đãi theo từng dòng.

## Ngày 7 — Prompt 2.1: Backend thanh toán mô phỏng và hóa đơn

- **Trạng thái Prompt 2.1: HOÀN THÀNH KỸ THUẬT, CHỜ NGƯỜI DÙNG NGHIỆM THU.** Chỉ triển khai backend thanh toán và đọc hóa đơn; Ngày 7 chưa được đánh dấu hoàn tất. Không sửa `database/schema.sql`, `database/seed.sql`, giao diện, PDF hoặc thư viện phụ thuộc.
- Bổ sung `InvoiceDao`/`InvoiceRepository`, `PaymentService`, `PaymentRequest`, `InvoiceDetails` bất biến và exception nghiệp vụ có reason/message. `OrderDao.readPricingSnapshot(Connection, orderId)` cho phép tái sử dụng phép tính hiện tại trong cùng connection thanh toán; `OrderPricingService` và quy tắc khuyến mại Ngày 6 được giữ nguyên.
- API cho Prompt 2.2: `quoteOrder(orderId)`, `pay(PaymentRequest)`, `findInvoiceById(invoiceId)` và `findInvoiceByOrderId(orderId)`. Request mang quote đơn hàng đã xác nhận để so sánh; user ID/vai trò không nhận từ giao diện mà được lấy từ session. Service xác thực tài khoản hiện hành và transaction thanh toán khóa đọc lại trạng thái hoạt động/vai trò từ DB.
- CASH bắt buộc tiền nhận, không âm, tối đa hai chữ số thập phân, không vượt `DECIMAL(14,2)`, đủ tổng và tính tiền thừa bằng `BigDecimal`. TRANSFER_SIMULATED không nhận số tiền do người dùng nhập; backend đặt amount received bằng total và change bằng 0. Tổng 0 được hỗ trợ. Không có ngân hàng, API bên ngoài hay phương thức thật.
- Transaction dùng READ COMMITTED, xác thực tài khoản rồi theo hợp đồng bàn → đơn → chi tiết. Dòng chi tiết được khóa theo ID; một SELECT đọc snapshot món/khuyến mại và `CURRENT_TIMESTAMP` chung, sau đó tính lại bằng service Ngày 6. Không khóa promotion/food để tránh đảo thứ tự khóa đã có. Nếu quote khác snapshot hiện tại, trả `QUOTE_CHANGED` trước khi ghi. INSERT invoice, UPDATE đơn OPEN → PAID và đọc lại invoice nằm trong cùng transaction; mọi lỗi trước commit rollback. Mã `INV-<orderId>` là duy nhất theo order, phù hợp cột 30 ký tự; UNIQUE `invoices.order_id`, khóa bàn/đơn và kiểm tra affected rows ngăn thanh toán lặp.
- Hóa đơn lưu toàn bộ trường tiền/phương thức/thời điểm theo schema. Chi tiết đọc từ `OrderDetail` snapshot và tổng tiền lưu ở invoice, không tính lại khuyến mại lịch sử hoặc suy diễn discount theo từng món. Thanh toán thành công làm bàn AVAILABLE theo logic suy ra từ không còn đơn OPEN; lỗi giữ đơn OPEN, bàn OCCUPIED và chi tiết nguyên vẹn.
- Bổ sung 15 test: quy tắc tiền và quyền; MySQL CASH/transfer; hóa đơn và chi tiết snapshot; stale quote; xác thực lại tài khoản bị khóa trong transaction; thanh toán trùng đồng thời; tranh chấp với sửa/hủy; rollback thật sau khi INSERT invoice. Đồng bộ bằng latch/barrier và timeout hữu hạn, không dùng `Thread.sleep`; fixture được dọn sau mỗi test.
- Kiểm thử: `mvn -o clean compile` BUILD SUCCESS (89 source files); `mvn -o test` 139 test phát hiện, 73 pass, 66 integration/UI skip theo mặc định; `mvn -o '-Dfoodmanagement.integrationTest=true' test` 139/139 PASS, 0 lỗi/thất bại/skip. Trong lượt tích hợp, `SalesUiIntegrationTest` 4/4 và `FxmlSmokeIntegrationTest` 4/4; lỗi timing POS lịch sử không tái hiện. Không sửa hoặc nới assertion UI.
- Fingerprint SHA-256 và số dòng trước/sau integration khớp trên đủ 9 bảng, tổng 144 dòng: roles 2, users 4, restaurant_tables 12, categories 5, promotions 3, foods 24, orders 33, order_details 31, invoices 30. Không còn fixture test; không chạy schema/seed và không thay đổi dữ liệu demo.
- Cảnh báo hiện tại: JavaFX unnamed-module warning và API `TableView` deprecated có sẵn vẫn xuất hiện; Git báo LF/CRLF trên `OrderDao.java`. Branch `main`, HEAD và local `origin/main` cùng ở `6f30197`; chưa làm mới ref từ remote. Thay đổi `REQUIREMENTS.md` có trước của người dùng vẫn được giữ nguyên; không commit/push. Không triển khai UI, PDF, Prompt 2.2 hoặc Ngày 8.

## Ngày 7 — Prompt 2.2: Giao diện thanh toán mô phỏng

- **Trạng thái: HOÀN THÀNH KỸ THUẬT, CHỜ NGƯỜI DÙNG NGHIỆM THU.** Tích hợp modal thanh toán vào POS; không viết lại backend Prompt 2.1. Không thêm thư viện PDF, xuất PDF, lịch sử hóa đơn, schema/seed hoặc nghiệp vụ Ngày 8. `REQUIREMENTS.md` được giữ nguyên.
- Thêm `PaymentDialogController` và `payment.fxml`; sửa `SalesController`, `sales.fxml`, `AppControllerFactory`, `Main` và `app.css`. Factory chỉ mở controller cho ADMIN/STAFF. Nút Thanh toán chỉ hoạt động với đơn OPEN có món, menu đã tải, session hợp lệ và không có thao tác sửa/thanh toán khác.
- Dialog lấy quote mới nhất qua `PaymentService.quoteOrder`; controller không tự tính giảm giá. CASH dùng `BigDecimal`, kiểm tra dấu, scale, giới hạn DECIMAL(14,2), đủ tiền và tiền thừa; có nút Vừa đủ, hỗ trợ tổng 0. TRANSFER_SIMULATED gửi `amountReceived = null`, không gọi dịch vụ ngoài. Khi gặp `QUOTE_CHANGED`, cập nhật toàn bộ quote, kiểm tra lại tiền nhận và yêu cầu xác nhận chủ động; không tự retry.
- Thanh toán và quote chạy bằng `UiTaskRunner`. Nút xác nhận/đóng/phương thức bị khóa đúng lúc đang xử lý; lỗi commit chưa rõ được đối soát bằng hóa đơn và trạng thái đơn trước khi cho thao tác lại. Sau thành công hiển thị mã hóa đơn/tổng/phương thức/tiền nhận/tiền thừa, xóa cart cũ và refresh bàn từ service. Lỗi refresh được báo riêng với kết quả thanh toán.
- Áp dụng `$unslop` phù hợp JavaFX 21/FXML/CSS: giữ Warm Bistro Desktop, màu giấy ngà/nâu, font và nút chung; phân cấp tổng tiền, giữ nội dung gọn, tăng tương phản radio chọn phương thức. Không thêm gradient, icon/trang trí dư thừa hoặc redesign POS. Đã xem ảnh Stage tiền mặt, chuyển khoản mô phỏng và thành công trong `target/ui-review/`; chưa kiểm tra Windows DPI 125% hay thao tác cửa sổ OS bằng chuột/bàn phím vật lý.
- Test bổ sung: 3 unit test tiền mặt/quote/request; 5 MySQL JavaFX test cho ADMIN CASH/double fire, STAFF chuyển khoản, đơn rỗng/hủy/thiếu tiền, quote thay đổi/xác nhận lại, session hết hiệu lực; 1 FXML/CSS smoke test. Theo dõi lỗi timing lịch sử `#addFoodButton`; chỉ bổ sung chờ đến khi cell/control được materialize, giữ nguyên assertion.
- `mvn -o clean compile`: BUILD SUCCESS, 90 source files. `mvn -o test`: 148 test, 0 lỗi/thất bại, 71 integration/UI skip theo cấu hình mặc định. `mvn -o '-Dfoodmanagement.integrationTest=true' test`: **148/148 PASS**, không skip. JavaFX tiếp tục cảnh báo unnamed module; API deprecated hiện có vẫn báo khi compile.
- Fingerprint trước/sau integration khớp toàn bộ 9 bảng, 144 dòng: categories 5, foods 24, invoices 30, order_details 31, orders 33, promotions 3, restaurant_tables 12, roles 2, users 4. SHA-256 từng bảng giữ nguyên; các fixture đã được dọn. Lần kết nối MySQL trong sandbox bị timeout; đã chạy fingerprint và integration ngoài sandbox theo quy trình được yêu cầu. Không chạy schema/seed.
- `PROGRESS.md`, mã nguồn POS, FXML/CSS và test là các thay đổi Prompt 2.2. Các thay đổi Prompt 2.1 đang chờ nghiệm thu vẫn giữ nguyên; thay đổi có trước của người dùng trong `REQUIREMENTS.md` vẫn còn. Branch `main`, HEAD `6f30197`; không commit/push. Chưa bắt đầu Prompt 2.3.

## Ngày 7 — Prompt 2.3: Backend xuất hóa đơn PDF

- **Trạng thái Prompt 2.3: HOÀN THÀNH KỸ THUẬT, CHỜ NGƯỜI DÙNG NGHIỆM THU.** Ngày 7 chưa được đánh dấu hoàn tất; không sửa giao diện thanh toán, schema/seed hoặc backend thanh toán, không bắt đầu Prompt 2.4.
- Bổ sung `org.apache.pdfbox:pdfbox:3.0.8` làm dependency PDF duy nhất. Đã tải từ Maven Central và build/test offline thành công sau khi cache dependency. PDFBox 3.0.8 là bản ổn định thuộc dòng 3.0 và tương thích Java 21 của dự án.
- Đóng gói Noto Sans static Regular/Bold v2.015 (`src/main/resources/fonts/*.ttf`, khoảng 844 KiB tổng cộng) cùng `OFL.txt` và attribution. Font được nhúng bằng `PDType0Font`, bao gồm ký tự tiếng Việt và `₫`; ký tự thiếu glyph làm tác vụ lỗi rõ ràng thay vì âm thầm mất nội dung. Giấy phép SIL Open Font License 1.1 cho phép phân phối font theo điều khoản kèm theo.
- Thêm `InvoicePdfService`, `InvoicePdfException`, `InvoicePdfMetadataRepository`, `InvoicePdfMetadataDao`, `InvoicePdfMetadata` và 9 unit test. API dùng cho Prompt 2.4: lấy `InvoiceDetails` qua `PaymentService.findInvoiceById(...)`, rồi gọi `InvoicePdfService.write(details, destination)`; `suggestedFileName(details)` tạo tên gợi ý an toàn. Service không phụ thuộc JavaFX, không tạo/thanh toán invoice và không ghi MySQL; DAO metadata chỉ đọc tên bàn/nhân viên hiện tại.
- PDF khổ A5 dọc, nền trắng/chữ đậm, ngày `dd/MM/yyyy HH:mm`, tiền tiếng Việt bằng `BigDecimal`. Chi tiết dùng tên/giá snapshot, số lượng và thành tiền trước khuyến mại; các tổng subtotal/discount/total/phương thức/tiền nhận/tiền thừa lấy nguyên trạng từ invoice. Hỗ trợ tổng 0 và cả `TRANSFER_SIMULATED`; không có mã giao dịch giả. Tên dài được xuống dòng theo glyph/chiều rộng; bảng lặp trên trang nội dung tiếp, hóa đơn nhiều trang có số trang và trang tổng kết riêng nếu tổng không còn vừa. Hóa đơn ghi rõ nội dung mô phỏng, không thay thế hóa đơn thuế.
- Chặn ghi đè tệp có sẵn; đích phải thuộc thư mục có sẵn/quyền ghi. Render vào tệp tạm cùng thư mục rồi tạo đích mới, kiểm tra kích thước và dọn tệp tạm/đích dở dang nếu lỗi. Không thêm FileChooser, mở hoặc in PDF.
- Unit test PDF: **9/9 PASS**, kiểm tra đọc ngược văn bản, glyph/font nhúng, tiền mặt có giảm, chuyển khoản không giảm, tổng 0, giá trị tối đa, dữ liệu sai/glyph thiếu, đường dẫn và không ghi đè, phân trang/nội dung dài. Integration test MySQL trong `InvoiceDaoIntegrationTest` xác nhận hóa đơn cũ vẫn dùng snapshot khi đổi tên/giá món và khuyến mại fixture; trước/sau xuất giữ nguyên cả chín fingerprint và fixture được dọn.
- Build/regression: `mvn -o clean compile` BUILD SUCCESS, 95 source files. `mvn -o test`: 158 tests, 86 PASS và 72 integration/UI skip, không lỗi. Full `mvn -o '-Dfoodmanagement.integrationTest=true' test`: lượt đầu gặp một lỗi selector UI thoáng qua ở `SalesUiIntegrationTest` (nút dòng chưa được tìm thấy); test class chạy riêng **9/9 PASS**, sau đó full suite chạy lại **158/158 PASS**, 0 skip/failure/error. Không sửa UI hoặc nới assertion. JavaFX unnamed-module warning và cảnh báo API deprecated sẵn có còn xuất hiện.
- Fingerprint JDBC chỉ đọc trước/sau lượt full integration thành công: cùng serializer với `InvoiceDaoIntegrationTest.snapshot()` — `SELECT * FROM <table> ORDER BY id`; mỗi ô cập nhật SHA-256 bằng null marker (1 byte), độ dài UTF-8 (4 byte big-endian), rồi giá trị `String.valueOf` UTF-8. Cả hai snapshot cùng tổng 144 dòng và toàn bộ hash:
  - `roles` 2 — `cffe0cd7ede14846f21c6e9920d5b40d3587b552cc8a62a9094ec63afcff7896`
  - `users` 4 — `9e67eff18749c7f895b2485a7ca12202b1cf6c73aeffbb8713e531a28cb3c468`
  - `restaurant_tables` 12 — `70d1e17401bd20c4240e1f45dc15dc8c82c7ff57cf1b31c8bf1e4b99d53460bd`
  - `categories` 5 — `a650ad0d10749e7f3b261154d226f0965d1040899395341f01993521098d1a72`
  - `promotions` 3 — `02277d9d30ad3a4e0bb55f04586b5aeac72796f60fbf7657c831d6ec05e766bf`
  - `foods` 24 — `ac8697d6544d217baeec4954aeb51655b0f83b1c5a7a43e074b613fd4fe3a8b2`
  - `orders` 33 — `7863715fd8249f728f4c0721700908022cc0371cc02f2cda8c6f81818384ff99`
  - `order_details` 31 — `431f51309a04c8c5ac3291198a7dcfb9b521778e9f3d843919b662d84e0b70b9`
  - `invoices` 30 — `8572ed63f73c8c963367ced539c8874bb2c0db7603cbe4df1c84b189915cf991`
- Các hash hiện khớp baseline Prompt 1 được ghi trong báo cáo phiên làm việc này. Prompt 2.2 có báo hash khác nhưng không lưu đủ hash/chi tiết serializer trong tài liệu repo để tái lập đối chiếu trực tiếp; không suy luận rằng dữ liệu giữa hai prompt chỉ giống nhau vì cùng 144 dòng. Không chạy `schema.sql`/`seed.sql` và không thay đổi dữ liệu demo.
- Đã render và xem trực quan hóa đơn thường có tiếng Việt/khuyến mại và hóa đơn giả định dài 10 trang; PDF mẫu/ảnh chỉ nằm trong thư mục `target/pdf-review/` đã ignore. Giới hạn dữ liệu: schema không lưu snapshot tên bàn và tên nhân viên, nên PDF truy xuất tên hiện tại; tổng discount chỉ có ở invoice, không phân bổ lại theo món. Thay đổi trước đó trong `REQUIREMENTS.md` được giữ nguyên; không commit/push.

## Ngày 7 — Prompt 2.4: Giao diện xem và xuất hóa đơn PDF

- **Trạng thái Prompt 2.4: HOÀN THÀNH KỸ THUẬT, CHỜ NGƯỜI DÙNG NGHIỆM THU.** Chỉ mở rộng trạng thái thanh toán thành công để xem và lưu PDF của hóa đơn vừa trả. Không triển khai lịch sử hóa đơn, không đánh dấu hoàn tất toàn bộ Ngày 7 và không bắt đầu Prompt 3/Ngày 8.
- Áp dụng `$unslop` cho JavaFX 21/FXML/CSS: giữ Warm Bistro Desktop, dùng màu giấy/ngà và màu nhấn nâu hiện có, chỉ thêm phân cấp gọn cho chi tiết hóa đơn/trạng thái PDF; không redesign POS hoặc thêm trang trí. Nội dung chi tiết nằm trong vùng cuộn, nút Đóng luôn nằm ở footer. Đã xem ảnh do JavaFX integration test chụp tại `target/ui-review/payment-success.png` và `target/ui-review/invoice-details.png`; không thấy clipping ngoài phần danh sách chi tiết được cuộn. Không phát hiện vấn đề thẩm mỹ cần chuyển sang `docs/ui-backlog.md`, nên không sửa backlog.
- Mở rộng `PaymentDialogController` và `payment.fxml` để xem mã hóa đơn/đơn hàng, bàn, thời điểm, nhân viên, dòng món với tên/đơn giá snapshot/số lượng/thành tiền, cùng các tổng và phương thức/tiền nhận/tiền thừa. Controller lấy chi tiết bằng `PaymentService.findInvoiceById(...)`; chỉ hiển thị số tiền lưu trong Invoice và `OrderDetail`, không tính lại khuyến mại hoặc tổng. `PaymentService` xác thực session, tài khoản còn hoạt động và role ADMIN/STAFF trước khi đọc. Tên bàn/nhân viên lấy từ metadata hiện thời vì schema không lưu snapshot lịch sử; nếu truy vấn metadata lỗi, hóa đơn vẫn hiển thị với trường metadata báo không khả dụng.
- Bổ sung `InvoicePdfExportActions` và `JavaFxInvoicePdfExportActions`; cập nhật `AppControllerFactory` để cấp `InvoicePdfService` và adapter cho controller. FileChooser mở trên JavaFX thread, dùng tên an toàn `suggestedFileName(...)` và bộ lọc PDF; hủy không làm gì. Truy vấn lại hóa đơn có kiểm tra quyền rồi gọi `InvoicePdfService.write(...)` trên `UiTaskRunner`, khóa thao tác xuất lặp trong khi chạy. Chuẩn hóa đuôi `.pdf`; service giữ nguyên quy tắc không ghi đè/tệp tạm. Thành công hiện thông báo cho phép chọn mở; `Desktop` API chỉ mở đúng tệp vừa lưu và chạy ngoài JavaFX thread. Lỗi ghi/mở PDF được báo riêng, không thay đổi trạng thái PAID hoặc tạo invoice mới.
- Tệp Prompt 2.4: thêm `src/main/java/com/foodmanagement/ui/InvoicePdfExportActions.java` và `JavaFxInvoicePdfExportActions.java`; mở rộng `src/main/java/com/foodmanagement/ui/controller/PaymentDialogController.java`, `src/main/java/com/foodmanagement/ui/AppControllerFactory.java`, `src/main/java/com/foodmanagement/service/InvoicePdfService.java`, `src/main/resources/fxml/payment.fxml`, `src/main/resources/css/app.css`, `src/test/java/com/foodmanagement/ui/SalesUiIntegrationTest.java`, `src/test/java/com/foodmanagement/ui/FxmlSmokeIntegrationTest.java`, `src/test/java/com/foodmanagement/ui/controller/PaymentDialogControllerTest.java` và mục tiến độ này. `docs/ui-backlog.md`, schema, seed và nội dung sẵn có trong `REQUIREMENTS.md` không bị sửa trong Prompt 2.4.
- `mvn -o clean compile`: BUILD SUCCESS, 97 source files. `mvn -o test`: 159 tests phát hiện, 87 PASS và 72 integration/UI test được skip theo cấu hình mặc định; 0 failure/error. `PaymentDialogControllerTest` 4/4 và `InvoicePdfServiceTest` 9/9 PASS. Full `mvn -o '-Dfoodmanagement.integrationTest=true' test`: **159/159 PASS**, không skip/failure/error; `SalesUiIntegrationTest` 9/9 và `FxmlSmokeIntegrationTest` 5/5 PASS. Có cảnh báo JavaFX unnamed module và API deprecated sẵn có.
- Kiểm thử JavaFX xác nhận ADMIN/CASH và STAFF/TRANSFER_SIMULATED xem đúng hóa đơn; PDF đọc lại được bằng PDFBox và có tiếng Việt; FileChooser được gọi trên JavaFX thread, metadata/PDF/open chạy ngoài thread; xuất lặp bị khóa; hủy lưu không tạo tệp; tệp cũ không bị ghi đè; lỗi đường dẫn và lỗi mở được báo mà hóa đơn vẫn PAID; không tạo invoice thứ hai; đóng dialog làm POS/bàn hoạt động trở lại. Adapter FileChooser/OS được thay bằng fake trong test, không phụ thuộc tương tác hệ điều hành.
- Theo dõi regression selector: một lượt `SalesUiIntegrationTest` trước đó gặp control của dòng chưa được materialize khi test tra selector; nguyên nhân quan sát được là đồng bộ với virtualized ListCell. Đã thêm chờ control hiện diện trước khi thực hiện thao tác và vẫn giữ assertion gốc; lượt chạy class riêng sau thay đổi 9/9 và full suite lượt này 159/159 PASS. Đây là giảm race đã quan sát, chưa kết luận mọi flakiness JavaFX đã được xử lý. Không tăng timeout tùy tiện hoặc bỏ assertion.
- Fingerprint JDBC chỉ đọc trước/sau full integration, dùng cùng serializer với `InvoiceDaoIntegrationTest.snapshot()` (`SELECT * ... ORDER BY id`, SHA-256 trên null marker, độ dài 4 byte big-endian và giá trị UTF-8). Cả hai lần đều **156 dòng**, hash giữ nguyên trên cả 9 bảng; không còn fixture test:
  - `roles` 2 — `cffe0cd7ede14846f21c6e9920d5b40d3587b552cc8a62a9094ec63afcff7896`
  - `users` 4 — `9e67eff18749c7f895b2485a7ca12202b1cf6c73aeffbb8713e531a28cb3c468`
  - `restaurant_tables` 12 — `70d1e17401bd20c4240e1f45dc15dc8c82c7ff57cf1b31c8bf1e4b99d53460bd`
  - `categories` 5 — `a650ad0d10749e7f3b261154d226f0965d1040899395341f01993521098d1a72`
  - `promotions` 3 — `02277d9d30ad3a4e0bb55f04586b5aeac72796f60fbf7657c831d6ec05e766bf`
  - `foods` 24 — `ac8697d6544d217baeec4954aeb51655b0f83b1c5a7a43e074b613fd4fe3a8b2`
  - `orders` 36 — `40735751d950f773608cccc675f722a41c882f7d5a138b601f7c2bc5f801eeb4`
  - `order_details` 38 — `0b51b4db25a2424440ff39aa380bb9ba61a98614cfebc98ce969e7e6738905ab`
  - `invoices` 32 — `8724154d51cd54fe9f47014025bc62cb17ce508ed3920d94ac67e38b6d18a4eb`
- Cảnh báo dữ liệu: snapshot hiện tại có 156 dòng, trong khi mục Prompt 2.3 ghi nhận 144 dòng (hiện orders 36/order_details 38/invoices 32; mục cũ ghi 33/31/30). Sai khác đã có trong fingerprint **trước** lượt integration Prompt 2.4 và toàn bộ snapshot giữ nguyên sau lượt chạy; không suy đoán nguyên nhân, không chạy schema/seed, không xóa/khôi phục dữ liệu. Vì vậy xác nhận được test không làm thay đổi baseline hiện tại, nhưng không khẳng định dữ liệu vẫn trùng baseline lịch sử Prompt 2.3.
- Không có công cụ điều khiển cửa sổ OS trong phiên này nên chưa thao tác smoke test thủ công; ảnh nêu trên là ảnh chụp tự động từ JavaFX integration test, không phải ảnh thao tác tay. Không commit/push. Git vẫn ở `main`, HEAD và local `origin/main` cùng `6f30197be3632d32bcffe2a1b7ae6cd715ba7e6a`; các thay đổi chờ nghiệm thu từ Prompt 2.1–2.3 và chỉnh sửa người dùng có trước trong `REQUIREMENTS.md` được giữ nguyên.

## Ngày 7 — Prompt 3: Review, kiểm tra an toàn và tổng kiểm thử

- **Trạng thái: REVIEW KỸ THUẬT HOÀN TẤT, CHỜ NGƯỜI DÙNG NGHIỆM THU. Chưa đánh dấu hoàn tất Ngày 7, chưa commit/push và chưa bắt đầu Prompt 4.** Không sửa schema/seed, không xóa/sửa dữ liệu MySQL, không thay đổi nghiệp vụ POS/khuyến mại.
- Điều tra dữ liệu chỉ đọc: Prompt 2.3 ghi 144 dòng (`orders` 33, `order_details` 31, `invoices` 30); trước và sau các lượt Prompt 3 là 156 dòng (`36/38/32`). Snapshot Prompt 3 trước/sau bằng nhau trên cả 9 bảng, theo đúng serializer JDBC SHA-256 đã ghi ở mục Prompt 2.4 (thứ tự PK `id`, null marker, độ dài UTF-8 4 byte big-endian, rồi giá trị UTF-8). Snapshot trước/sau Prompt 3 không chứng minh được lịch sử 144→156 đã được giải quyết.
- Các bản ghi hiện có ngoài dải seed: đơn 634 (bàn 1, actor 1, hiện PAID; mở 13/12/2026 22:12:35, hóa đơn 377 `INV-634`, chuyển khoản mô phỏng, tổng 20.000); đơn 635 (bàn 3, actor 2, OPEN, mở 13/12/2026 22:16:12); các đơn 1741 (bàn 1, OPEN, mở 14:58:34), 1742 (bàn 2, PAID, hóa đơn 378 `INV-1742`, tổng 78.500 từ subtotal 85.000 và giảm 6.500, thanh toán 15:06:26), 1743 (bàn 4, OPEN, mở 15:06:38). Chi tiết 969–975 gắn với các món seed và giá snapshot; hai hóa đơn hiện liên kết với 634 và 1742. Các bảng 1–4 là bàn seed. Không có dấu hiệu tên fixture `testday*` trong những bản ghi này.
- Các test tích hợp hiện tại dùng fixture bàn/tên ngẫu nhiên có tiền tố và teardown riêng; không tìm thấy fixture tồn dư sau full suite. Dấu hiệu hiện tại phù hợp với hoạt động ứng dụng trên bàn seed (có thể là thao tác tay hoặc smoke test), nhưng không có log thao tác bền vững hoặc snapshot theo từng dòng từ Prompt 2.3 để quy nguồn chính xác. Vì vậy nguyên nhân và ý định của người tạo các dòng vẫn **chưa xác định**; giữ nguyên toàn bộ dữ liệu, chờ người dùng xác nhận trước mọi đề xuất sửa/xóa.
- Review thanh toán: `PaymentService` kiểm tra ADMIN/STAFF và đọc lại tài khoản/role/active; DAO kiểm tra actor trong transaction, khóa bàn → đơn → chi tiết, kiểm tra đơn OPEN/đơn rỗng/đơn khác trên bàn/invoice đã tồn tại và so quote hiện tại trước khi ghi. Tiền dùng `BigDecimal`; UI không quyết định tổng; tiền mặt kiểm tra số nhận và tiền thừa, chuyển khoản dùng tổng server tính, hỗ trợ tổng 0. `uq_invoices_order` và `uq_invoices_number` cùng kiểm tra trạng thái ngăn thanh toán trùng. Runtime/SQL failures rollback; lỗi commit được UI đối soát bằng cách đọc invoice/order. Invoice number `INV-<orderId>` có kiểm tra UNIQUE; xung đột mã khác đơn sẽ thất bại an toàn, không có xung đột hiện tại.
- Review locking: `InvoiceDao` dùng `READ_COMMITTED` và cùng thứ tự bàn → đơn → chi tiết như mutation đơn; test bao phủ trả trùng, rollback và thanh toán song song với sửa/hủy. Thay đổi giá món không sửa `unit_price` snapshot của món đã gọi; giá/khuyến mại hiện tại được đọc trong một truy vấn pricing snapshot có `CURRENT_TIMESTAMP`, nên tính toán hóa đơn nhất quán theo snapshot của truy vấn mà không cần khóa thêm food/promotion. Cập nhật promotion sau truy vấn không làm thay đổi snapshot hóa đơn đang xử lý; không có bằng chứng về deadlock hoặc race gây dữ liệu lệch, nên không thêm khóa/isolation/schema.
- Review UI/controller: payment dialog chặn đóng trong lúc thanh toán/đối soát; luồng xem chi tiết/PDF có sequence để bỏ callback cũ. Phát hiện và sửa lỗi callback xuất/mở PDF có thể chạm node hoặc hiện alert sau khi dialog đóng: `onHidden` nay vô hiệu hóa `pdfExportSequence` và `pdfOpenSequence`. Controller vẫn lớn và gánh nhiều trạng thái dialog; không refactor diện rộng cuối ngày, có thể đánh giá tách trách nhiệm trong backlog kỹ thuật Ngày 10.
- Review JavaFX synchronization: `SalesUiIntegrationTest` và `FxmlSmokeIntegrationTest` dùng JavaFX pulse thay polling bằng `Thread.sleep`; selector dòng món vẫn gắn ID chi tiết, chờ control được materialize và giữ nguyên assertion. FXML smoke thay sleep cố định bằng barrier của `UiTaskRunner`, đồng thời đợi kết quả dialog trước truy vấn fixture. Helper tương tự trong `PromotionUiIntegrationTest` cũng chuyển sang pulse; hiện không còn `Thread.sleep` trong test UI. Chạy `SalesUiIntegrationTest` ba lượt Maven độc lập: lượt 1 **11/11 PASS**, lượt 2 **11/11 PASS**, lượt 3 **11/11 PASS**; đây là chưa tái hiện flakiness trong ba lượt này, không khẳng định tuyệt đối đã hết race.
- Bổ sung 3 test: hai regression đóng payment dialog khi xuất PDF/đang mở PDF và một test hai export đồng thời cùng đích, xác nhận đúng một export thắng, file PDF đọc được và không còn `.tmp`. Test cạnh tranh cùng đường dẫn PASS.
- Review PDF: PDFBox 3.0.8; Noto Sans Regular/Bold được nhúng và có OFL/attribution; dữ liệu invoice/line snapshot được in từ DB, không tính lại promotion hoặc chia discount theo món; metadata tên bàn/nhân viên là tên hiện tại vì schema không lưu snapshot lịch sử. Renderer wrap tên món, lặp header trang tiếp theo, trang tổng kết khi cần; đích dùng `CREATE_NEW`, tệp tạm cùng thư mục và cleanup. `Desktop.open` nhận đúng `Path`, không gọi shell. Hệ điều hành không được mở PDF thật trong test vì adapter được giả lập.
- Review ảnh tự động JavaFX theo `$unslop`: Warm Bistro Desktop được giữ nguyên; ảnh tiền mặt/chuyển khoản, trạng thái thành công và chi tiết hóa đơn cho thấy tổng/nút hành động đọc được, nội dung dài cuộn được và footer Đóng vẫn hiện. Không phát hiện clipping tái hiện trong ảnh cuối, không thêm mục `docs/ui-backlog.md`. Chưa thao tác smoke test bằng cửa sổ OS; cần người dùng kiểm tra thủ công trước nghiệm thu giao diện.
- Kiểm tra toàn vẹn DB chỉ đọc: số đếm bất thường đều 0 cho invoice trùng order/mã, invoice mồ côi hoặc gắn đơn chưa PAID, đơn PAID thiếu invoice, nhiều đơn OPEN trên bàn, chi tiết mồ côi, tổng tiền/tiền nhận/thừa không hợp lệ, chuyển khoản nhận/thừa sai và subtotal lệch tổng các dòng snapshot. Các FK, UNIQUE, CHECK kỳ vọng cho `orders`, `order_details`, `invoices` đều còn.
- Build/test cuối sau thay đổi Prompt 3: `mvn -o clean compile` **BUILD SUCCESS** (97 main sources); `mvn -o test` **162 test, 88 PASS, 74 integration/UI SKIP đúng do không bật flag, 0 failure/error**; `mvn -o '-Dfoodmanagement.integrationTest=true' test` **162/162 PASS, 0 skip/failure/error**. Nhóm riêng: `PaymentServiceTest` 3/3, `InvoiceDaoIntegrationTest` 8/8, `InvoicePdfServiceTest` 10/10, `PaymentDialogControllerTest` 4/4, `FxmlSmokeIntegrationTest` 5/5; Sales UI ba lượt như trên. Full suite hoàn tất lại sau khi đổi helper promotion.
- `git diff --check` sạch (chỉ cảnh báo chuẩn hóa LF/CRLF). `main` ở HEAD `6f30197be3632d32bcffe2a1b7ae6cd715ba7e6a`, bằng local `origin/main`; không fetch/commit/push. Các sửa đổi Prompt 2.1–2.4 và chỉnh sửa người dùng có trước trong `REQUIREMENTS.md` vẫn còn nguyên. Cảnh báo môi trường còn JavaFX unnamed-module và API deprecated sẵn có. Mức sẵn sàng kỹ thuật cho Prompt 4: **có**, nhưng nghiệm thu cuối Ngày 7 còn phụ thuộc xác nhận dữ liệu lịch sử và kiểm tra UI thủ công của người dùng.

## Ngày 7 — Prompt 4: Nghiệm thu và hoàn tất

- **Trạng thái: HOÀN TẤT, PASS WITH WARNINGS.** Người dùng xác nhận nghiệm thu Prompt 3, hoàn tất checklist thủ công đăng nhập → POS/gọi món → thanh toán tiền mặt/tiền thừa → chuyển khoản mô phỏng → xem/lưu/mở PDF → kiểm tra trạng thái bàn. Đây là xác nhận của người dùng; Codex không trực tiếp điều khiển cửa sổ hệ điều hành.
- Người dùng xác nhận hai lần thanh toán thử khoảng 14:58 và 15:06 ngày 14/12/2026 là thao tác có chủ ý và chấp nhận giữ dữ liệu hiện có. Baseline Prompt 2.3 là 144 dòng; Prompt 3 là 156 dòng; baseline trước kiểm thử Prompt 4 sau thao tác nghiệm thu là **163 dòng**. Việc xác nhận hai giao dịch không truy nguồn toàn bộ 12 dòng chênh lệch lịch sử; không xóa/sửa dữ liệu để khớp baseline cũ.
- Chụp snapshot JDBC read-only trước và sau test bằng cùng serializer `InvoiceDaoIntegrationTest.snapshot()`: `SELECT * FROM <table> ORDER BY id`; SHA-256 trên null marker, độ dài UTF-8 4 byte big-endian, rồi chuỗi UTF-8 của giá trị. Cả hai snapshot là 163 dòng và hash trên cả 9 bảng giữ nguyên:
  - `roles` 2 — `cffe0cd7ede14846f21c6e9920d5b40d3587b552cc8a62a9094ec63afcff7896`
  - `users` 4 — `9e67eff18749c7f895b2485a7ca12202b1cf6c73aeffbb8713e531a28cb3c468`
  - `restaurant_tables` 12 — `70d1e17401bd20c4240e1f45dc15dc8c82c7ff57cf1b31c8bf1e4b99d53460bd`
  - `categories` 5 — `a650ad0d10749e7f3b261154d226f0965d1040899395341f01993521098d1a72`
  - `promotions` 3 — `02277d9d30ad3a4e0bb55f04586b5aeac72796f60fbf7657c831d6ec05e766bf`
  - `foods` 24 — `ac8697d6544d217baeec4954aeb51655b0f83b1c5a7a43e074b613fd4fe3a8b2`
  - `orders` 38 — `67e20d69283b0c8039048470a11330923fd89fd6868828660899736e7856933f`
  - `order_details` 41 — `2fffde04d86d2ca9ddb74a25d184dd1d6b403dbf12d6ebcd1fae5e73eba5aef7`
  - `invoices` 34 — `97358dda08182e4b9f527aee5c3938efb85062b9f606c0b1c85a670d827f3fb8`
- Truy vấn integrity read-only trước/sau test đều sạch: invoice trùng order/mã, invoice mồ côi, invoice thuộc đơn chưa PAID, đơn PAID thiếu invoice, nhiều đơn OPEN trên một bàn, order_detail mồ côi, tiền/tổng sai, chuyển khoản nhận/thừa sai và subtotal lệch dòng snapshot đều **0**. FK/UNIQUE/CHECK yêu cầu còn đủ. Không chạy `schema.sql` hoặc `seed.sql`.
- Kiểm thử cuối: `mvn -o clean compile` BUILD SUCCESS với 97 source files; `mvn -o test` phát hiện 162, 88 chạy PASS và 74 integration/UI skip đúng do property mặc định; `mvn -o '-Dfoodmanagement.integrationTest=true' test` **162/162 PASS, 0 failure/error/skip**. Các nhóm Prompt 3 đã chạy riêng và ba lượt Sales UI đều 11/11 như ghi ở trên.
- Tài liệu cập nhật: `README.md`, `PLAN.md`, mục Prompt 4 này, một dòng trạng thái Ngày 7 trong `REQUIREMENTS.md`, `docs/architecture.md`, `docs/erd.md`, `docs/usecase.md`, `docs/ui-backlog.md`. Kế hoạch Ngày 8 dashboard/lịch sử/thống kê, Ngày 9 AI, Ngày 10 polish/tổng test và Ngày 11 tài liệu/đóng gói được giữ nguyên. Không đổi schema/seed, không thêm feature, không redesign/refactor.
- Giới hạn còn lại: dữ liệu lịch sử trước Prompt 3 không có snapshot theo dòng để quy nguồn chính xác; người dùng đã chấp nhận baseline hiện tại. PDF không phải hóa đơn thuế; tên bàn/nhân viên là tên hiện thời; discount lưu ở tổng invoice. Cảnh báo JavaFX unnamed module, API deprecated và một số mục DPI/keyboard/UI polish còn trong backlog Ngày 10.
- `REQUIREMENTS.md` còn thay đổi rewrite có trước của người dùng; cập nhật trạng thái Ngày 7 nằm trong cùng vùng diff với phần rewrite nên file được giữ ngoài index/commit, không hoàn tác. Không đưa cấu hình DB, `target`, PDF hoặc ảnh test vào Git; font Noto Sans đi cùng `OFL.txt` và attribution.

## Ngày 8 — Prompt 2.1, tạm dừng ở bước môi trường kiểm thử

- Người dùng xác nhận ADMIN và STAFF được xem toàn bộ lịch sử, chi tiết và xuất lại PDF. Thống kê doanh thu toàn cửa hàng dành cho ADMIN. Doanh thu món dùng giá trị trước giảm giá; bộ lọc ngày dùng múi giờ Asia/Ho_Chi_Minh.
- Baseline trước triển khai khớp Prompt 1, gồm 9 bảng và 163 dòng. `food_management_test` không hiển thị với tài khoản hiện tại. MySQL từ chối lệnh tạo database kiểm thử với tài khoản ứng dụng. Chưa khởi tạo schema hoặc seed ở bất kỳ database nào.
- Đã bổ sung cấu hình mẫu, công cụ khởi tạo chỉ cho database kiểm thử mới và kiểm tra URL cùng `SELECT DATABASE()` trên mọi kết nối integration qua `DatabaseConnection`. Thiếu cấu hình hoặc sai database sẽ dừng, không dùng cấu hình ứng dụng thay thế.
- Công cụ kiểm tra script `--validate` thành công mà không kết nối MySQL. Build offline thành công. Test mặc định có 165 test, 91 thành công, 74 bỏ qua, 0 lỗi hoặc thất bại. Ba test mới kiểm tra cơ chế chặn.
- Fingerprint SHA-256 của cả 9 bảng sau build/test khớp trước triển khai và baseline Prompt 1. Không phát sinh dữ liệu trên database chính.
- Chưa chạy integration suite vì môi trường riêng chưa sẵn sàng. Cần quản trị viên cấp tài khoản/quyền cho database kiểm thử và cấu hình cục bộ theo README.
- Chưa triển khai backend lịch sử, chi tiết và xuất lại PDF. Prompt 2.1 chưa hoàn tất. Chưa bắt đầu Prompt 2.2. Không thay đổi schema, seed, giao diện hoặc `REQUIREMENTS.md`.

## Ngày 8 — Prompt 2.1.1 hoàn thành backend lịch sử hóa đơn

- Quản trị viên đã tạo database kiểm thử riêng. Xác minh kết nối bằng tài khoản `food_test`, không có quyền toàn cục hiển thị. Database ban đầu không có bảng, routine, event hoặc trigger. `--initialize-empty` khởi tạo 9 bảng và seed trên database kiểm thử.
- Guard kiểm tra URL, database thực tế và từ chối tài khoản root. Test cũ chuyển điều kiện cấu hình sang file kiểm thử. Cấu hình ứng dụng và schema/seed gốc giữ nguyên.
- Regression trước triển khai đạt 165/165. Backend bổ sung tìm kiếm chuỗi thường, lọc ngày theo giờ Việt Nam và phương thức, phân trang có thứ tự ổn định, chi tiết hóa đơn PAID và xuất lại PDF qua dịch vụ Ngày 7. ADMIN và STAFF đều được đọc toàn bộ lịch sử sau khi kiểm tra tài khoản.
- Dữ liệu món và tổng tiền lấy từ snapshot đã lưu. Tên bàn và nhân viên là tên hiện tại do schema chưa lưu snapshot riêng.
- `mvn -o clean compile` thành công với 104 source. `mvn -o test` có 94 PASS, 76 SKIPPED, 0 FAIL/ERROR. `mvn -o '-Dfoodmanagement.integrationTest=true' test` đạt 170/170 PASS, 0 SKIPPED. Hai integration test lịch sử mới kiểm tra lọc, phân trang, quyền, snapshot và PDF.
- Sau regression, database kiểm thử còn 9 bảng, 141 dòng theo seed, 30 hóa đơn PAID và không có hóa đơn liên kết đơn sai trạng thái. Fingerprint SHA-256 của cả 9 bảng database chính khớp trước triển khai và Prompt 1, giữ nguyên 163 dòng.
- Còn cảnh báo JavaFX unnamed module và API deprecated đã có. Prompt 2.1 hoàn thành, sẵn sàng Prompt 2.2 sau review. Chưa triển khai giao diện, Dashboard, thống kê hoặc AI.

## Ngày 8 — Prompt 2.2 giao diện lịch sử hóa đơn

**Kết luận PASS WITH WARNINGS.** Chức năng và regression tự động đạt. Chưa nghiệm thu thủ công trên máy người dùng và chưa kiểm tra DPI 125%.

- Áp dụng `$unslop` cho JavaFX, FXML và CSS hiện có. Giữ Warm Bistro Desktop, dùng IconFactory, màu và typography hiện hành. Đã xem ảnh chụp JavaFX ở kích thước thông thường và 1000×600, điều chỉnh cột thao tác để nhãn hiển thị đầy đủ.
- Sidebar mở lịch sử cho ADMIN và STAFF. Bộ lọc mã, ngày và phương thức dùng Service, hỗ trợ Enter, xóa bộ lọc và phân trang tại database với 20 dòng mỗi trang. Làm mới chuyển về trang hợp lệ khi số kết quả giảm.
- Dialog hiển thị thông tin thanh toán, snapshot món và giá, ghi chú và tổng đã lưu. Tiền khách đưa và tiền thừa chỉ hiển thị cho tiền mặt. Tên bàn và nhân viên là nhãn hiện tại theo schema.
- Xuất PDF qua dịch vụ hiện có, hỗ trợ hủy và từ chối ghi đè. Truy vấn và xuất chạy ngoài luồng JavaFX. Màn hình xử lý lỗi kết nối, phiên và hóa đơn không tồn tại, bỏ kết quả khi view đã rời scene.
- Route kiểm tra vai trò, Service xác minh phiên và tài khoản còn quyền. STAFF xem và xuất được hóa đơn của nhân viên khác. Không có thao tác sửa hoặc xóa.
- `mvn -o clean compile` thành công với 107 source. `mvn -o test` đạt 100 PASS, 0 FAIL, 0 ERROR, 76 SKIPPED. `mvn -o '-Dfoodmanagement.integrationTest=true' test` đạt 176 PASS, 0 FAIL, 0 ERROR, 0 SKIPPED.
- Sáu test JavaFX mới kiểm tra điều hướng, bộ lọc, phân trang, chi tiết, xuất/hủy PDF, không ghi đè, lỗi phiên, truy vấn cũ và kích thước nhỏ. PDF thật được tạo trong thư mục tạm với metadata kiểm thử. Hộp chọn tệp và mở ứng dụng hệ thống được thay bằng adapter kiểm thử. FXML smoke và integration MySQL đều đạt. Guard bắt buộc `food_management_test` và tài khoản không phải root.
- Fingerprint trước và sau trùng cả 9 bảng. Database chính giữ nguyên 163 dòng, 34 hóa đơn, 34 đơn PAID, 4 đơn OPEN và doanh thu 2.247.000 VNĐ. Đối chiếu bằng giao dịch chỉ đọc.

| Bảng | Số dòng | SHA-256 trước và sau |
| --- | ---: | --- |
| roles | 2 | `cffe0cd7ede14846f21c6e9920d5b40d3587b552cc8a62a9094ec63afcff7896` |
| users | 4 | `9e67eff18749c7f895b2485a7ca12202b1cf6c73aeffbb8713e531a28cb3c468` |
| restaurant_tables | 12 | `70d1e17401bd20c4240e1f45dc15dc8c82c7ff57cf1b31c8bf1e4b99d53460bd` |
| categories | 5 | `a650ad0d10749e7f3b261154d226f0965d1040899395341f01993521098d1a72` |
| promotions | 3 | `02277d9d30ad3a4e0bb55f04586b5aeac72796f60fbf7657c831d6ec05e766bf` |
| foods | 24 | `ac8697d6544d217baeec4954aeb51655b0f83b1c5a7a43e074b613fd4fe3a8b2` |
| orders | 38 | `67e20d69283b0c8039048470a11330923fd89fd6868828660899736e7856933f` |
| order_details | 41 | `2fffde04d86d2ca9ddb74a25d184dd1d6b403dbf12d6ebcd1fae5e73eba5aef7` |
| invoices | 34 | `97358dda08182e4b9f527aee5c3938efb85062b9f606c0b1c85a670d827f3fb8` |

### Tệp Prompt 2.2

- Sửa `src/main/java/com/foodmanagement/Main.java`, `ui/AppControllerFactory.java`, `ui/IconFactory.java`, `ui/UiTaskRunner.java`, `ui/controller/MainController.java` trong cùng cây Java.
- Thêm `ui/InvoiceHistoryPresentation.java`, `ui/controller/InvoiceHistoryController.java`, `ui/controller/InvoiceHistoryDetailController.java` trong cây Java trên.
- Sửa `src/main/resources/css/app.css`, `src/main/resources/fxml/main.fxml`. Thêm `invoice-history.fxml` và `invoice-history-detail.fxml` trong thư mục fxml.
- Thêm `src/test/java/com/foodmanagement/ui/InvoiceHistoryUiTest.java`. Cập nhật `PROGRESS.md` và `docs/ui-backlog.md`.
- Các thay đổi từ Prompt 2.1.1 và `REQUIREMENTS.md` của người dùng được giữ nguyên. Không commit hoặc push.

### Nghiệm thu thủ công

Chạy `mvn -o javafx:run` từ thư mục dự án với JDK 21 và MySQL đang hoạt động.

- [ ] Đăng nhập ADMIN, mở Lịch sử hóa đơn.
- [ ] Tìm mã, lọc ngày và phương thức, xóa bộ lọc, chuyển trang.
- [ ] Mở chi tiết, xuất và mở PDF bằng ứng dụng hệ thống.
- [ ] Kiểm tra tiếng Việt, tên món, số lượng và tổng tiền.
- [ ] Đăng nhập STAFF, xem hóa đơn của nhân viên khác.
- [ ] Quay lại Bán hàng và các màn hình cũ phù hợp vai trò.

Còn cảnh báo JavaFX unnamed module, API deprecated và unchecked. Kiểm tra chuột, bàn phím, DPI và hộp thoại hệ thống cần người dùng xác nhận. Sẵn sàng review Prompt 2.2. Chưa bắt đầu Prompt 2.3.

## Ngày 8 — Prompt 2.3 backend thống kê

**PASS WITH WARNINGS.** Người dùng xác nhận đã nghiệm thu thủ công Prompt 2.2 và cho phép triển khai backend thống kê.

- `StatisticsService` kiểm tra phiên và đọc lại tài khoản, vai trò ADMIN trong database. STAFF bị từ chối. Khi tài khoản bị khóa hoặc đổi vai trò, phiên cũ bị kết thúc. Quyền lịch sử hóa đơn giữ nguyên.
- `StatisticsDao` và `StatisticsRepository` tổng hợp bằng SQL có tham số trong transaction chỉ đọc REPEATABLE READ. Các nhóm chỉ số dùng cùng snapshot. Chỉ tính hóa đơn gắn đơn PAID, có dòng món, subtotal khớp giá dòng và số tiền/phương thức hợp lệ.
- Doanh thu thực tế lấy tổng `total_amount`, trước giảm lấy `subtotal`, giảm giá lấy `discount_amount`. Trung bình chia cho số hóa đơn và làm tròn HALF_UP đến hai chữ số. Số món là tổng quantity.
- Giá trị bán món lấy `unit_price × quantity` trước giảm giá cấp hóa đơn. Nhóm theo `food_id`, lấy tên snapshot mới nhất trong kỳ và không lọc món đã ngừng bán. Xếp theo số lượng, giá trị và ID.
- Khoảng ngày bao gồm hai đầu theo Asia/Ho_Chi_Minh. SQL dùng `paid_at >= start` và `paid_at < end + 1 ngày`. DATETIME lưu giờ địa phương, không chuyển múi giờ lần nữa. Tối đa 366 ngày. Service bổ sung ngày/tháng và phương thức trống bằng 0.
- API `report(period, granularity)` mặc định top 5. Overload thứ ba nhận giới hạn 1–100. `today(granularity, topLimit)` và `currentMonth(granularity, topLimit)` dùng đồng hồ giờ Việt Nam.
- `mvn -o clean compile` thành công với 117 source. `mvn -o test` có 104 PASS, 0 FAIL, 0 ERROR, 78 SKIPPED. `mvn -o '-Dfoodmanagement.integrationTest=true' test` đạt 182 PASS, 0 FAIL, 0 ERROR, 0 SKIPPED.
- Bổ sung 4 unit test và 2 integration test thống kê. Fixture kiểm tra số tiền trùng nhau, nhiều dòng món, trạng thái, biên ngày/tháng/năm, snapshot, thứ hạng và quyền. Integration dùng food_management_test với food_test, guard vẫn bật. Sau chạy còn 141 dòng seed và không còn fixture thống kê.
- Đối chiếu API với SQL độc lập trên database chính trong giao dịch chỉ đọc. Kỳ 10/11/2026–14/12/2026 có 34 hóa đơn, 55 món, trước giảm 2.263.000 VNĐ, giảm 16.000 VNĐ, doanh thu 2.247.000 VNĐ, trung bình 66.088,24 VNĐ. Tiền mặt 24 hóa đơn, 1.648.500 VNĐ. Chuyển khoản 10 hóa đơn, 598.500 VNĐ.
- Ngày 15/12/2026 theo giờ Việt Nam có 0 hóa đơn, doanh thu 0. Tháng 12/2026 có 13 hóa đơn, doanh thu 1.022.000 VNĐ.

| Top món | Số lượng | Giá trị trước giảm (VNĐ) |
| --- | ---: | ---: |
| Bánh flan | 7 | 140.000 |
| Gỏi cuốn tôm thịt | 5 | 175.000 |
| Trà đào cam sả | 4 | 140.000 |
| Nước suối | 4 | 60.000 |
| Bò lúc lắc | 3 | 285.000 |

Fingerprint SHA-256 trước và sau trùng nhau. Database chính giữ 163 dòng, 34 hóa đơn, 34 đơn PAID và 4 đơn OPEN.

| Bảng | Số dòng | SHA-256 trước và sau |
| --- | ---: | --- |
| roles | 2 | `cffe0cd7ede14846f21c6e9920d5b40d3587b552cc8a62a9094ec63afcff7896` |
| users | 4 | `9e67eff18749c7f895b2485a7ca12202b1cf6c73aeffbb8713e531a28cb3c468` |
| restaurant_tables | 12 | `70d1e17401bd20c4240e1f45dc15dc8c82c7ff57cf1b31c8bf1e4b99d53460bd` |
| categories | 5 | `a650ad0d10749e7f3b261154d226f0965d1040899395341f01993521098d1a72` |
| promotions | 3 | `02277d9d30ad3a4e0bb55f04586b5aeac72796f60fbf7657c831d6ec05e766bf` |
| foods | 24 | `ac8697d6544d217baeec4954aeb51655b0f83b1c5a7a43e074b613fd4fe3a8b2` |
| orders | 38 | `67e20d69283b0c8039048470a11330923fd89fd6868828660899736e7856933f` |
| order_details | 41 | `2fffde04d86d2ca9ddb74a25d184dd1d6b403dbf12d6ebcd1fae5e73eba5aef7` |
| invoices | 34 | `97358dda08182e4b9f527aee5c3938efb85062b9f606c0b1c85a670d827f3fb8` |

### Tệp Prompt 2.3

- Thêm `StatisticsRepository.java`, `StatisticsDao.java` trong `src/main/java/com/foodmanagement/dao` và `StatisticsService.java` trong thư mục service.
- Thêm `StatisticsPeriod.java`, `StatisticsGranularity.java`, `RevenueOverview.java`, `RevenuePoint.java`, `PaymentStatistics.java`, `BestSellingFood.java`, `StatisticsReport.java` trong thư mục model.
- Thêm `src/test/java/com/foodmanagement/service/StatisticsServiceTest.java` và `src/test/java/com/foodmanagement/dao/StatisticsIntegrationTest.java`.
- Sửa `PROGRESS.md` và `docs/architecture.md`. Giữ các thay đổi trước đó và `REQUIREMENTS.md` của người dùng.

### Giới hạn

- Mỗi báo cáo thực hiện bốn truy vấn tổng hợp trong cùng snapshot. Truy vấn kiểm tra subtotal và xếp tên món có chi phí theo số dòng trong kỳ. EXPLAIN truy vấn lọc tháng trên dữ liệu hiện tại chọn `idx_invoices_paid_at`. Chưa đo tải lớn.
- Chưa triển khai UI, biểu đồ hoặc Dashboard. Không thay đổi schema, seed, cấu hình hoặc dữ liệu chính. Không commit hay push. HEAD vẫn là `653e09b`.
- Còn cảnh báo JavaFX unnamed module và API deprecated/unchecked từ mã hiện có. Sẵn sàng review trước Prompt 2.4. Chưa bắt đầu Prompt 2.4.

## Ngày 8 — Prompt 2.4 giao diện thống kê

**PASS WITH WARNINGS.** Giao diện và kiểm thử tự động hoàn thành. Nghiệm thu thủ công còn chờ người dùng.

- Áp dụng `$unslop` với Warm Bistro Desktop, CSS và IconFactory hiện có. Tiêu đề và bộ lọc nằm trên KPI, tiếp theo là biểu đồ doanh thu, phương thức thanh toán và top 5. Hai vùng cuối đặt cạnh nhau khi đủ rộng.
- Mặc định tháng hiện tại và nhóm ngày theo giờ Việt Nam. Hỗ trợ hôm nay, tháng này, khoảng tùy chọn tối đa 366 ngày, nhóm ngày/tháng và làm mới. Kỳ sai hoặc truy vấn lỗi xóa báo cáo cũ.
- KPI gồm doanh thu thực tế, số hóa đơn, giảm giá và trung bình. Thông tin phụ gồm doanh thu trước giảm và số lượng món. LineChart giữ mọi điểm và có tooltip. PieChart chỉ hiển thị khi có doanh thu, kèm số hóa đơn và tỷ trọng. Bảng giữ thứ tự món từ Service và chú thích giá trị trước giảm.
- ADMIN truy cập qua sidebar và kiểm tra tại Service. STAFF không thấy mục và bị từ chối khi tạo controller. Lịch sử hóa đơn vẫn dành cho ADMIN và STAFF. Tác vụ chạy nền, bỏ kết quả cũ và kết quả của view đã đóng.
- Đã chụp giao diện JavaFX dùng dữ liệu thật ở kích thước 1360×780 và 1000×600. Đã sửa bố cục khi thu hẹp và màu biểu đồ thanh toán. Ảnh nằm trong `target/ui-review` và có thể bị xóa khi chạy clean.
- Đối chiếu chỉ đọc từ 10/11/2026 đến 14/12/2026 cho subtotal 2.263.000 VNĐ, giảm 16.000 VNĐ, doanh thu 2.247.000 VNĐ, 34 hóa đơn, trung bình 66.088,24 VNĐ và 55 món. Tiền mặt có 24 hóa đơn với 1.648.500 VNĐ, chuyển khoản có 10 hóa đơn với 598.500 VNĐ. Top 5 khớp Prompt 2.3. Ngày 15/12 có doanh thu 0, tháng 12 có 1.022.000 VNĐ.
- Fingerprint SHA-256 của cả 9 bảng chính khớp trước và sau. Giữ nguyên 163 dòng, 34 hóa đơn, 34 đơn PAID và 4 đơn OPEN.
- `mvn -o clean compile` thành công với 118 source. `mvn -o test` có 109 PASS, 78 SKIPPED, 0 FAIL/ERROR. `mvn -o '-Dfoodmanagement.integrationTest=true' test` có 187 PASS, 0 SKIPPED, 0 FAIL/ERROR. Guard chỉ cho phép database kiểm thử và tài khoản không phải root.
- Năm test JavaFX mới kiểm tra quyền, mặc định và bộ lọc, nhóm, KPI, biểu đồ, bảng, trạng thái rỗng và tổng bằng 0, lỗi kết nối, phiên hết hiệu lực hoặc quyền thay đổi, làm mới, bố cục hẹp và kết quả bất đồng bộ đến muộn. FXML smoke và regression màn hình cũ đều đạt khi bật integration.

### Tệp Prompt 2.4

- Thêm `src/main/java/com/foodmanagement/ui/controller/StatisticsController.java`, `src/main/resources/fxml/statistics.fxml` và `src/test/java/com/foodmanagement/ui/StatisticsUiTest.java`.
- Sửa `Main.java`, `AppControllerFactory.java`, `IconFactory.java`, `MainController.java`, `main.fxml` và `app.css` để đăng ký route, sidebar và giao diện.
- Sửa `PROGRESS.md`, `docs/architecture.md` và `docs/ui-backlog.md`.

### Giới hạn và nghiệm thu

- Còn cảnh báo JavaFX unnamed module, API deprecated và unchecked trong mã hiện có. DPI 125%, thao tác bàn phím và mật độ biểu đồ với 366 ngày cần xem thêm trong đợt tinh chỉnh.
- Không sửa schema, seed, cấu hình chính hay REQUIREMENTS.md. Không triển khai Dashboard, chatbot hoặc xuất báo cáo. Không commit hoặc push. HEAD vẫn là `653e09b`.
- Sẵn sàng để người dùng review Prompt 2.4. Chưa bắt đầu Prompt 2.5.

## Ngày 8 — Prompt 2.5 Dashboard ADMIN và STAFF

**PASS WITH WARNINGS.** Người dùng đã nghiệm thu thủ công Prompt 2.4. Dashboard hoàn thành kiểm thử tự động, chờ nghiệm thu thủ công.

- Mở rộng tuyến Tổng quan trước đây được dựng trong `MainController`. Dashboard mới dùng FXML, CSS và IconFactory hiện có theo hướng Warm Bistro Desktop của `$unslop`.
- ADMIN thấy doanh thu hôm nay và tháng, hóa đơn hôm nay, đơn đang mở, biểu đồ 7 ngày, tình trạng phục vụ, top 5 món tháng và 5 hóa đơn gần nhất. Nút nhanh mở Bán hàng, Quản lý bàn, Lịch sử hóa đơn và Thống kê.
- STAFF thấy bàn trống, đang phục vụ, ngừng hoạt động, đơn đang mở và hóa đơn gần nhất. Nút nhanh mở Bán hàng và Lịch sử hóa đơn. Nhánh STAFF không gọi StatisticsService và không nhận DTO doanh thu hoặc top món.
- `DashboardDao` tổng hợp trạng thái bàn và số đơn OPEN trong một truy vấn chỉ đọc. `DashboardService` xác minh tài khoản, vai trò qua SalesAccess, dùng InvoiceHistoryService và StatisticsService theo quyền. Báo cáo tháng cung cấp cả KPI hôm nay và top món. Khi tuần đi qua tháng trước, Service đọc thêm các ngày còn thiếu.
- Tải nền qua UiTaskRunner. Làm mới xóa dữ liệu cũ, bỏ callback của view đã rời màn hình và chặn dữ liệu khi phiên thay đổi. Không polling.

### Đối chiếu database chính

Đọc lúc 15/12/2026 theo giờ Việt Nam. Bàn trống 8, đang phục vụ 4, ngừng hoạt động 0, đơn OPEN 4. Không có bàn ngừng hoạt động còn đơn OPEN.

| Chỉ số | Giá trị |
| --- | ---: |
| Doanh thu hôm nay | 0 VNĐ |
| Hóa đơn hôm nay | 0 |
| Doanh thu tháng 12 | 1.022.000 VNĐ |
| 09/12 | 110.000 VNĐ |
| 10/12–13/12 | 0 VNĐ mỗi ngày |
| 14/12 | 244.000 VNĐ |
| 15/12 | 0 VNĐ |

Top tháng gồm Bánh flan 5, Bò lúc lắc 2, Phở bò 2, Bún bò Huế 2 và Cơm chiên dương châu 2. Năm hóa đơn gần nhất theo thứ tự là INV-2025, INV-2024, INV-1742, INV-634 và DEMO-2026-0101.

Fingerprint SHA-256 của cả 9 bảng khớp trước và sau. Các giá trị trùng bảng fingerprint ở Prompt 2.3. Database chính giữ 163 dòng, 34 hóa đơn, 34 đơn PAID, 4 đơn OPEN và tổng doanh thu 2.247.000 VNĐ.

### Kiểm thử và tệp

- `mvn -o clean compile` thành công với 124 source. `mvn -o test` có 120 PASS, 80 SKIPPED, 0 FAIL/ERROR. `mvn -o '-Dfoodmanagement.integrationTest=true' test` có 200 PASS, 0 SKIPPED/FAIL/ERROR.
- 13 test mới gồm 6 test Service, 2 integration và 5 JavaFX. Kiểm tra quyền, kỳ qua tháng, số liệu, điều hướng, làm mới, dữ liệu rỗng, lỗi, phiên thay đổi, callback muộn và cửa sổ hẹp. Integration dùng food_management_test với guard tài khoản food_test.
- Ảnh JavaFX dùng dữ liệu thật nằm trong `target/ui-review`. Ảnh được tạo qua phiên hiển thị có kiểm soát và truy vấn chỉ đọc. Nghiệm thu đăng nhập và thao tác thủ công vẫn chờ người dùng.
- Thêm DashboardDao, DashboardRepository, DashboardOperations, DashboardData, DashboardService, DashboardController, dashboard.fxml, DashboardFixture và các test DashboardServiceTest, DashboardIntegrationTest, DashboardUiTest.
- Sửa Main.java, AppControllerFactory.java, AppNavigator.java, MainController.java, app.css, PROGRESS.md, docs/architecture.md và docs/ui-backlog.md.

### Giới hạn

- Còn cảnh báo JavaFX unnamed module, API deprecated và unchecked. DPI 125% và điều hướng bàn phím cần kiểm tra trong Ngày 10.
- Giữ nguyên schema, seed, cấu hình database chính và REQUIREMENTS.md. Không triển khai AI, không commit hoặc push. HEAD vẫn là `653e09b`.
- Sẵn sàng review Prompt 2.5. Chưa bắt đầu Prompt 3 hoặc Ngày 9.

## Ngày 8 — Prompt 3 — Review tích hợp và tổng kiểm thử

**PASS WITH WARNINGS**. Báo cáo chi tiết, danh sách tệp và fingerprint từng bảng nằm trong [báo cáo Prompt 3](docs/day8-prompt3-review.md).

- Người dùng đã nghiệm thu thủ công Prompt 2.4, gồm khoảng 366 ngày, và Prompt 2.5 cho ADMIN và STAFF.
- `mvn -o clean compile` thành công. `mvn -o test` đạt 122 PASS, 82 SKIPPED. `mvn -o '-Dfoodmanagement.integrationTest=true' test` đạt 204 PASS, 0 FAIL, 0 ERROR, 0 SKIPPED.
- Bổ sung kiểm thử xuyên suốt POS, thanh toán, lịch sử, PDF, thống kê và Dashboard trên database kiểm thử. Smoke JavaFX đăng nhập và điều hướng cả hai vai trò trên database kiểm thử.
- Sửa việc truy vấn phân quyền hoàn tất sau khi đổi phiên có thể kết thúc nhầm phiên mới. Kiểm thử chuyển phiên đã bổ sung.
- Fingerprint cả 9 bảng của database chính và database kiểm thử trùng trước và sau. Baseline chính khi bắt đầu có 166 dòng, 36 hóa đơn, 36 PAID, 2 OPEN và doanh thu 2.391.000 VNĐ. Mốc này khác Prompt 2.5 từ trước kiểm thử, chưa xác định được tác nhân thay đổi.
- Còn cảnh báo JavaFX unnamed module, API deprecated và unchecked. Các mục DPI và thẩm mỹ tiếp tục theo backlog Ngày 10.
- Giữ nguyên REQUIREMENTS.md, schema và seed. Chưa commit, push hoặc bắt đầu Prompt 4. Sẵn sàng để người dùng review.

## Ngày 10 — Prompt 2.1 — Design System và khung giao diện

**Đang chờ nghiệm thu thủ công.** Giữ hướng Warm Bistro Desktop; áp dụng các nguyên tắc `$unslop` phù hợp với JavaFX 21.

- Chuẩn hóa looked-up colors cho sidebar, focus và hover destructive; tinh chỉnh sidebar thành 210–224px, nhóm điều hướng theo Vận hành/Quản lý/Quản trị và cho phép cuộn khi cửa sổ thấp.
- STAFF chỉ thấy nhóm Vận hành; ADMIN thấy đủ ba nhóm. Cơ chế ToggleGroup và kiểm tra quyền route hiện có được giữ nguyên.
- Header giữ bề mặt sáng, cao 60px; menu tài khoản có vùng focus nhẹ, avatar gọn và mục đăng xuất dùng destructive nhẹ.
- Cập nhật `docs/ui-guidelines.md`. Chưa thay đổi nội dung Dashboard/POS/CRUD/thống kê/chatbot, nghiệp vụ, database, dependency hoặc `REQUIREMENTS.md`.
- `mvn -o clean compile` thành công (153 source). `mvn -o test`: 297 run, 0 errors, 2 failures, 91 skipped. Full integration: 297 run, 0 errors, 2 failures, 0 skipped. Cả hai lần cùng timeout tại kiểm tra responsive 1000×600 của `DashboardUiTest.refreshEmptyFailureRecoveryAndSmallWindow` và `StatisticsUiTest.zeroRevenueWithPaidInvoiceAndResponsiveLayout`; chưa xác định nguyên nhân, không sửa ngoài phạm vi.
- Các integration test cơ sở dữ liệu và FXML smoke khác trong full suite đều chạy; guard dùng database kiểm thử. Cảnh báo JavaFX unnamed module vẫn xuất hiện.
- Nghiệm thu trực quan sidebar, focus bàn phím, menu tài khoản và DPI/cửa sổ thực chưa hoàn thành; cần review thủ công trước khi chuyển Prompt 2.2.

## Ngày 10 — Prompt 2.1.1 — Hồi quy responsive

- Sidebar trở về chiều rộng ưu tiên 232px, giới hạn 220–240px như baseline; giữ các nhóm, cuộn và kiểu mới. Với 218px, hai test resize 1000×600 không thấy lưới KPI chuyển hai cột; cả hai controller dùng ngưỡng 700px. Sau thay đổi chiều rộng, cả hai test riêng và các suite đầy đủ đều đạt. Chưa đo trực tiếp viewport hoặc kiểm tra cắt nội dung trực quan.
- DashboardUiTest và StatisticsUiTest: mỗi lớp 5/5. Nhóm FXML, Dashboard, Statistics và chuyển phiên: 18/18.
- Chạy tuần tự: `mvn -o clean compile` thành công; `mvn -o test` 297 run, 0 failure/error, 91 skipped; full integration 297 run, 0 failure/error/skip trên database test. Cảnh báo JavaFX unnamed module và compiler deprecated/unchecked còn tồn tại.
- Chưa nghiệm thu chuột, bàn phím, cuộn sidebar và DPI 125% trực quan. Không sửa test, nghiệp vụ, database, schema, seed hoặc REQUIREMENTS.md; chưa commit/push.

## Ngày 10 — Prompt 2.2.1 — Đăng nhập

- Thiết kế lại hai cột 42/58: nhận diện nâu than và typography bên trái; form trắng rộng tối đa 380px với input/nút 44px bên phải. Không có ảnh bistro phù hợp trong tài nguyên hiện tại; có thể bổ sung sau khi có ảnh local được cấp quyền.
- Sidebar ScrollPane dùng VBox grow và minHeight 0 để tận dụng chiều cao khả dụng. Giữ chiều rộng sidebar và logic đăng nhập/session.
- Test liên quan: 24 run, 0 failure/error/skip. `mvn -o clean compile` thành công; `mvn -o test` 297 run, 0 failure/error, 91 skipped; full integration 297 run, 0 failure/error/skip trên database test.
- Đã xem ảnh smoke ở kích thước mặc định; cần nghiệm thu thủ công ở 800×600, DPI 125%, các trạng thái lỗi, focus và cuộn sidebar. Cảnh báo JavaFX unnamed module và compiler deprecated/unchecked vẫn còn. Không sửa REQUIREMENTS.md, nghiệp vụ hoặc database chính; không commit/push.

## Ngày 10 — Prompt 2.2.2 — Dashboard ADMIN

- Tổ chức hai hàng nội dung thích ứng: biểu đồ/tình trạng phục vụ 67/33 và top món/hóa đơn 38/62; xếp dọc khi vùng nội dung dưới 920px. Giữ breakpoint KPI 700px, nhấn doanh thu tháng bằng nền nâu than; thanh trạng thái bàn và thanh top món dựa trên dữ liệu thực.
- Kiểm thử sau thay đổi cuối: DashboardUiTest 5/5, StatisticsUiTest 5/5, FXML và chuyển phiên 8/8; clean compile thành công; unit suite 297 run, 0 failure/error, 91 skipped; full integration 297 run, 0 failure/error/skip.
- Ảnh smoke overview chỉ chứa trạng thái lỗi vì fixture không cấp DashboardService, chưa có ảnh Dashboard ADMIN với dữ liệu. Cần nghiệm thu thủ công tại 1000×600, 1366×768, 1920×1080, DPI 125%, giá trị lớn, tên dài, focus và tỷ lệ các thanh. Cảnh báo JavaFX unnamed module còn tồn tại. Không sửa REQUIREMENTS.md, DAO, service hoặc database chính; chưa commit/push.

## Ngày 10 — Prompt 2.2.2.1 — Card tình trạng phục vụ

- Thay FlowPane ADMIN bằng danh sách dọc và thanh tỷ lệ phân đoạn, xử lý tổng bàn bằng 0; số đơn mở nằm dưới đường phân cách. STAFF giữ nhóm trạng thái dạng FlowPane. Biểu đồ doanh thu giảm chiều cao ưu tiên 260 xuống 220px; focus hàng hóa đơn Dashboard dùng viền mảnh hơn.
- Thêm một test JavaFX dùng DashboardFixture có dữ liệu, đo biên ngang nội dung card sau CSS/layout tại chiều rộng stage 1000, 1366, 1920 và kiểm tra trạng thái không có bàn. Không thay assertion cũ.
- DashboardUiTest 6/6, StatisticsUiTest 5/5, FXML/chuyển phiên 8/8; clean compile thành công; unit suite 298 run, 0 failure/error, 91 skipped; full integration 298 run, 0 failure/error/skip. Cảnh báo JavaFX unnamed module còn tồn tại.
- Chưa quan sát trực quan bố cục Dashboard có dữ liệu hay DPI 125%; cần người dùng nghiệm thu. Focus menu tài khoản ghi vào UI backlog. Không sửa REQUIREMENTS.md hay nghiệp vụ/database; không commit/push.

## Ngày 10 — Prompt 2.2.3 — Dashboard STAFF

- Áp dụng `$unslop` theo hướng Warm Bistro Desktop. STAFF giữ tiêu đề, lời chào, ngày và làm mới; không hiển thị doanh thu/thống kê ADMIN và không gọi StatisticsService.
- Ba thao tác STAFF là action tile gọn, có icon outline, mô tả trợ năng/tooltip và dùng đúng route/phân quyền hiện có. KPI giữ bốn chỉ số với breakpoint bốn/hai cột.
- Tình trạng phục vụ STAFF dùng thanh phân đoạn theo dữ liệu thực, danh sách dọc căn phải và xử lý tổng bàn bằng 0; hóa đơn gần nhất giữ bảng và nút Xem tất cả.
- File thay đổi: `DashboardController.java`, `app.css`. Không thay đổi FXML, nghiệp vụ, DAO/service, database, phân quyền hoặc REQUIREMENTS.md.
- DashboardUiTest 6/6, StatisticsUiTest 5/5. `mvn -o clean compile` thành công; `mvn -o test`: 298 run, 0 failure/error, 91 skipped; integration: 298 run, 0 failure/error/skip trên database kiểm thử.
- Chưa quan sát trực tiếp cửa sổ JavaFX/DPI 125%; cần người dùng nghiệm thu tại 1000×600, 1366×768, 1920×1080 với fixture có dữ liệu. Chưa commit/push và chưa bắt đầu màn hình chọn bàn/POS.

## Review Dashboard STAFF — tinh chỉnh bố cục

- Nguyên nhân thiếu Bàn phục vụ: `DashboardController` chỉ tạo action cho ADMIN và chặn route TABLES với STAFF, trong khi `MainController`/factory đã cho phép STAFF dùng màn hình bàn. Đã tạo action STAFF và bỏ chặn riêng route này, không mở rộng quyền.
- STAFF dùng action tile đồng nhất 176×64px; chỉ Bán hàng có nền nâu than. Tình trạng phục vụ và Hóa đơn gần nhất được đặt trong GridPane 33/67 khi vùng nội dung đạt 860px, tự xếp dọc khi hẹp.
- Cập nhật `DashboardController.java`, `app.css`, `DashboardUiTest.java`, `PROGRESS.md`, `docs/ui-guidelines.md`. Dashboard ADMIN giữ nguyên nhánh bố cục và hành vi.
- DashboardUiTest 6/6; FXML + Statistics 11 test, 0 failure/error (3 skipped do guard). `mvn -o clean compile` thành công; unit suite 298 run, 0 failure/error, 91 skipped; integration 298 run, 0 failure/error/skipped.
- Chưa quan sát trực tiếp cửa sổ JavaFX/DPI 125%; cần nghiệm thu thủ công ở 1000×600, 1366×768, 1920×1080 bằng fixture dữ liệu. Chưa commit/push, chưa bắt đầu Prompt 2.3.1.

## Ngày 10 — Prompt 2.3.1 — Chọn bàn và quản lý bàn

- Áp dụng `$unslop` theo hướng Warm Bistro Desktop: chrome trung tính, icon outline TABLES dùng chung, nhãn trạng thái luôn đi cùng chấm màu và không có hiệu ứng dịch chuyển layout.
- Màn hình chọn bàn bổ sung tổng quan động cho Còn trống/Đang phục vụ/Ngừng hoạt động từ `RestaurantTable` thực tế; giữ tìm kiếm, trạng thái rỗng/lỗi và các nút mở đơn hiện có.
- Card chọn bàn và quản lý bàn được đồng bộ mật độ, padding, chiều cao ưu tiên, icon bàn, tên nổi bật, sức chứa và trạng thái; card quản lý vẫn giữ menu CRUD chỉ cho ADMIN và các guard nghiệp vụ.
- File thay đổi: `sales.fxml`, `SalesController.java`, `RestaurantTablesController.java`, `app.css`, `PROGRESS.md`, `docs/ui-guidelines.md`. Không sửa DAO/service/database/schema/seed/REQUIREMENTS.md.
- SalesUiIntegrationTest 11/11 và FxmlSmokeIntegrationTest 6 chạy, 0 failure/error (14/3 skipped do guard). `mvn -o clean compile` thành công; unit suite 298 run, 0 failure/error, 91 skipped; full integration 298 run, 0 failure/error/skipped.
- Chưa quan sát trực tiếp cửa sổ JavaFX và DPI 125%; người dùng cần nghiệm thu tại 1000×600, 1366×768, 1920×1080 với tên/ghi chú dài, dữ liệu rỗng và cả ADMIN/STAFF. Chưa commit/push, chưa bắt đầu Prompt 2.3.2.

## Prompt 2.3.1 Fix — Dialog quản lý bàn

- Nguyên nhân: dialog dùng padding chung 20px và không có style riêng cho khoảng cách/nền/thông báo, khiến nội dung sát mép và vùng ghi chú–nút thiếu cân đối.
- Thêm style phạm vi `.restaurant-table-dialog`: padding 24px, nền surface sáng, spacing 12px, trường ghi chú cao ổn định, thông báo validation wrap/co giãn và cụm nút căn phải. Không đổi controller nghiệp vụ hoặc validation.
- File thay đổi: `src/main/resources/css/app.css`, `PROGRESS.md`, `docs/ui-guidelines.md`. Không sửa REQUIREMENTS.md, POS, DAO/service/database hoặc dependency.
- FxmlSmokeIntegrationTest: 6 chạy, 0 failure/error, 3 skipped. `mvn -o clean compile` thành công; `mvn -o test`: 298 run, 0 failure/error, 91 skipped; integration: 298 run, 0 failure/error/skipped.
- Chưa quan sát trực tiếp dialog ở 1000×600/DPI 125%; cần kiểm tra thêm create/edit, validation dài, Tab/Shift+Tab, Enter/Escape và trạng thái đang lưu. Chưa commit/push, chưa bắt đầu Prompt 2.3.2.

## Ngày 10 — Prompt 2.3.2 — Hoàn thiện POS

- Áp dụng `$unslop` theo hướng Warm Bistro Desktop: header đơn gọn, icon outline, hai vùng thực đơn/đơn hàng rõ ràng, typography và trạng thái tập trung vào thao tác gọi món.
- Giữ nguyên cơ chế chọn bàn, tìm kiếm/lọc món, thêm/sửa/xóa/gộp dòng, khuyến mại, tính tiền và điều kiện thanh toán; không sửa dialog thanh toán.
- Bổ sung/tinh chỉnh presentation POS trong `sales.fxml`, `SalesController.java`, `IconFactory.java` và `app.css`: icon quay lại/làm mới/thêm, workspace động khoảng 60/40 khi đủ rộng và co hẹp an toàn. Các thay đổi trước đó của chọn bàn/quản lý bàn vẫn được bảo toàn. Không sửa REQUIREMENTS.md, DAO/service/database/schema/seed.
- `SalesUiIntegrationTest`: 11 chạy, 0 failure/error (11 skipped do guard); `FxmlSmokeIntegrationTest`: 6 chạy, 0 failure/error, 3 skipped. `mvn -o clean compile` thành công; `mvn -o test`: 298 run, 0 failure/error, 91 skipped; integration: 298 run, 0 failure/error/skipped.
- Một lần `mvn -o test` trong full suite gặp NPE không ổn định tại DashboardUiTest; chạy lại riêng 6/6 pass và full integration sau đó đạt 298/298. Chưa quan sát trực tiếp POS ở 1000×600, 1366×768, 1920×1080 hoặc DPI 125%; cần kiểm tra đơn rỗng/nhiều món, tên dài, khuyến mại, số tiền lớn, focus bàn phím và nút Thanh toán. Chưa commit/push, chưa bắt đầu dialog thanh toán.

## Ngày 10 — Prompt 2.3.3 — Hoàn thiện UI/UX thanh toán

- Áp dụng `$unslop` theo Warm Bistro Desktop với CSS phạm vi `.payment-dialog`: vùng tổng tiền nền nâu than, typography phân cấp, nhãn tạm tính/khuyến mại/tổng căn phải và tổng tiền nổi bật.
- Hai phương thức thanh toán được trình bày như selection tile có border/selected state rõ, giữ RadioButton và ToggleGroup để bảo toàn bàn phím/logic. Footer tăng padding, nút xác nhận primary có chiều rộng ổn định; trạng thái thành công/lỗi hiện có giữ nguyên nội dung và hành vi.
- File thay đổi: `src/main/resources/css/app.css`, `PROGRESS.md`, `docs/ui-guidelines.md`. Không sửa PaymentService, DAO, transaction, PDF, database, REQUIREMENTS.md hoặc dependency.
- PaymentDialogControllerTest 4/4; FXML + InvoiceHistory 12 chạy, 0 failure/error, 3 skipped. `mvn -o clean compile` thành công; `mvn -o test`: 298 run, 0 failure/error, 91 skipped; integration: 298 run, 0 failure/error/skipped.
- Chưa quan sát trực tiếp dialog tại 1000×600, 1366×768, 1920×1080 hoặc DPI 125%; cần nghiệm thu tiền mặt đủ/thừa/thiếu, dữ liệu không hợp lệ, chuyển khoản mô phỏng, hủy, chống xác nhận lặp, thành công/PDF và focus bàn phím. Chưa commit/push, chưa bắt đầu Prompt 2.4.

## Ngày 10 — Prompt 2.4.1 — Quản lý danh mục và món ăn

- Áp dụng `$unslop` và rà soát hai màn hình CRUD. Các màn hình đã có toolbar/icon/bảng/trạng thái phù hợp; bổ sung chuẩn dialog riêng cho `.category-dialog` và `.food-dialog`: padding 24px, surface sáng, khoảng cách 12px, TextArea 84px, ComboBox 38px, validation wrap và footer căn phải.
- Giữ nguyên TableView, tìm kiếm/lọc, căn phải giá VNĐ, trạng thái có chấm + chữ, menu sửa/kích hoạt/ngừng hoạt động/xóa, xác nhận nguy hiểm và phân quyền. Không chỉnh sửa controller nghiệp vụ, DAO/service/database hoặc REQUIREMENTS.md.
- File thay đổi: `src/main/resources/css/app.css`, `PROGRESS.md`, `docs/ui-guidelines.md`.
- FxmlSmokeIntegrationTest: 6 chạy, 0 failure/error, 3 skipped. `mvn -o clean compile` thành công; `mvn -o test`: 298 run, 0 failure/error, 91 skipped. Lần integration đầu fork Surefire crash sau 297 test; chạy lại hoàn tất 298/298, 0 failure/error/skipped.
- Chưa quan sát trực tiếp tại 1000×600, 1366×768, 1920×1080/DPI 125%; cần nghiệm thu bảng, dialog create/edit, validation dài, giá lớn, tooltip, focus bàn phím và STAFF bị chặn route quản trị. Chưa commit/push, chưa bắt đầu Prompt 2.4.2.

## Ngày 10 — Prompt 2.4.2 — Quản lý khuyến mại

- Rà soát màn hình khuyến mại theo quy chuẩn CRUD đã thống nhất: toolbar, bảng, trạng thái kích hoạt và hiệu lực thực tế đã có phân cấp phù hợp; bổ sung CSS dialog phạm vi `.promotion-dialog` với padding 24px, surface sáng, spacing 12px, input/DatePicker/ComboBox cao 38px, validation wrap và footer căn phải.
- Không thay đổi logic xác định trạng thái, thời gian hiệu lực, liên kết món ăn, xác nhận nguy hiểm, phân quyền hoặc service/DAO/database.
- File thay đổi: `src/main/resources/css/app.css`, `PROGRESS.md`, `docs/ui-guidelines.md`.
- PromotionUiIntegrationTest 2/2 (khi chạy integration), FxmlSmokeIntegrationTest 6 chạy, 0 failure/error, 3 skipped. `mvn -o clean compile` thành công; `mvn -o test`: 298 run, 0 failure/error, 91 skipped; integration chạy lại: 298 run, 0 failure/error/skipped. Một lần integration trước đó crash fork Surefire sau 297 test và đã ghi nhận vào backlog.
- Chưa quan sát trực tiếp tại 1000×600, 1366×768, 1920×1080/DPI 125%; cần nghiệm thu bảng, dialog create/edit, trạng thái chưa bắt đầu/đang hiệu lực/hết hạn/vô hiệu hóa, validation dài, tooltip và focus bàn phím. Chưa commit/push, chưa bắt đầu Prompt 2.4.3.

## Ngày 10 — Prompt 2.4.3 — Quản lý tài khoản và đổi mật khẩu

- Áp dụng `$unslop` theo Warm Bistro Desktop; rà soát bảng tài khoản, toolbar, trạng thái vai trò/kích hoạt và thao tác hiện có. Bổ sung style scope `.account-dialog` và `.password-dialog`: padding 24px, spacing 12px, surface sáng, controls 38px, validation wrap và footer căn phải.
- Giữ nguyên PasswordInput che/hiện mật khẩu, validation, loading/disabled state, session, phân quyền ADMIN/STAFF, guard ADMIN cuối cùng và ngăn tự khóa/tự đổi quyền. Không sửa service/DAO/database hoặc REQUIREMENTS.md.
- File thay đổi: `src/main/resources/fxml/account-form.fxml`, `src/main/resources/fxml/password-dialog.fxml`, `src/main/resources/css/app.css`, `PROGRESS.md`, `docs/ui-guidelines.md`.
- Test mục tiêu: 24 chạy, 0 failure/error, 6 skipped; `mvn -o clean compile` thành công; `mvn -o test`: 298 run, 0 failure/error, 91 skipped; integration: 298/298, 0 failure/error/skipped.
- Chưa quan sát trực tiếp tại 1000×600, 1366×768, 1920×1080/DPI 125%; cần nghiệm thu thêm dialog thêm/sửa/reset, đổi mật khẩu ADMIN/STAFF, validation dài, focus bàn phím và STAFF bị chặn route. Crash fork Surefire/NPE Dashboard vẫn ở backlog, không xử lý trong prompt này. Chưa commit/push, chưa bắt đầu Prompt 2.5.

## Ngày 10 — Prompt 2.5 — Lịch sử hóa đơn và thống kê

- Áp dụng `$unslop` theo Warm Bistro Desktop; chuẩn hóa control toolbar lịch sử hóa đơn và bộ lọc thống kê về chiều cao 38px, giữ bảng, phân trang, empty state, tooltip và focus hiện có.
- Dialog chi tiết hóa đơn dùng style riêng `.history-detail-dialog`: padding 24px, spacing 12px, surface sáng; giữ nguyên snapshot hóa đơn, dữ liệu dòng món và xuất PDF.
- KPI doanh thu thống kê được nhấn bằng nền nâu than và chữ sáng như Dashboard; các KPI khác, biểu đồ, chú giải, nhóm món và bộ lọc giữ nguyên logic/số liệu.
- File thay đổi: `src/main/resources/fxml/invoice-history.fxml`, `src/main/resources/fxml/invoice-history-detail.fxml`, `src/main/resources/fxml/statistics.fxml`, `src/main/resources/css/app.css`, `PROGRESS.md`, `docs/ui-guidelines.md`.
- Test mục tiêu: 34 chạy, 0 failure/error, 3 skipped. `mvn -o clean compile` thành công; `mvn -o test`: 298 run, 0 failure/error, 91 skipped; integration: 298/298, 0 failure/error/skipped.
- Chưa quan sát trực tiếp tại 1000×600, 1366×768, 1920×1080/DPI 125%; cần nghiệm thu lọc/phân trang, chi tiết/PDF, dữ liệu rỗng, số tiền lớn, tên món dài và keyboard focus. Crash fork Surefire/NPE Dashboard vẫn ở backlog, không xử lý trong prompt này. Chưa commit/push, chưa bắt đầu Prompt 2.6.

## Ngày 10 — Prompt 2.6 — Trợ lý AI

- Áp dụng `$unslop` theo Warm Bistro Desktop: giữ chrome yên, hội thoại phân biệt bằng bố cục và kem ấm, không thêm avatar/ảnh trang trí. Bổ sung icon outline cho nút Gửi và giữ icon tạo hội thoại mới.
- Tinh chỉnh màu bubble người dùng, vùng nhập và trạng thái; giữ wrap, cuộn độc lập, empty state, câu hỏi gợi ý, loading/error, giới hạn 500 ký tự và hành vi Enter/Shift+Enter.
- Không thay đổi Gemini/API, system prompt, fallback, dữ liệu thực đơn, session, phân quyền hoặc logic thêm món vào đơn.
- File thay đổi: `src/main/java/com/foodmanagement/ui/controller/AIChatController.java`, `src/main/resources/css/app.css`, `PROGRESS.md`, `docs/ui-guidelines.md`.
- Test AI/chatbot/FXML: 84 chạy, 0 failure/error, 4 skipped; `mvn -o clean compile` thành công; `mvn -o test`: 298 run, 0 failure/error, 91 skipped; integration: 298/298, 0 failure/error/skipped.
- Chưa quan sát trực tiếp tại 1000×600, 1366×768, 1920×1080/DPI 125%; cần nghiệm thu hội thoại rỗng/dài, loading/error, tạo hội thoại mới, chuyển phiên và keyboard focus. Crash fork Surefire/NPE Dashboard vẫn ở backlog, không xử lý trong prompt này. Chưa commit/push, chưa bắt đầu Prompt 2.7.

## Ngày 10 — Prompt 2.7 — Rà soát UX toàn ứng dụng

- Rà soát các style scope Ngày 10, typography, màu Warm Bistro, toolbar/bảng/dialog, focus, loading/empty/error state và selector responsive. Không phát hiện lỗi nhất quán đáng kể cần thay đổi mã nguồn; không thực hiện redesign hoặc refactor CSS rộng.
- Phát hiện hai selector `.context-menu` trùng lặp trong `app.css` từ các thay đổi trước; xác nhận không gây xung đột hành vi và giữ nguyên để tránh thay đổi ngoài phạm vi.
- File cập nhật: `PROGRESS.md`, `docs/ui-guidelines.md`. Không sửa mã nguồn chức năng, nghiệp vụ, database, API hoặc test.
- FxmlSmokeIntegrationTest: 6 chạy, 0 failure/error, 3 skipped. `mvn -o clean compile` thành công; `mvn -o test`: 298 run, 0 failure/error, 91 skipped; integration: 298/298, 0 failure/error/skipped.
- Chưa quan sát trực tiếp cửa sổ JavaFX tại 1000×600, 1366×768, 1920×1080/DPI 125%; chỉ xác nhận qua FXML/UI smoke và regression. Backlog mức cao: crash fork Surefire/NPE Dashboard (Prompt 3). Mức trung bình: nghiệm thu trực quan responsive/focus toàn ứng dụng. Chưa commit/push, chưa bắt đầu Prompt 3.

## Ngày 10 — Prompt 3 — Tổng kiểm thử và nghiệm thu toàn ứng dụng

- Bảo toàn toàn bộ thay đổi chưa commit, đặc biệt `REQUIREMENTS.md` (không chỉnh sửa/stage/commit). Không có sửa mã nguồn trong Prompt 3.
- Điều tra NPE `DashboardUiTest`: report hiện tại 6/6 pass; chạy độc lập 5 lần liên tiếp, cả 5 lần đều 6/6 pass. Không còn tái hiện, kết luận **NOT REPRODUCED**; không sửa test/controller.
- Điều tra crash fork Surefire: dumpstream còn lại chỉ ghi cảnh báo Boot Manifest-JAR/classpath (`'other' has different root`), không có hs_err/JVM crash stack trace. Hai full integration độc lập sau đó đều hoàn tất 298/298, 0 failure/error/skipped; chưa có căn cứ thay đổi Surefire/JVM.
- FxmlSmokeIntegrationTest: 6 chạy, 0 failure/error, 3 skipped. `mvn -o clean compile`: thành công. `mvn -o test`: 298 run, 0 failure/error, 91 skipped. Full integration lần 1: 298/298, 0/0/0. Full integration lần 2 độc lập: 298/298, 0/0/0. Không gọi Gemini thật.
- Guard database xác nhận qua test và integration dùng `food_management_test`; không dùng root, không chạy schema/seed. Các fingerprint nội bộ của integration giữ nguyên theo assertion chín bảng. Không có credential read-only của database chính trong workspace để chụp lại fingerprint main trong lượt này; vì vậy không tuyên bố đã đo mới main trước/sau. Snapshot main gần nhất trong Prompt 3.3 vẫn là bằng chứng tham chiếu và không có test nào được phép kết nối main.
- Kiểm tra process sau suite không còn tiến trình `java`, `javaw` hoặc `mvn` liên quan. Chưa quan sát trực quan JavaFX/DPI; bounds thực tế chưa được đo ngoài smoke test. Backlog cao: điều tra sâu Surefire/JVM nếu tái diễn; trung bình: nghiệm thu thủ công responsive/focus tại 1000×600, 1366×768, 1920×1080 và DPI 125%. Chưa commit/push, chưa bắt đầu Prompt 4.

## Ngày 11 — Prompt 2.1 — Nền tảng quản lý hình ảnh

- Bổ sung `Category.imagePath`, cột `categories.image_path VARCHAR(500)` trong `database/schema.sql` và migration additive `database/migrations/V1__add_category_image_path.sql`. Migration chỉ thêm cột nếu thiếu, không xóa hoặc ghi đè dữ liệu ảnh hiện có; chưa chạy trên database chính.
- Thêm `ImageStorageService`, `ImageLoader` và `ImageCache`: thư mục mặc định nằm ngoài working directory tại `%USERPROFILE%/.foodmanagement/images`, có thể cấu hình bằng `-Dfoodmanagement.imageRoot`; database chỉ nhận đường dẫn tương đối theo nhóm `foods`/`categories`; tên file dùng UUID; giới hạn 10 MB; chặn đường dẫn thoát root; hỗ trợ PNG/JPG/JPEG/WEBP khi JavaFX đọc được; fallback resource và fallback ảnh trống an toàn.
- Cập nhật Category DAO/repository/service với overload tương thích, giữ nguyên các API cũ của test/mocks và quy tắc phân quyền hiện có. Chưa thêm FileChooser, chưa sửa form/POS, chưa thêm bộ ảnh thực tế.
- Thêm `ImageStorageServiceTest` với 4 test method cho ảnh hợp lệ/không hợp lệ, đường dẫn tương đối, tên file trùng, fallback và cache giới hạn.
- `mvn -o clean test`: 301 test chạy, 0 failure/error, 91 skipped; build thành công. Integration test chưa chạy được vì MySQL local timeout khi kết nối `food_management_test`; không giả lập kết quả PASS và không chạy schema/seed trên database chính. Cảnh báo JavaFX unnamed module và deprecated/unchecked vẫn còn.
- Chưa commit/push; `REQUIREMENTS.md` được bảo toàn nguyên trạng. Prompt 2.2 còn cần tích hợp FileChooser, preview và hiển thị ảnh vào UI.

## Ngày 11 — Prompt 2.2 — Giao diện ảnh món ăn và danh mục

- Form món ăn và danh mục thay trường nhập đường dẫn thủ công bằng FileChooser, preview preserve-ratio, tên file, nút chọn/xóa ảnh và ảnh mặc định. Ảnh mới chỉ được sao chép vào `ImageStorageService` trong thao tác Save; hủy form không tạo file mới. Cập nhật thất bại không xóa đường dẫn ảnh cũ.
- Danh sách quản lý món ăn và danh mục có thumbnail 48×40 đồng nhất, không làm thay đổi tìm kiếm, lọc, CRUD hoặc phân quyền. Ảnh lỗi/thiếu dùng fallback qua `ImageLoader`. Không sửa POS, thanh toán hoặc flow đặt hàng.
- File cập nhật gồm `food-form.fxml`, `category-form.fxml`, `foods.fxml`, `categories.fxml`, `FoodFormController`, `CategoryFormController`, `FoodsController`, `CategoriesController` và CSS ảnh; giữ Warm Bistro Desktop, Segoe UI, palette và sidebar/header hiện có. Áp dụng unslop ở chế độ polish, không redesign.
- `mvn -o clean test`: 302 test chạy, 0 failure/error, 91 skipped; build thành công. `ImageStorageServiceTest` đạt 4/4. Integration test vẫn chưa khả dụng do MySQL `food_management_test` không kết nối được; không giả lập PASS, không chạy schema/seed trên database chính. Cảnh báo JavaFX unnamed module và deprecated/unchecked vẫn còn.
- Chưa có screenshot nghiệm thu trực quan trong lượt này; chưa commit/push. Prompt 2.3 chưa bắt đầu.

## Thử nghiệm tích hợp ảnh Category ID 2 — Món ăn nhẹ

- Tải ảnh người dùng cung cấp vào `src/main/resources/images/categories/category-2-mon-an-nhe.jpg`; kiểm tra thành công: JPEG, 600×905, 135,948 bytes. Ảnh không được hotlink khi chạy ứng dụng.
- Thêm mapping fallback riêng trong `ImageLoader` cho Category ID `2`; `CategoriesController` và `CategoryFormController` sử dụng mapping này khi `image_path` null. Bốn danh mục còn lại giữ fallback hiện tại, không dùng ảnh mới.
- Ghi nguồn và trạng thái giấy phép **chưa xác minh** trong `docs/image-sources.md`; không tuyên bố ảnh tự do sử dụng.
- Không sửa schema, seed, dữ liệu món ăn và không chạy migration. Database hiện tại chưa được cập nhật vì MySQL không khả dụng; cần kiểm tra `categories.image_path` có null hoặc là ảnh người dùng trước khi cập nhật có điều kiện.
- `mvn -o clean test`: 302 test, 0 failure/error, 91 skipped, BUILD SUCCESS. Resource được Maven copy cùng ứng dụng. Chưa chụp screenshot ứng dụng trong lượt này; chưa commit/push.

## Ngày 11 — Prompt 2.3 — Ảnh món ăn trong POS

- Thêm thumbnail 68×68 preserve-ratio vào `SalesController.FoodCell`; thẻ món giữ tên, mô tả, giá, khuyến mại và nút Thêm. Chiều cao cell cố định tăng từ 74 lên 96 để ảnh không che nội dung; tìm kiếm, lọc danh mục, thêm món và các thao tác đơn hàng dùng nguyên flow cũ.
- POS dùng `ImageLoader`/`ImageCache`, fallback khi `image_path` null hoặc file lỗi, và gọi `imageLoader.clear()` khi controller dispose. Không thay đổi database, thanh toán, khuyến mại hoặc phân quyền.
- `mvn -o clean compile`: thành công. Một lần full suite có NPE không ổn định tại `DashboardUiTest` (quick route, ngoài phạm vi POS); chạy riêng lại đạt 6/6 và full suite chạy lại đạt 302 test, 0 failure/error, 91 skipped. Cảnh báo JavaFX unnamed module và deprecated/unchecked còn tồn tại.
- Integration `SalesUiIntegrationTest` và các integration khác vẫn chưa xác nhận vì MySQL test không khả dụng. Chưa chụp screenshot trong lượt này; chưa commit/push. Prompt 2.4 chưa bắt đầu.

## Ngày 11 — Prompt 2.4 — Nghiệm thu tổng thể chức năng hình ảnh

- Kiểm tra tĩnh xác nhận `categories.image_path VARCHAR(500)` có trong `database/schema.sql`; `foods.image_path VARCHAR(500)` giữ nguyên. Migration V1 chỉ thêm cột khi thiếu, không xóa/ghi đè dữ liệu; chưa chạy migration trên database chính hoặc database test.
- Mapping `Category.imagePath` đi qua DAO/repository/service và mapping Food hiện tại vẫn đọc/ghi `foods.image_path`. Không có thay đổi seed hoặc logic nghiệp vụ.
- ImageStorage/ImageLoader/ImageCache đã được rà theo các trường hợp: đường dẫn tương đối, UUID, trùng tên, giới hạn 10 MB, file giả ảnh, file hỏng, file bị xóa, path traversal, root cấu hình và fallback. Không có cơ chế tự động xóa ảnh cũ; ảnh không còn tham chiếu cần dọn thủ công sau khi xác minh database và backup.
- Test mục tiêu Food/Category/Image đạt `13/13 PASS`. `DashboardUiTest` riêng đạt `6/6 PASS`. `SalesUiIntegrationTest` phát hiện 11 test nhưng skip toàn bộ vì integration chưa bật.
- Chạy `mvn -o clean test` hai lần liên tiếp: mỗi lần `302` test, `0` failure/error, `91` skipped, BUILD SUCCESS. NPE DashboardUiTest không tái hiện trong hai full suite; JavaFX unnamed module và deprecated/unchecked vẫn là cảnh báo.
- MySQL local không khả dụng tại cổng 3306; integration, migration test thực tế, fingerprint database và nghiệm thu dữ liệu trước/sau chưa thể xác nhận. Không giả lập PASS, không dùng database chính.
- Chưa chạy ứng dụng trực quan hoặc chụp screenshot trong lượt này. Người dùng cần nghiệm thu thủ công các màn hình quản lý món, danh mục và POS với ảnh thật, ảnh thiếu/hỏng, hủy form và cập nhật thất bại. Chưa commit/push; Prompt 2.5 chưa bắt đầu.

## Ngày 11 — Tích hợp ảnh Category ID 3–5

- Đã tải local ba ảnh danh mục được người dùng duyệt: `category-3-do-uong.jpg` (JPEG, 888×592, 102,243 bytes), `category-4-trang-mieng.jpg` (JPEG, 900×700, 59,283 bytes) và `category-5-mon-chay.jpg` (JPEG, 1200×676, 163,978 bytes).
- `ImageLoader` có fallback riêng cho Category ID 2–5 khi `image_path` chưa có; ID 2 được giữ nguyên, ID 1 không được tích hợp theo phạm vi yêu cầu. Đường dẫn người dùng đã chọn vẫn được ưu tiên trước fallback.
- Ghi URL ảnh, trang nguồn và trạng thái giấy phép **UNVERIFIED** vào `docs/image-sources.md`. Không hotlink trong ứng dụng và chưa coi các ảnh này là tài nguyên được phép phát hành công khai.
- Không thay đổi schema, seed, migration hoặc database; không chạy migration và không cập nhật dữ liệu chính.
- `mvn -o clean test`: 302 test, 0 failure/error, 91 skipped, BUILD SUCCESS. Maven đã copy đủ bốn resource category hiện có (ID 2–5) vào `target/classes/images/categories`.
- Chưa commit/push; chờ người dùng nghiệm thu trực quan.

## Ngày 11 — Tích hợp ảnh Food ID 1–8

- Đã tải và kiểm tra đọc được 7/8 ảnh đã duyệt: Food ID 1–6 và 8. Tất cả là JPEG; ảnh Phở bò và Bún bò Huế đã được thu nhỏ còn tối đa 1,200 px cạnh dài để phù hợp POS.
- Food ID 7 chưa tích hợp vì URL ảnh được duyệt trả HTTP 522; không tự thay ảnh khác. Chi tiết được ghi trong `docs/image-sources.md`.
- `ImageLoader` bổ sung fallback riêng cho Food ID 1–8; FoodsController, SalesController và form món ăn dùng mapping theo ID khi `image_path` chưa có. Đường dẫn ảnh người dùng chọn vẫn được ưu tiên.
- Ghi nguồn, tác giả, license và trạng thái `VERIFIED`/`UNVERIFIED` trong `docs/image-sources.md`. Ảnh ID 2, 3 và 8 ghi attribution/license tương ứng; 5 ảnh chưa xác minh chỉ phù hợp demo cá nhân.
- Không thay đổi database, schema, seed hoặc dữ liệu món; không chạy seed/reset/migration.
- `mvn -o clean test`: 302 test, 0 failure/error, 91 skipped, BUILD SUCCESS. Maven copy đủ 7 resource ảnh món đã tích hợp.
- Chưa commit/push; chờ xử lý riêng Food ID 7 và nghiệm thu trực quan.

## Ngày 11 — Tích hợp ảnh Food ID 7, 9 và 11

- Đã tải đúng file Wikimedia Commons đã duyệt cho ID 7 (`Bo Luc Lac- the shaking beef.jpg`), ID 9 (`Goi cuon Phuongnhu.JPG`) và ID 11 (`Cha gio.jpg`); cả ba đọc được dưới dạng JPEG, không watermark theo kiểm tra nguồn/file.
- Đã lưu local lần lượt tại `food-7-bo-luc-lac.jpg`, `food-9-goi-cuon-tom-thit.jpg` và `food-11-cha-gio.jpg`. ID 7 và 9 chỉ resize theo cạnh dài tối đa 1,200 px; không chỉnh sửa nội dung.
- `ImageLoader` bổ sung fallback cho ID 9 và 11; ID 7 dùng mapping đã có. FoodsController, POS và FoodFormController tiếp tục ưu tiên `image_path` người dùng chọn.
- Ghi attribution và link license: ID 7 CC BY-SA 2.0, ID 9 CC BY-SA 3.0, ID 11 CC BY 2.0 trong `docs/image-sources.md`.
- Food ID 10 chưa xử lý vì không xác định chắc chắn đúng file “French fried potatoes — S.M. Samee”; không tải hoặc thay bằng ảnh khác. Food ID 12 không bị xử lý.
- `mvn -o clean test`: 302 test, 0 failure/error, 91 skipped, BUILD SUCCESS. Không thay database/schema/seed; chưa commit/push.

## Prompt 3.1 — Hoàn thiện tài liệu

- Cập nhật `README.md` với trạng thái hiện tại, liên kết tài liệu thao tác/cài đặt/demo, giới hạn ảnh và ranh giới ứng dụng desktop trình diễn.
- Tạo `docs/user-guide.md` cho ADMIN/STAFF, phân quyền, POS, thanh toán, PDF, AI và hình ảnh.
- Tạo `docs/installation.md` cho JDK 21, Maven, MySQL, database mới/database hiện tại, cấu hình properties, Gemini, thư mục ảnh, test và backup/restore.
- Tạo `docs/demo-script.md` với kịch bản trình bày 10–15 phút.
- Không thay đổi mã nguồn, schema, seed, database hoặc `REQUIREMENTS.md` trong prompt tài liệu này. Không commit/push.
- Kiểm tra tĩnh các đường dẫn tài liệu và file cấu hình mẫu đều tồn tại. `mvn -o clean test`: 302 test, 0 failure/error, 91 skipped, BUILD SUCCESS. Integration test chỉ được coi là chạy khi có database test riêng và cờ tích hợp.

## Prompt 3.2 — Rà soát database bàn giao

- Rà soát tĩnh `schema.sql`: 9 bảng InnoDB, UTF-8 `utf8mb4_0900_ai_ci`, primary key đầy đủ, foreign key có RESTRICT, unique/check/index và ràng buộc một đơn OPEN mỗi bàn bằng generated column + unique index. `categories.image_path` và `foods.image_path` đều là `VARCHAR(500) NULL`.
- Seed chứa đúng 1 ADMIN, 3 STAFF, 12 bàn, 5 danh mục, 2 khuyến mại, 24 món, 31 đơn (30 PAID + 1 OPEN), 31 chi tiết và 30 hóa đơn. ID/foreign key, giá, trạng thái, thời gian khuyến mại và dữ liệu dashboard/invoice phù hợp theo kiểm tra tĩnh.
- Mật khẩu seed khớp tài liệu demo `Demo@123` ở dạng BCrypt; không có API key hoặc mật khẩu plaintext thật. Các file `database.properties`/`database-test.properties` local đang bị `.gitignore` loại khỏi Git.
- Schema mới đã có `categories.image_path`; V1 là migration additive cho database cũ và không ghi đè giá trị ảnh. Không chạy migration, schema, seed, backup/restore hoặc thao tác nào trên database chính.
- Guard Java yêu cầu integration test dùng đúng `food_management_test`, kiểm tra `SELECT DATABASE()` và từ chối tài khoản `root`. MySQL test chưa được xác minh trong lượt này nếu service/cấu hình không khả dụng; không giả lập PASS.
- Hướng dẫn installation đã bổ sung thứ tự database mới, điều kiện chạy V1 cho database cũ, cảnh báo không chạy seed trên dữ liệu hiện tại, kiểm tra file backup và phục hồi thư mục ảnh local. `mvn -o clean test`: 302 test, 0 failure/error, 91 skipped, BUILD SUCCESS.

## Prompt 3.3 — Khảo sát đóng gói Windows

- JDK 21.0.9, `jpackage` 21.0.9, Maven 3.9.12 và Windows 11 amd64 khả dụng. `pom.xml` dùng JavaFX 21.0.6, PDFBox 3.0.8, MySQL Connector/J 9.1.0, Gson và BCrypt; Main class là `com.foodmanagement.Main`.
- `mvn -o clean package -DskipTests` BUILD SUCCESS. Đã chuẩn bị JAR ứng dụng và runtime dependency input không chứa secrets; không sửa `pom.xml` hoặc kiến trúc.
- `jpackage --type app-image` tạo được image trong thư mục tạm và bao gồm bundled runtime. Khi cố lưu/copy vào workspace, Windows trả lỗi “The specified file could not be encrypted”; cảnh báo ResourceEditor `EndUpdateResource` cũng xuất hiện. Output lỗi đã được dọn, không để lại bản cài giả.
- Launcher tồn tại trong image tạm nhưng không duy trì được process sau 5 giây; do MySQL local không khả dụng nên chưa nghiệm thu đăng nhập, POS, PDF, ảnh người dùng hoặc Gemini từ bản đóng gói. Không báo PASS cho đóng gói.
- Chưa tạo EXE installer bền vững; cần chạy lại jpackage trên thư mục Windows không bị chính sách mã hóa workspace chặn. `mvn -o clean test` gần nhất: 302 test, 0 failure/error, 91 skipped; integration nghiệp vụ vẫn phụ thuộc MySQL test.

## Prompt 3.3.1 — Application image tại AppData

- `cipher /c C:\Users\vuman\AppData\Local\FoodManagementBuild` xác nhận thư mục Local không mã hóa file mới; quyền ghi và dung lượng ổ C đã kiểm tra, còn khoảng 42 GB.
- Tạo thành công application image trực tiếp tại `C:\Users\vuman\AppData\Local\FoodManagementBuild\FoodManagement` bằng JDK 21 `jpackage`; launcher `FoodManagement.exe` tồn tại, 479,232 bytes. Image gồm 298 file, khoảng 167.33 MB, bundled runtime, JAR ứng dụng, JavaFX runtime, FXML/CSS/fonts/images và dependency runtime.
- Không có `database.properties`, `database-test.properties`, `.env` hoặc secret trong image. Ảnh người dùng tiếp tục nằm ngoài thư mục cài đặt theo `%USERPROFILE%\.foodmanagement\images`.
- Đã gọi launcher thực tế; process thoát mã 1 vì máy chưa có cấu hình database hợp lệ/MySQL khả dụng. Do đó chưa xác nhận đăng nhập, POS, PDF, ảnh người dùng hoặc Gemini từ image; không báo PASS nghiệp vụ.
- Không tìm thấy WiX (`wix`, `candle`, `light`), nên chưa tạo installer EXE. Không tự cài công cụ.
- Không thay đổi schema, seed, database hoặc `REQUIREMENTS.md`; không commit/push.

## Prompt 3.3.2 — Cấu hình database ngoài application image

- `DatabaseConfig.loadDefault()` đọc `System.getProperty("foodmanagement.config", "database.properties")`; jpackage không tự đặt working directory về thư mục `app`, nên cấu hình tương đối không đáng tin cậy.
- Đã sao chép cấu hình local hiện có (không hiển thị mật khẩu) sang `%USERPROFILE%\.foodmanagement\database.properties`; URL là `food_management`, user local là `food_app`. Không đưa file này vào package và không thay đổi database.
- Đã thêm `-Dfoodmanagement.config=C:\Users\vuman\.foodmanagement\database.properties` vào `FoodManagement.cfg`. Đồng thời bổ sung `--module-path=$APPDIR\lib` và `--add-modules=javafx.controls,javafx.fxml`; nếu thiếu hai option này launcher báo `JavaFX runtime components are missing`.
- `FoodManagement.exe` sau cấu hình đã chạy và giữ process sống sau 10 giây. Cổng MySQL 3306 mở; chưa thực hiện checklist UI nghiệp vụ bằng thao tác thủ công trong lượt này, nên không tuyên bố các màn hình/PDF/AI đã PASS.
- `mvn -o clean test` lần chạy full gần nhất có một lỗi không ổn định tại `DashboardUiTest` (6 test, 1 error); chạy riêng lại đạt `6/6 PASS`. Đây là cảnh báo regression cần tiếp tục theo dõi.

## Prompt 3.4 — Tổng nghiệm thu và bàn giao

- Full suite cuối: `mvn -o clean test` đạt `302` test, `0` failure/error, `91` skipped, BUILD SUCCESS. JavaFX smoke/UI tests chạy; `DashboardUiTest` lượt cuối đạt 6/6. Lịch sử có một lần lỗi không ổn định của DashboardUiTest, đã chạy riêng và full suite lại thành công.
- Application image tại `C:\Users\vuman\AppData\Local\FoodManagementBuild\FoodManagement` có launcher, bundled runtime, 298 file, khoảng 167.33 MB và 0 file secret. Config database nằm ngoài package tại `%USERPROFILE%\\.foodmanagement\\database.properties`.
- Git có thay đổi chưa commit/stage từ các prompt trước; `git diff --cached` rỗng. `REQUIREMENTS.md` là thay đổi có sẵn của người dùng và không bị chỉnh sửa trong prompt này. Không commit/push.
- Tạo `docs/final-acceptance-report.md` và `docs/presentation-guide.md`. Kết luận trung thực: PASS WITH WARNINGS; integration MySQL, checklist UI thủ công từ EXE và installer WiX chưa hoàn tất nghiệm thu.

## Tích hợp 15 ảnh theo URL người dùng cung cấp — 2026-12-18

- Đã tải và kiểm tra 15 file local; tất cả file tải được và đọc được bằng bộ đọc ảnh của Windows/System.Drawing.
- Đã mapping Category 1 và 12 Food: 10, 12, 14–17, 19–24 trong `ImageLoader`; `image_path` người dùng vẫn được ưu tiên.
- Không mapping Food 13 vì ảnh có watermark; không mapping Food 18 vì ảnh có watermark và thể hiện sinh tố bơ–xoài, chưa đủ căn cứ là đúng món sinh tố bơ.
- Food 16, 21 và 23 là thumbnail Bing lần lượt 392×220, 390×220 và 330×220; đã mapping theo yêu cầu nhưng cần thay bằng ảnh nguồn có độ phân giải tốt hơn trước khi công khai.
- Toàn bộ ảnh mới đều `UNVERIFIED`, chỉ phù hợp demo cá nhân cho tới khi xác minh quyền phân phối; chi tiết URL nằm trong `docs/image-sources.md`.
- Không thay đổi schema, seed, migration, database chính hoặc `REQUIREMENTS.md`; không commit/push.

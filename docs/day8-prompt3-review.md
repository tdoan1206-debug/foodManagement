# Ngày 8 — Prompt 3 — Báo cáo review tích hợp

## Xác minh bổ sung Prompt 3.1 và nghiệm thu cuối

Người dùng xác nhận hai giao dịch ngày 15/12/2026 là thao tác nghiệm thu có chủ ý và được giữ nguyên. Hai hóa đơn INV-1741 và INV-635 có tổng 144.000 VNĐ. Baseline được chấp nhận gồm 166 dòng, 36 hóa đơn, 36 đơn PAID, 2 đơn OPEN và doanh thu 2.391.000 VNĐ. Chưa xác định nguyên nhân tăng một dòng chi tiết.

Fingerprint chỉ đọc khớp báo cáo Prompt 3 trên cả 9 bảng. Hai thư mục audit tạm không tồn tại. Người dùng xác nhận lịch sử, thống kê, Dashboard và thao tác đăng xuất, đăng nhập, chuyển tài khoản hoạt động bình thường. Kết quả 204/204 PASS vẫn có hiệu lực khi chỉ cập nhật Markdown.

## A. Kết luận

**PASS WITH WARNINGS**. Regression đầy đủ đạt 204/204. Database chính giữ nguyên trong quá trình kiểm thử. Baseline trước kiểm thử khác mốc Prompt 2.5, nguyên nhân và người thực hiện giao dịch không được xác minh.

## B. Review chức năng

| Nhóm | Kết quả |
| --- | --- |
| Ngày 1–2 — nền tảng, MySQL, JDBC và mô hình | PASS |
| Ngày 3 — đăng nhập, tài khoản, phân quyền | PASS |
| Ngày 4 — danh mục, món ăn | PASS |
| Ngày 5 — bàn và trạng thái phục vụ | PASS |
| Ngày 6 — khuyến mại, gọi món và đơn hàng | PASS |
| Ngày 7 — thanh toán mô phỏng, hóa đơn PDF | PASS |
| Ngày 8 — lịch sử, thống kê, Dashboard | PASS |

Lịch sử chỉ đọc đơn PAID, phân trang và lọc tại SQL, sắp xếp theo thời gian và ID. Thống kê dùng tổng tiền đã lưu, tổng hợp chi tiết theo định danh món và chọn tên snapshot gần nhất. Kiểm thử hiện có bao phủ ranh giới ngày, tháng, năm và tên snapshot khác nhau. Tên bàn và nhân viên trên hóa đơn lấy theo dữ liệu hiện hành do schema chưa lưu snapshot hai tên này.

Người dùng đã nghiệm thu thủ công Prompt 2.4, gồm khoảng 366 ngày, và Prompt 2.5 cho cả ADMIN và STAFF.

## C. Kiểm thử tích hợp

| Kịch bản | Bằng chứng |
| --- | --- |
| A — tiền mặt | Test mới đi từ mở đơn, thêm và sửa món, ghi chú, giảm giá đến thanh toán, tiền thừa, giải phóng bàn, lịch sử, thống kê và Dashboard. |
| B — chuyển khoản | Cùng test kiểm tra chuyển khoản mô phỏng, tổng tiền, thống kê từng phương thức và từ chối thanh toán trùng. |
| C — snapshot | Cùng test đổi tên, giá, trạng thái món và khuyến mại, kiểm tra hóa đơn, PDF tiếng Việt và thống kê giữ nguyên. Test StatisticsIntegrationTest đã có kiểm tra nhiều tên snapshot của cùng món. |
| D — thất bại và trùng | Test mới kiểm tra thiếu tiền và thanh toán lại, đối chiếu số liệu. InvoiceDaoIntegrationTest đã có kiểm thử rollback sau khi chèn hóa đơn và thanh toán đồng thời. |

Smoke JavaFX đã chạy ứng dụng thật với database kiểm thử, đăng nhập ADMIN và STAFF, mở POS, lịch sử, thống kê và các màn hình quản trị được phép, đăng xuất và đóng cửa sổ. Smoke chỉ mở màn hình POS, luồng thanh toán xuyên suốt được kiểm tra qua các service và DAO thật. Không thực hiện đăng nhập tương tác trên database chính.

## D. Review bảo mật

Sidebar, factory, controller và service được rà soát. ADMIN có thống kê và quyền thay đổi dữ liệu quản trị. STAFF có POS, thanh toán, lịch sử và PDF. Bảng phục vụ vẫn cho STAFF xem theo quyết định Ngày 5, các thao tác quản lý bàn yêu cầu ADMIN. Dashboard STAFF nhận DTO riêng, không gọi thống kê và không chứa doanh thu hay top món.

Cấu hình kiểm thử được Git bỏ qua. Guard kiểm tra URL, DATABASE() và từ chối tài khoản root. Các kiểm thử ghi dữ liệu đã chạy trên food_management_test với food_test. Không dùng cấu hình chính làm phương án dự phòng khi bật integration. Không phát hiện thông tin kết nối thật trong các tệp chuẩn bị đưa vào Git. Các ví dụ dùng giá trị thay thế.

## E. Lỗi phát hiện và xử lý

Mức trung bình — truy vấn xác minh tài khoản có thể hoàn tất sau khi người dùng đổi phiên, làm kết thúc nhầm phiên mới hoặc chấp nhận phiên cũ. SessionManager kiểm tra theo danh tính phiên, chỉ kết thúc đúng phiên đã kiểm tra. Các service liên quan xác minh lại phiên sau truy vấn. SessionSwitchAccessTest kiểm tra hai trường hợp tài khoản còn hoạt động và bị khóa cho lịch sử bán hàng và thống kê.

## F. Kết quả kiểm thử

| Lệnh | PASS | FAIL | ERROR | SKIPPED |
| --- | ---: | ---: | ---: | ---: |
| mvn -o clean compile | — | 0 | 0 | — |
| mvn -o test | 122 | 0 | 0 | 82 |
| mvn -o '-Dfoodmanagement.integrationTest=true' test | 204 | 0 | 0 | 0 |

Surefire xác nhận 204 test, tăng 4 so với mốc 200. Hai unit test kiểm tra chuyển phiên, một integration test xuyên suốt và một smoke JavaFX đăng nhập thực được bổ sung. Suite mặc định bỏ qua 82 integration test theo cấu hình. Maven được gọi qua bản 3.9.12 trong cache và JDK 21.

## G. Database

Dấu SHA-256 được tính từ toàn bộ cột của từng dòng, theo thứ tự ID, có phân biệt NULL. Mỗi giá trị dưới đây trùng hoàn toàn trước và sau kiểm thử.

| Bảng | Số dòng | SHA-256 | Sau |
| --- | ---: | --- | --- |
| roles | 2 | `cffe0cd7ede14846f21c6e9920d5b40d3587b552cc8a62a9094ec63afcff7896` | không đổi |
| users | 4 | `9e67eff18749c7f895b2485a7ca12202b1cf6c73aeffbb8713e531a28cb3c468` | không đổi |
| restaurant_tables | 12 | `70d1e17401bd20c4240e1f45dc15dc8c82c7ff57cf1b31c8bf1e4b99d53460bd` | không đổi |
| categories | 5 | `a650ad0d10749e7f3b261154d226f0965d1040899395341f01993521098d1a72` | không đổi |
| promotions | 3 | `02277d9d30ad3a4e0bb55f04586b5aeac72796f60fbf7657c831d6ec05e766bf` | không đổi |
| foods | 24 | `ac8697d6544d217baeec4954aeb51655b0f83b1c5a7a43e074b613fd4fe3a8b2` | không đổi |
| orders | 38 | `0f1da59ae311da4b794d5a2a503cdf3d30f0eefcf41831dfa60363d612a8c9ba` | không đổi |
| order_details | 42 | `794d0dc21824fce5cd0c59df08737114e0b81f9b0824270df0b8713c604d1522` | không đổi |
| invoices | 36 | `0f038a6c3d4489723ecda4dbea356ea1f664c7546540a454d8f3d9e6ab319caf` | không đổi |

Baseline thực tế trước và sau đều có 166 dòng, 36 hóa đơn, 36 PAID, 2 OPEN. Tổng trước giảm 2.423.000 VNĐ, giảm 32.000 VNĐ, doanh thu 2.391.000 VNĐ. Tiền mặt 1.648.500 VNĐ, chuyển khoản 742.500 VNĐ. Tổng lượng món 57. Bàn trống 10, đang phục vụ 2, ngừng hoạt động 0.

Mốc trước đó có 163 dòng, 34 hóa đơn, 34 PAID, 4 OPEN và doanh thu 2.247.000 VNĐ. Số liệu đã khác khi bắt đầu Prompt 3. Không xác định được tác nhân từ phép đối chiếu này. Không chỉnh sửa hay khôi phục database chính.

Database kiểm thử cũng có cả 9 fingerprint trùng trước và sau. Fixture mới được xóa theo ID riêng trong transaction. Các test còn kiểm tra rollback và dọn dữ liệu theo phạm vi của chúng.

## H. Git và tệp tạm

HEAD 653e09b. Không commit, không push. `git diff --check` đạt, Git có cảnh báo chuyển LF sang CRLF. REQUIREMENTS.md được giữ nguyên chỉnh sửa của người dùng. Không sửa schema.sql hay seed.sql.

Không tìm thấy .day85-audit/Audit.java hoặc thư mục .day85-audit. Công cụ .day83-review do đợt review này tạo và được xóa sau đối chiếu. Cấu hình database cục bộ, target, cache Maven, ảnh chụp và log kiểm thử được Git bỏ qua. Không đưa chúng vào commit. Tệp DOCX gốc cũng được bỏ qua.

Danh sách dưới đây bao gồm thay đổi từ HEAD, gồm cả phần triển khai trước Prompt 3. M là tệp đã theo dõi, ?? là tệp mới. Các tệp nguồn và kiểm thử mới phục vụ các chức năng đã triển khai cần được review trước khi stage.

### Tài liệu và chỉnh sửa người dùng

- M `PROGRESS.md`
- M `README.md`
- M `REQUIREMENTS.md`
- M `docs/architecture.md`
- M `docs/ui-backlog.md`
- ?? `docs/day8-prompt3-review.md`

### Nghiệp vụ, phân quyền và truy cập dữ liệu

- M `src/main/java/com/foodmanagement/Main.java`
- M `src/main/java/com/foodmanagement/dao/InvoiceDao.java`
- M `src/main/java/com/foodmanagement/dao/InvoiceRepository.java`
- M `src/main/java/com/foodmanagement/security/SessionManager.java`
- M `src/main/java/com/foodmanagement/service/AccountManagementService.java`
- M `src/main/java/com/foodmanagement/service/AuthenticationService.java`
- M `src/main/java/com/foodmanagement/service/CategoryService.java`
- M `src/main/java/com/foodmanagement/service/FoodService.java`
- M `src/main/java/com/foodmanagement/service/OrderService.java`
- M `src/main/java/com/foodmanagement/service/PaymentService.java`
- M `src/main/java/com/foodmanagement/service/PromotionService.java`
- M `src/main/java/com/foodmanagement/service/RestaurantTableService.java`
- ?? `src/main/java/com/foodmanagement/dao/DashboardDao.java`
- ?? `src/main/java/com/foodmanagement/dao/DashboardRepository.java`
- ?? `src/main/java/com/foodmanagement/dao/StatisticsDao.java`
- ?? `src/main/java/com/foodmanagement/dao/StatisticsRepository.java`
- ?? `src/main/java/com/foodmanagement/service/DashboardService.java`
- ?? `src/main/java/com/foodmanagement/service/InvoiceHistoryService.java`
- ?? `src/main/java/com/foodmanagement/service/SalesAccess.java`
- ?? `src/main/java/com/foodmanagement/service/StatisticsService.java`

### Model và DTO

- ?? `src/main/java/com/foodmanagement/model/BestSellingFood.java`
- ?? `src/main/java/com/foodmanagement/model/DashboardData.java`
- ?? `src/main/java/com/foodmanagement/model/DashboardOperations.java`
- ?? `src/main/java/com/foodmanagement/model/InvoiceHistoryDetails.java`
- ?? `src/main/java/com/foodmanagement/model/InvoiceHistoryEntry.java`
- ?? `src/main/java/com/foodmanagement/model/InvoiceHistoryFilter.java`
- ?? `src/main/java/com/foodmanagement/model/InvoiceHistoryPage.java`
- ?? `src/main/java/com/foodmanagement/model/InvoiceHistoryQuery.java`
- ?? `src/main/java/com/foodmanagement/model/PaymentStatistics.java`
- ?? `src/main/java/com/foodmanagement/model/RevenueOverview.java`
- ?? `src/main/java/com/foodmanagement/model/RevenuePoint.java`
- ?? `src/main/java/com/foodmanagement/model/StatisticsGranularity.java`
- ?? `src/main/java/com/foodmanagement/model/StatisticsPeriod.java`
- ?? `src/main/java/com/foodmanagement/model/StatisticsReport.java`

### Giao diện JavaFX, FXML và CSS

- M `src/main/java/com/foodmanagement/ui/AppControllerFactory.java`
- M `src/main/java/com/foodmanagement/ui/AppNavigator.java`
- M `src/main/java/com/foodmanagement/ui/IconFactory.java`
- M `src/main/java/com/foodmanagement/ui/UiTaskRunner.java`
- M `src/main/java/com/foodmanagement/ui/controller/MainController.java`
- M `src/main/resources/css/app.css`
- M `src/main/resources/fxml/main.fxml`
- ?? `src/main/java/com/foodmanagement/ui/InvoiceHistoryPresentation.java`
- ?? `src/main/java/com/foodmanagement/ui/controller/DashboardController.java`
- ?? `src/main/java/com/foodmanagement/ui/controller/InvoiceHistoryController.java`
- ?? `src/main/java/com/foodmanagement/ui/controller/InvoiceHistoryDetailController.java`
- ?? `src/main/java/com/foodmanagement/ui/controller/StatisticsController.java`
- ?? `src/main/resources/fxml/dashboard.fxml`
- ?? `src/main/resources/fxml/invoice-history-detail.fxml`
- ?? `src/main/resources/fxml/invoice-history.fxml`
- ?? `src/main/resources/fxml/statistics.fxml`

### Kiểm thử

- M `src/test/java/com/foodmanagement/dao/AuthenticationIntegrationTest.java`
- M `src/test/java/com/foodmanagement/dao/CategoryManagementIntegrationTest.java`
- M `src/test/java/com/foodmanagement/dao/DatabaseIntegrationTest.java`
- M `src/test/java/com/foodmanagement/dao/FoodManagementIntegrationTest.java`
- M `src/test/java/com/foodmanagement/dao/InvoiceDaoIntegrationTest.java`
- M `src/test/java/com/foodmanagement/dao/OrderItemAddIntegrationTest.java`
- M `src/test/java/com/foodmanagement/dao/OrderManagementIntegrationTest.java`
- M `src/test/java/com/foodmanagement/dao/PromotionManagementIntegrationTest.java`
- M `src/test/java/com/foodmanagement/dao/RestaurantTableDaoIntegrationTest.java`
- M `src/test/java/com/foodmanagement/dao/RestaurantTableManagementIntegrationTest.java`
- M `src/test/java/com/foodmanagement/service/PaymentServiceTest.java`
- M `src/test/java/com/foodmanagement/ui/FxmlSmokeIntegrationTest.java`
- M `src/test/java/com/foodmanagement/ui/SalesUiIntegrationTest.java`
- ?? `src/test/java/com/foodmanagement/config/TestDatabaseGuardTest.java`
- ?? `src/test/java/com/foodmanagement/config/TestDatabaseSettings.java`
- ?? `src/test/java/com/foodmanagement/dao/DashboardIntegrationTest.java`
- ?? `src/test/java/com/foodmanagement/dao/Day8WorkflowIntegrationTest.java`
- ?? `src/test/java/com/foodmanagement/dao/InvoiceHistoryIntegrationTest.java`
- ?? `src/test/java/com/foodmanagement/dao/StatisticsIntegrationTest.java`
- ?? `src/test/java/com/foodmanagement/service/DashboardServiceTest.java`
- ?? `src/test/java/com/foodmanagement/service/InvoiceHistoryServiceTest.java`
- ?? `src/test/java/com/foodmanagement/service/SessionSwitchAccessTest.java`
- ?? `src/test/java/com/foodmanagement/service/StatisticsServiceTest.java`
- ?? `src/test/java/com/foodmanagement/support/DashboardFixture.java`
- ?? `src/test/java/com/foodmanagement/ui/DashboardUiTest.java`
- ?? `src/test/java/com/foodmanagement/ui/InvoiceHistoryUiTest.java`
- ?? `src/test/java/com/foodmanagement/ui/StatisticsUiTest.java`

### Cấu hình mẫu và công cụ

- M `src/main/java/com/foodmanagement/config/DatabaseConnection.java`
- ?? `scripts/InitializeTestDatabase.java`
- ?? `src/main/resources/database-test.properties.example`

## I. Cảnh báo

JavaFX cảnh báo unnamed module. Kiểm tra javac bổ sung ghi nhận API TableView deprecated tại AccountsController, CategoriesController, FoodsController và PromotionsController, cùng cảnh báo unchecked tại InvoiceHistoryController, InvoiceHistoryDetailController và StatisticsController. Test PromotionUiIntegrationTest cũng có unchecked. Không phát hiện lỗi chức năng do các cảnh báo này trong suite đã chạy. Giữ nguyên hệ thống module và dependency. Các hạng mục DPI và thẩm mỹ tiếp tục nằm trong backlog Ngày 10.

## J. Mức độ sẵn sàng

Prompt 3 đủ điều kiện chuyển sang Prompt 4. Người dùng đã xác nhận nghiệm thu cuối và cho phép commit, push trong Prompt 4.

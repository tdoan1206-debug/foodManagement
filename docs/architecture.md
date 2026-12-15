# Kiến trúc hệ thống

## Lịch sử hóa đơn và dữ liệu theo vai trò — Ngày 8

- `InvoiceHistoryController` và `InvoiceHistoryDetailController` gọi `InvoiceHistoryService` qua `UiTaskRunner`. Service xác minh ADMIN/STAFF qua `SalesAccess`, kiểm tra bộ lọc và dùng `InvoiceRepository`/`InvoiceDao` để đọc đơn PAID, lọc và phân trang tại MySQL.
- Chi tiết và PDF dùng tên món, đơn giá, số lượng và tổng đã lưu. `InvoicePdfService` tái sử dụng bộ xuất Ngày 7. Tên bàn và người thanh toán là nhãn hiện hành do schema chưa lưu snapshot hai tên này.
- `StatisticsService` chỉ cấp báo cáo cho ADMIN. `StatisticsRepository` và `StatisticsDao` tổng hợp trong transaction chỉ đọc, trả DTO cho KPI, biểu đồ và bảng.
- `DashboardService` đọc trạng thái vận hành qua `DashboardRepository`/`DashboardDao` và hóa đơn gần nhất qua lịch sử. ADMIN nhận báo cáo thống kê, STAFF nhận DTO riêng không chứa doanh thu hoặc top món.
- `AppNavigator` và `AppControllerFactory` điều hướng và tạo controller theo phiên. `SessionManager` kiểm tra danh tính phiên, cho phép kết thúc đúng phiên đã kiểm tra. Các service xác minh lại phiên sau khi đọc tài khoản để tránh sử dụng kết quả cũ khi đổi tài khoản.
- Controller bỏ kết quả tải cũ khi bộ lọc hoặc màn hình thay đổi. Cấu hình kiểm thử riêng qua `DatabaseConnection` kiểm tra URL và database thực tế trước khi cho phép integration test.

## Thống kê doanh thu và món bán chạy (Ngày 8, Prompt 2.3)

- `StatisticsService` chỉ cho ADMIN truy cập sau khi đọc lại trạng thái và vai trò tài khoản. Phiên bị kết thúc khi tài khoản không còn khớp. Quyền xem lịch sử của STAFF giữ nguyên.
- `report(period, granularity)` trả báo cáo với top 5. Có thể truyền `topLimit` từ 1 đến 100 qua overload thứ ba. `today(granularity, topLimit)` và `currentMonth(granularity, topLimit)` dùng đồng hồ theo Asia/Ho_Chi_Minh.
- `StatisticsPeriod` tính cả ngày đầu và ngày cuối, tối đa 366 ngày. MySQL lưu `paid_at` dạng DATETIME theo giờ địa phương. DAO truyền hai mốc LocalDateTime theo khoảng nửa mở, không đổi múi giờ lần nữa và không bọc cột trong hàm ở WHERE.
- `StatisticsDao` tổng hợp bằng PreparedStatement trong một transaction chỉ đọc, REPEATABLE READ. Các phần báo cáo dùng cùng snapshot. Hóa đơn phải gắn đơn PAID, có dòng món, subtotal khớp tổng giá dòng, số tiền và phương thức hợp lệ. Không cộng hóa đơn sau khi JOIN trực tiếp với nhiều dòng món.
- Doanh thu thực tế là tổng `invoices.total_amount`, giảm giá là tổng `discount_amount`, trước giảm là tổng `subtotal`. Trung bình chia doanh thu cho số hóa đơn, làm tròn HALF_UP đến hai chữ số. Số món là tổng `quantity`.
- Giá trị bán món là tổng `order_details.unit_price * quantity` trước giảm giá cấp hóa đơn. Nhóm theo `food_id`, lấy tên snapshot mới nhất trong kỳ theo thời điểm thanh toán, ID hóa đơn và ID dòng. Không lọc theo trạng thái bán hiện tại. Xếp theo số lượng, giá trị bán và ID món.
- Service bổ sung ngày/tháng và phương thức không có giao dịch với giá trị 0. DTO bất biến chứa dữ liệu cho các màn hình sau này.

## Tổng quan

Ứng dụng desktop JavaFX theo MVC, bổ sung Service và DAO. Luồng phụ thuộc: View (FXML/CSS) → Controller → Service → DAO → JDBC/MySQL. Model chứa dữ liệu và kiểu miền; Config cung cấp kết nối; Security xử lý BCrypt và vai trò; Util chứa định dạng tiền/ngày. Ngày 7 đã hoàn thành thanh toán mô phỏng và xem/xuất hóa đơn PDF trên kiến trúc hiện có.

```mermaid
flowchart LR
  V[JavaFX View / FXML] --> C[Controller]
  C --> S[Service]
  S --> D[DAO]
  D --> J[JDBC]
  J --> M[(MySQL 8)]
  S --> P[Security / Policy]
  C --> U[Util]
  S --> PDF[InvoicePdfService]
  PDF --> BOX[PDFBox / embedded Noto Sans]
  PDF --> META[InvoicePdfMetadataDao: current table and staff labels]
```

## Quy tắc tầng

- Controller chuyển thao tác UI sang service và cập nhật view; không chứa SQL.
- Service thực hiện xác thực đầu vào, kiểm tra vai trò và ranh giới transaction.
- DAO dùng PreparedStatement, ánh xạ result set; không chứa quy tắc giao diện.
- Giao dịch dùng Connection chung, commit khi toàn bộ nghiệp vụ thành công và rollback khi lỗi.
- Công việc I/O chạy nền bằng JavaFX Task/Service hoặc `UiTaskRunner` để giữ UI phản hồi.
- Cấu hình DB lấy từ file local hoặc biến môi trường; không đóng gói mật khẩu vào mã nguồn.

## Khởi tạo ngày 1

Ngày 1, `Main` dựng một Stage JavaFX tối thiểu để xác minh môi trường. Luồng màn hình và nghiệp vụ xác thực được bổ sung trong Ngày 3 như mô tả dưới đây.

## Luồng xác thực và tài khoản (Ngày 3)

- `Main` tạo `UserAccountDao`, `PasswordHasher`, `SessionManager`, các service và `AppNavigator`, sau đó mở `login.fxml`.
- `LoginController` gọi `AuthenticationService`; truy vấn `UserAccountDao` tải user cùng `Role`, BCrypt xác minh hash và service tạo `UserSession` chỉ gồm ID, username, tên hiển thị và vai trò.
- `MainController` dựng shell và chỉ hiển thị mục Tài khoản cho ADMIN. `AccountManagementService` đọc lại trạng thái/vai trò trong MySQL và kiểm tra quyền cho mỗi nghiệp vụ; ẩn điều hướng không phải ranh giới bảo mật.
- `AuthenticationService` đối chiếu trạng thái và vai trò trong MySQL khi đổi mật khẩu; nếu tài khoản bị khóa, không còn tồn tại hoặc bị đổi vai trò, service xóa session cũ và yêu cầu đăng nhập lại. Session được xác minh khi thao tác nghiệp vụ tiếp theo chạy, không có cơ chế push thông báo giữa các tiến trình desktop.
- DAO trả `AccountSummary` không chứa hash cho bảng. Các thay đổi vai trò/trạng thái khóa hàng vai trò ADMIN và tài khoản trong một transaction để giữ ít nhất một ADMIN hoạt động.
- `UiTaskRunner` chạy JDBC ngoài JavaFX Application Thread; controller chỉ cập nhật giao diện trên JavaFX thread.
- `DatabaseConnection` giữ exception JDBC gốc làm cause nhưng thông báo bề mặt không chứa URL/tài khoản/mật khẩu.

## Quản lý bàn và trạng thái phục vụ (Ngày 5)

- `RestaurantTableDao` lấy bàn cùng số đơn OPEN bằng một truy vấn tổng hợp, tránh truy vấn N+1. `RestaurantTable` giữ trạng thái hoạt động và sự kiện có đơn OPEN; `RestaurantTableStatus` suy ra `AVAILABLE`, `OCCUPIED` hoặc `INACTIVE`. Không lưu trạng thái phục vụ dư thừa vào MySQL; PAID/CANCELLED không được tính là đơn đang phục vụ.
- `RestaurantTableService` kiểm tra session còn hoạt động, vai trò ADMIN cho thao tác ghi, tên duy nhất, sức chứa 1–100 và giới hạn trường văn bản. Controller chỉ điều phối giao diện và gọi Service.
- Thao tác ngừng sử dụng, kích hoạt và xóa khóa dòng bàn trong transaction trước khi kiểm tra đơn. Bàn có đơn OPEN không thể ngừng/xóa; bàn có bất kỳ lịch sử đơn nào không thể xóa cứng. Khóa ngoại tiếp tục bảo vệ tham chiếu đơn/hóa đơn. Bàn inactive có đơn OPEN được báo rõ, không tự sửa.
- **Hợp đồng tạo đơn cho Ngày 6:** trên cùng `Connection` và trong cùng transaction, khóa bàn bằng `SELECT ... FOR UPDATE`, xác nhận bàn tồn tại và đang hoạt động, kiểm tra chưa có đơn OPEN rồi tạo đơn OPEN. Phải giữ khóa đến commit/rollback. UNIQUE trên `orders.active_table_id` là ràng buộc cuối cùng bảo đảm tối đa một đơn OPEN trên mỗi bàn; không tách kiểm tra và insert thành hai transaction. Tái sử dụng `RestaurantTableService`/DAO khi phù hợp; không triển khai nghiệp vụ tạo đơn trong Ngày 5.

## Tính khuyến mại cho đơn đang mở (Ngày 6, Prompt 2.6)

- `OrderDao` đọc header, dòng chi tiết, liên kết khuyến mại hiện tại của từng món và `CURRENT_TIMESTAMP` trong một câu SELECT. `OrderPricingService` chỉ áp dụng phần trăm khi order đang OPEN, liên kết món còn tồn tại, dữ liệu khuyến mại hợp lệ và thời điểm DB nằm trong khoảng `[starts_at, ends_at)`. `Promotion.isUsableAt` là predicate dùng chung cho danh sách quản trị, menu bán hàng và giá đơn.
- Giá gốc của mỗi dòng lấy từ `order_details.unit_price × quantity`. Mức giảm được tính bằng `BigDecimal`, làm tròn HALF_UP đến hai chữ số thập phân cho từng dòng trước khi cộng; tổng tiền là subtotal trừ tổng giảm. Giới hạn subtotal/tổng theo `DECIMAL(14,2)` là `999999999999.99`. Giao diện chỉ hiển thị `OrderSummary` mà Service đã tính.
- Khuyến mại đang bật/tắt, hết hạn hoặc thay đổi liên kết món sẽ ảnh hưởng lần đọc tiếp theo của order OPEN; dữ liệu đơn không ghi snapshot khuyến mại riêng trong schema hiện tại. Truy vấn giá là một SELECT nhất quán, không khóa thêm dòng promotion/food; các transaction gọi món và chỉnh sửa order vẫn dùng thứ tự khóa hiện có.
- Order PAID/CANCELLED không được tính lại theo khuyến mại hiện hành. Hóa đơn đã lưu không bị thay đổi. Prompt 2.1 hiện thực thanh toán trên cùng transaction: khóa/kiểm tra order, đọc lại dòng món và khuyến mại, tính subtotal/discount/total bằng `OrderPricingService`, không dùng số tổng giao diện làm nguồn ghi.
- Prompt 2.6 không thêm nút thanh toán, không tạo hóa đơn và không sửa `schema.sql`/`seed.sql`.

## Quản lý khuyến mại và bán hàng theo bàn (Ngày 6)

- `PromotionService` xử lý CRUD và chỉ cho ADMIN quản lý. Service kiểm tra lại session, tài khoản còn hoạt động và vai trò trong DB; `PromotionDao` dùng `PreparedStatement` và transaction cho các thay đổi cần khóa dữ liệu.
- `OrderService` cung cấp API bán hàng cho ADMIN/STAFF và kiểm tra lại tài khoản/vai trò ở Service. `CategoryService` và `FoodService` cung cấp dữ liệu danh mục/thực đơn hiện hành; Controller không truy cập JDBC trực tiếp.
- `OrderDao.openOrCreateForTable` khóa dòng bàn trước, kiểm tra trạng thái và đơn OPEN trên cùng connection/transaction rồi trả đơn hiện có hoặc tạo đơn mới. UNIQUE trên `orders.active_table_id` là ràng buộc cuối cho một đơn OPEN mỗi bàn.
- Các transaction cập nhật order dùng thứ tự khóa **bàn → đơn → danh mục → món → chi tiết**. Gọi món đọc lại món/giá từ MySQL trong transaction và lưu `food_name_snapshot` cùng `unit_price`; tăng số lượng chỉ được phép khi món/danh mục còn hợp lệ và snapshot hiện hành khớp. Giảm, sửa ghi chú và xóa dòng chỉ tác động chi tiết thuộc đúng đơn OPEN. Xóa dòng cuối không tự đóng đơn.
- `OrderPricingSnapshot` gom order, dòng chi tiết, liên kết promotion hiện hành và một thời điểm DB. `OrderPricingService` thuần nghiệp vụ tạo `OrderLinePricing` và `OrderSummary`; Controller chỉ trình bày kết quả này. Không sao chép công thức discount trong giao diện.
- `UiTaskRunner` chuyển JDBC khỏi JavaFX Application Thread; kết quả thành công/lỗi được đưa lại JavaFX thread trước khi cập nhật view. POS dùng request sequence và order ID để bỏ qua kết quả cũ khi người dùng chuyển bàn.
- API đọc pricing snapshot thông thường vẫn không khóa order; riêng thanh toán Prompt 2.1 dùng đường đọc trên cùng connection/transaction có khóa và kiểm tra trạng thái trước khi ghi. Không dùng tổng dự kiến từ UI làm nguồn ghi.
- Schema lưu `food_name_snapshot` và `unit_price` theo từng chi tiết, còn subtotal, tổng `discount_amount`, total, tiền nhận/thừa, phương thức và thời điểm nằm trong invoice. `order_details` không lưu khuyến mại snapshot theo dòng; PDF Prompt 2.3 hiển thị thành tiền dòng trước khuyến mại và discount tổng đã lưu trong invoice, không phân bổ lại discount. Không thay đổi schema.

## Thanh toán và xuất hóa đơn (Ngày 7, Prompts 2.1–2.4)

- `PaymentService` xác thực session ADMIN/STAFF và kiểm tra lại tài khoản còn hoạt động/vai trò hiện hành. UI gọi service để lấy quote, settle đơn hoặc đọc hóa đơn; không thực hiện SQL hoặc quyết định tổng tiền.
- `InvoiceDao` dùng `READ_COMMITTED`, xác minh actor trước khi khóa bàn → đơn → các dòng chi tiết, rồi đọc lại giá/khuyến mại trong một pricing snapshot có thời điểm DB. Service so quote đã xác nhận với snapshot mới nhất; nếu đổi thì từ chối và yêu cầu xác nhận lại. Tổng và tiền nhận dùng `BigDecimal`; tổng từ UI không được tin làm nguồn ghi.
- Tạo invoice và chuyển order `OPEN` sang `PAID` trong cùng transaction; lỗi trước commit rollback. `UNIQUE` theo order và invoice number cùng kiểm tra trạng thái chặn thanh toán trùng. Trạng thái bàn được suy ra từ việc không còn đơn OPEN, không ghi cột bàn mới.
- Các thao tác order giữ thứ tự khóa bàn → đơn → danh mục → món → chi tiết khi cần các khóa đó. Thanh toán dùng bàn → đơn → chi tiết; không thêm khóa promotion/food. Một truy vấn pricing snapshot bảo đảm hóa đơn dùng cùng một trạng thái đã commit của dữ liệu giá/khuyến mại.
- Thanh toán là mô phỏng: tiền mặt ghi số khách đưa/tiền thừa; chuyển khoản chỉ ghi `TRANSFER_SIMULATED` và không gọi API ngân hàng/cổng thanh toán.
- `InvoicePdfService.write(InvoiceDetails, Path)` định dạng và render PDFBox 3.0.8 độc lập JavaFX. Caller lấy dữ liệu qua `PaymentService`; service PDF không tạo invoice, thanh toán lại hoặc cập nhật MySQL. `InvoicePdfMetadataDao` chỉ đọc liên kết hóa đơn/đơn/bàn và nhân viên để thêm tên hiển thị.
- Hóa đơn dùng khổ A5 dọc, font Noto Sans static Regular/Bold nhúng trong PDF (SIL Open Font License 1.1). Nội dung tiền dùng `BigDecimal` và dữ liệu đã lưu; thiếu glyph thì từ chối xuất rõ ràng. Dòng snapshot được xuống dòng theo bề rộng thực, tiêu đề bảng lặp ở trang tiếp, trang dài có số trang và trang tổng kết riêng khi cần chỗ.
- Tên món và giá dòng lấy từ `OrderDetail` snapshot; subtotal/discount/total/phương thức/tiền nhận/tiền thừa lấy nguyên trạng từ `Invoice`. Tên bàn và nhân viên không có snapshot trong schema, nên PDF dùng tên hiện tại; đây là giới hạn lịch sử. Không thêm schema hay dịch vụ bên ngoài.
- Tệp được ghi vào đường dẫn caller cung cấp khi thư mục đã có và tệp chưa tồn tại. Service dùng tệp tạm trong cùng thư mục, tạo đích bằng `CREATE_NEW`, không ghi đè đích có sẵn, dọn tệp khi lỗi và chỉ trả thành công sau khi ghi hoàn tất. `InvoicePdfService.suggestedFileName(...)` cung cấp tên an toàn cho FileChooser. `Desktop.open` mở đúng PDF đã lưu, không thực thi lệnh shell.
- `PaymentDialogController` điều phối trạng thái, validation trình bày và tác vụ nền bằng `UiTaskRunner`; các sequence token vô hiệu hóa callback cũ sau đóng dialog. Không lưu lịch sử hội thoại hoặc thêm chức năng tra cứu/lịch sử hóa đơn đầy đủ trong Ngày 7.

## Thay đổi kiến trúc

Không thay đổi công nghệ so với yêu cầu tổng thể. JavaFX plugin Maven quản lý khởi chạy; ứng dụng chưa khai báo `module-info.java` ở giai đoạn khung để giảm rào cản plugin/module path, có thể bổ sung khi cần đóng gói.

## Trợ lý AI gợi ý món ăn (kiến trúc dự kiến — Ngày 9)

Sơ đồ sau là định hướng, chưa phản ánh các lớp đã triển khai. Tên lớp sẽ được đối chiếu với mã nguồn bán hàng thực tế vào Ngày 9.

```mermaid
flowchart LR
  V[JavaFX View / FXML] --> C[AIChatController]
  C --> S[AIRecommendationService]
  S --> F[FoodService]
  F --> D[Food DAO / Repository]
  D --> DB[(MySQL: thực đơn và khuyến mại)]
  S --> AI[AI Client]
  AI --> EXT[Nhà cung cấp model qua API]
  S --> R[Rule-based fallback]
  C -->|chỉ sau xác nhận| O[OrderService / service bán hàng thực tế]
  O --> OD[Order DAO / Repository]
  OD --> DB
```

### Ranh giới và an toàn

- JavaFX View gọi `AIChatController`; controller chuyển yêu cầu tới `AIRecommendationService`, không gọi SQL hoặc API trực tiếp.
- `AIRecommendationService` lấy danh sách ứng viên qua `FoodService`, gọi AI Client hoặc bộ gợi ý quy tắc dự phòng. AI không có quyền tạo/truy vấn SQL và chỉ nhận dữ liệu món tối thiểu cần cho đề xuất.
- Không gửi mật khẩu, BCrypt hash, dữ liệu tài khoản, hóa đơn hoặc thông tin cá nhân không cần thiết. Không đưa API key vào mã nguồn, FXML, CSS, Git hay log; cấu hình bí mật phải ở ngoài repository và được cấp lúc chạy.
- Coi đầu ra model là dữ liệu không tin cậy: giới hạn kích thước/lược đồ phản hồi, chỉ chấp nhận ID món trong tập được FoodService trả về, giới hạn số lượng, tính lại giá và tổng bằng `BigDecimal`, kiểm tra lại trạng thái món/danh mục/khuyến mại và ngân sách ở service.
- Việc thêm món chỉ được gọi trên service bán hàng thực tế sau thao tác xác nhận của người dùng. Service đó phải kiểm tra lại session/quyền, đơn đang mở, trạng thái món và giá; không tự tạo đơn, thanh toán hoặc ghi dữ liệu từ luồng hội thoại.
- Đặt timeout kết nối/đọc, giới hạn nội dung prompt/phản hồi và kiểm soát số lần gọi. Chạy lời gọi mạng ngoài JavaFX Application Thread bằng `Task`/`UiTaskRunner`; hỗ trợ hủy hoặc thử lại phù hợp.
- Khi thiếu key, timeout, mất mạng hoặc API lỗi, hiển thị rõ chế độ AI không khả dụng và chuyển sang gợi ý quy tắc nếu có thể. Nhãn chế độ phải phân biệt rõ; không giả lập nội dung AI.
- Không cần bảng lịch sử hội thoại mới. Chỉ xem xét lưu dữ liệu nếu sau này phát sinh yêu cầu nghiệp vụ và có quyết định riêng về thời hạn, quyền truy cập và dữ liệu cá nhân.
## Giao diện thống kê kinh doanh — Ngày 8, Prompt 2.4

- Sidebar mở `statistics.fxml` qua `MainController` và `AppControllerFactory` cho ADMIN. STAFF không thấy mục này và không tạo được controller thống kê.
- `StatisticsController` gọi `StatisticsService.report` qua `UiTaskRunner`. Một báo cáo cung cấp KPI, chuỗi doanh thu, phương thức thanh toán và bảng món. Controller chỉ định dạng và trình bày kết quả.
- Bộ lọc dùng ngày Việt Nam, tính cả hai đầu và giới hạn 366 ngày. Controller gộp yêu cầu trùng, bỏ kết quả hết hạn và xóa dữ liệu đang hiển thị khi đổi kỳ hoặc gặp lỗi.
- JavaFX `LineChart`, `PieChart` và `TableView` dùng CSS chung. Bố cục chuyển hàng theo chiều rộng. Nhãn trục được giãn theo chiều rộng và chuỗi vẫn giữ mọi điểm.

## Dashboard ADMIN và STAFF — Ngày 8, Prompt 2.5

- Tuyến Tổng quan mở `dashboard.fxml` qua `MainController` và `DashboardController`. Nút nhanh dùng các tuyến Bán hàng, Bàn phục vụ, Lịch sử hóa đơn và Thống kê hiện có.
- `DashboardService` xác minh phiên và tài khoản qua `SalesAccess`. `DashboardData.Staff` chỉ chứa trạng thái phục vụ và tối đa 5 hóa đơn gần nhất. Chỉ nhánh ADMIN gọi `StatisticsService`.
- `DashboardDao` đọc số bàn theo trạng thái hoạt động và sự tồn tại của đơn OPEN. Số đơn OPEN được đếm độc lập. Bàn ngừng hoạt động có đơn OPEN được báo bất nhất.
- Báo cáo tháng cung cấp doanh thu tháng, hôm nay và top món. Khi 7 ngày đi qua tháng trước, Service đọc thêm phần ngày thuộc tháng trước. `InvoiceHistoryService` cung cấp trang đầu 5 hóa đơn theo thứ tự thời gian và ID giảm dần.
- `UiTaskRunner` chạy truy vấn nền. Controller xóa dữ liệu khi làm mới, bỏ callback của view đã rời màn hình và kiểm tra danh tính phiên trước khi hiển thị.

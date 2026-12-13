# Kiến trúc hệ thống

## Tổng quan

Ứng dụng desktop JavaFX theo MVC, bổ sung Service và DAO. Luồng phụ thuộc: View (FXML/CSS) → Controller → Service → DAO → JDBC/MySQL. Model chứa dữ liệu và kiểu miền; Config cung cấp kết nối; Security xử lý BCrypt và vai trò; Util chứa định dạng tiền/ngày. Xuất PDF là phạm vi dự kiến của Ngày 7, chưa triển khai.

```mermaid
flowchart LR
  V[JavaFX View / FXML] --> C[Controller]
  C --> S[Service]
  S --> D[DAO]
  D --> J[JDBC]
  J --> M[(MySQL 8)]
  S --> P[Security / Policy]
  C --> U[Util / PDF]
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
- Order PAID/CANCELLED không được tính lại theo khuyến mại hiện hành. Hóa đơn đã lưu không bị thay đổi. **Hợp đồng cho Ngày 7:** nghiệp vụ thanh toán phải khóa/kiểm tra order và tính subtotal, discount, total lại từ snapshot dòng món cùng trạng thái/link khuyến mại trong transaction thanh toán; không dùng số tổng từ giao diện hoặc lần đọc trước làm nguồn ghi hóa đơn.
- Prompt 2.6 không thêm nút thanh toán, không tạo hóa đơn và không sửa `schema.sql`/`seed.sql`.

## Quản lý khuyến mại và bán hàng theo bàn (Ngày 6)

- `PromotionService` xử lý CRUD và chỉ cho ADMIN quản lý. Service kiểm tra lại session, tài khoản còn hoạt động và vai trò trong DB; `PromotionDao` dùng `PreparedStatement` và transaction cho các thay đổi cần khóa dữ liệu.
- `OrderService` cung cấp API bán hàng cho ADMIN/STAFF và kiểm tra lại tài khoản/vai trò ở Service. `CategoryService` và `FoodService` cung cấp dữ liệu danh mục/thực đơn hiện hành; Controller không truy cập JDBC trực tiếp.
- `OrderDao.openOrCreateForTable` khóa dòng bàn trước, kiểm tra trạng thái và đơn OPEN trên cùng connection/transaction rồi trả đơn hiện có hoặc tạo đơn mới. UNIQUE trên `orders.active_table_id` là ràng buộc cuối cho một đơn OPEN mỗi bàn.
- Các transaction cập nhật order dùng thứ tự khóa **bàn → đơn → danh mục → món → chi tiết**. Gọi món đọc lại món/giá từ MySQL trong transaction và lưu `food_name_snapshot` cùng `unit_price`; tăng số lượng chỉ được phép khi món/danh mục còn hợp lệ và snapshot hiện hành khớp. Giảm, sửa ghi chú và xóa dòng chỉ tác động chi tiết thuộc đúng đơn OPEN. Xóa dòng cuối không tự đóng đơn.
- `OrderPricingSnapshot` gom order, dòng chi tiết, liên kết promotion hiện hành và một thời điểm DB. `OrderPricingService` thuần nghiệp vụ tạo `OrderLinePricing` và `OrderSummary`; Controller chỉ trình bày kết quả này. Không sao chép công thức discount trong giao diện.
- `UiTaskRunner` chuyển JDBC khỏi JavaFX Application Thread; kết quả thành công/lỗi được đưa lại JavaFX thread trước khi cập nhật view. POS dùng request sequence và order ID để bỏ qua kết quả cũ khi người dùng chuyển bàn.
- API đọc pricing snapshot hiện mở connection riêng và không khóa order. Ngày 7 phải bổ sung đường đọc trong cùng transaction thanh toán: khóa/kiểm tra order, đọc lại dòng và khuyến mại tại thời điểm đó, tính lại bằng `OrderPricingService`, chống invoice trùng và commit trạng thái order/invoice cùng nhau. Không lấy tổng dự kiến từ UI làm nguồn ghi.
- Schema hiện lưu tổng `discount_amount` trên invoice nhưng `order_details` không lưu promotion ID/phần trăm snapshot theo dòng. Nếu hóa đơn PDF cần lịch sử khuyến mại từng món, phải quyết định yêu cầu lưu lịch sử ở Ngày 7; không sửa schema trong Ngày 6.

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

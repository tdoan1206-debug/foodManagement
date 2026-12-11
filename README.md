# Food Management Desktop

Ứng dụng desktop quản lý cửa hàng đồ ăn trên Windows, phát triển bằng Java 21, JavaFX, Maven, JDBC và MySQL 8. Giao diện và tài liệu sử dụng tiếng Việt; kiến trúc MVC kết hợp Service và DAO.

## Trạng thái

Ngày 4 đã hoàn thành **PASS**: quản lý danh mục và món ăn thao tác trực tiếp trên MySQL. Ngày 3 cung cấp đăng nhập BCrypt, session, phân quyền ADMIN/STAFF và quản lý tài khoản. Xem [PROGRESS.md](PROGRESS.md) để biết kết quả kiểm thử, dữ liệu và phạm vi review; các cảnh báo kỹ thuật cùng hạng mục tinh chỉnh UI/UX được hoãn ghi trong [docs/ui-backlog.md](docs/ui-backlog.md).

Trợ lý AI gợi ý món ăn đã được bổ sung vào phạm vi đồ án và dự kiến triển khai trong Ngày 9. **AI chưa được triển khai và hiện chưa có chatbot hoạt động.** Nhà cung cấp/model API sẽ được chọn khi bước vào ngày đó.

## Ngày 4 — Quản lý danh mục và món ăn

- ADMIN có thể xem, tìm kiếm, lọc, thêm, sửa, kích hoạt/ngừng sử dụng danh mục; quản lý món ăn, trạng thái bán, giá, danh mục, đường dẫn ảnh và khuyến mại. Quyền được kiểm tra trong service; STAFF không được gọi nghiệp vụ quản lý này.
- Không thể ngừng sử dụng danh mục còn món đang bán. Món cần được ngừng bán hoặc chuyển danh mục trước; thao tác danh mục không tự đổi trạng thái món. Xóa cứng danh mục chỉ được phép khi không có món nào tham chiếu.
- Món thuộc danh mục ngừng hoạt động không thể được tạo hoặc chuyển sang trạng thái đang bán. Món đã có chi tiết đơn hàng không thể bị xóa; dùng trạng thái ngừng bán để giữ lịch sử. Khuyến mại mới chỉ được gán khi đang áp dụng được.
- Backend theo MVC + Service + DAO: `CategoryService`/`FoodService` xử lý quyền và quy tắc; repository/DAO thực hiện JDBC, truy vấn và transaction. Giao diện dùng controller JavaFX, FXML và CSS hiện có theo Warm Bistro Desktop.
- Kiểm thử cuối: `mvn -o clean test` đạt 39 test (25 thành công, 14 integration test bị bỏ qua theo cấu hình mặc định); bật integration đạt 39/39 (0 thất bại, lỗi hoặc bỏ qua). Người dùng đã tự khởi chạy ứng dụng và xác nhận thủ công luồng quản lý danh mục, món ăn và giới hạn quyền STAFF.
- Sau kiểm thử, database giữ baseline 9 bảng, 5 danh mục, 24 món, 31 đơn, 31 chi tiết đơn, 30 hóa đơn và 4 tài khoản; fixture đã được dọn. Lịch sử đơn/hóa đơn được giữ nguyên.
- Hạng mục polish toàn diện, kiểm thử chuột/bàn phím xuyên màn hình và kiểm tra DPI 125% vẫn theo backlog cuối dự án. Ngày tiếp theo theo [PLAN.md](PLAN.md) là quản lý bàn và trạng thái phục vụ.

CRUD quản lý khuyến mại được chốt triển khai ở đầu Ngày 6; chức năng này hiện **CHƯA TRIỂN KHAI**.

## Yêu cầu môi trường

- Windows 10/11 64-bit
- JDK 21
- Apache Maven 3.9 trở lên
- MySQL Server 8.0

Java 21, JavaFX 21.0.6, Maven 3.9.12 và MySQL 8 đã được xác nhận trên máy phát triển. Nếu Maven chưa có trong PATH, có thể chạy Maven goal trong IntelliJ IDEA hoặc dùng Maven 3.9.12 tại cache cục bộ.

## Chạy bằng Maven

Mở PowerShell tại thư mục dự án và chạy:

```powershell
mvn -o javafx:run
```

Máy phát triển đã cấu hình Maven 3.9.12 trong PATH cấp User; mở PowerShell mới để nhận PATH cập nhật. Cần cấu hình MySQL cục bộ trong `database.properties` trước khi chạy.

Hoặc dùng IntelliJ IDEA: mở thư mục chứa `pom.xml` dưới dạng Maven project, chọn JDK 21, sau đó chạy goal `javafx:run`.

## Cấu hình và khởi tạo MySQL

1. Cài và khởi chạy MySQL Server 8.0 trên máy Windows. Tạo một tài khoản MySQL cục bộ có quyền tạo/sử dụng database `food_management`; không dùng tài khoản/mật khẩu production.
2. Trong PowerShell tại thư mục dự án, sao chép file mẫu:

   ```powershell
   Copy-Item src/main/resources/database.properties.example database.properties
   ```

3. Mở `database.properties` bằng editor cục bộ và điền `db.url`, `db.username`, `db.password`. File này bị `.gitignore` loại khỏi Git. Không gửi mật khẩu trong chat hoặc commit file này.
4. Mở MySQL Workbench hoặc MySQL Command Line Client và chạy `database/schema.sql`, sau đó chạy `database/seed.sql`. `schema.sql` dùng `CREATE DATABASE IF NOT EXISTS`, không xóa database. Seed dùng ID mẫu cố định, có thể chạy lại mà không tạo thêm bản ghi hoặc ghi đè các dòng trùng.

URL mặc định: `jdbc:mysql://localhost:3306/food_management?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Ho_Chi_Minh`. Có thể thay bằng URL phù hợp với cổng máy của bạn.

Tài khoản trình diễn: `admin`, `nhanvien1`, `nhanvien2`, `nhanvien3`; mật khẩu demo chung là `Demo@123`. Đây là tài khoản giả lập được seed bằng BCrypt, không dùng cho hệ thống thật.

## Kiểm thử JDBC

Chạy kiểm thử mặc định bằng Maven offline:

```powershell
mvn -o clean test
```

Test JDBC/MySQL và JavaFX integration mặc định bị skip. Sau khi cấu hình database cục bộ, chạy toàn bộ test tích hợp bằng:

```powershell
mvn -o '-Dfoodmanagement.integrationTest=true' test
```

Unit test kiểm tra cấu hình, BCrypt, session, xác thực và quy tắc service. Integration test dùng MySQL và JavaFX; chúng kiểm tra tài khoản với fixture `testday3_`, danh mục/món/khuyến mại với tiền tố `testday4`, và fixture giao diện `testday4ui_`. Test dọn chính xác fixture đã tạo kể cả khi có lỗi, không dùng dữ liệu demo làm mục tiêu xóa/cập nhật. MySQL chạy cục bộ có thể cần cho phép truy cập ngoài sandbox.

## Đăng nhập và tài khoản

- Tài khoản demo: `admin`, `nhanvien1`, `nhanvien2`, `nhanvien3`; mật khẩu demo là `Demo@123`.
- ADMIN được tìm kiếm, lọc, thêm, sửa, đặt lại mật khẩu và kích hoạt/vô hiệu hóa tài khoản. STAFF không thể truy cập nghiệp vụ này; service kiểm tra quyền dù giao diện ẩn mục điều hướng.
- ADMIN và STAFF tự đổi mật khẩu bằng cách xác minh mật khẩu hiện tại. Mật khẩu mới được lưu bằng BCrypt, tối thiểu 8 Unicode code point và tối đa 72 byte UTF-8.
- Hệ thống không cho vô hiệu hóa tài khoản đang đăng nhập, thay đổi vai trò của chính mình hoặc bỏ quản trị viên hoạt động cuối cùng. Ưu tiên vô hiệu hóa thay vì xóa tài khoản.
- Session chỉ giữ ID, username, tên hiển thị và vai trò; không giữ mật khẩu hay hash. Service xóa session cũ khi phát hiện tài khoản không còn hoạt động hoặc vai trò đã thay đổi.

## Giao diện và thiết kế

- Màn hình JavaFX/FXML nằm trong `src/main/resources/fxml/`; stylesheet dùng chung ở `src/main/resources/css/app.css`.
- Đăng nhập và truy vấn tài khoản chạy nền, không chặn JavaFX Application Thread.
- Quy ước màu sắc, chữ, khoảng cách, thành phần và trạng thái focus được ghi trong [docs/ui-guidelines.md](docs/ui-guidelines.md).
- Khung chính chỉ bật màn hình đã có; không hiển thị dashboard hoặc số liệu giả.

## Tài liệu

- [Kế hoạch 11 ngày](PLAN.md)
- [Tiến độ](PROGRESS.md)
- [Yêu cầu](docs/requirements.md)
- [Kiến trúc](docs/architecture.md)
- [Use Case](docs/usecase.md)
- [ERD sơ bộ](docs/erd.md)
- [UI/UX backlog](docs/ui-backlog.md)

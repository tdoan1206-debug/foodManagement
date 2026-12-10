# Food Management Desktop

Ứng dụng desktop quản lý cửa hàng đồ ăn trên Windows, phát triển bằng Java 21, JavaFX, Maven, JDBC và MySQL 8. Giao diện và tài liệu sử dụng tiếng Việt; kiến trúc MVC kết hợp Service và DAO.

## Trạng thái

Ngày 3 đã được nghiệm thu **PASS WITH WARNINGS**: ứng dụng hỗ trợ đăng nhập/đăng xuất BCrypt, session, phân quyền ADMIN/STAFF, tự đổi mật khẩu và quản lý tài khoản trên MySQL. Giao diện gồm màn hình đăng nhập, khung điều hướng và màn hình quản lý tài khoản. Các module nghiệp vụ tiếp theo thực hiện theo [PLAN.md](PLAN.md); không có chức năng Ngày 4 trong bản này. Xem [PROGRESS.md](PROGRESS.md) và [docs/ui-backlog.md](docs/ui-backlog.md) để biết các cảnh báo và hạng mục UI được hoãn.

## Yêu cầu môi trường

- Windows 10/11 64-bit
- JDK 21
- Apache Maven 3.9 trở lên
- MySQL Server 8.0

Java 21, JavaFX 21.0.6, Maven 3.9.12 và MySQL 8 đã được xác nhận trên máy phát triển. Nếu Maven chưa có trong PATH, có thể chạy Maven goal trong IntelliJ IDEA hoặc dùng Maven 3.9.12 tại cache cục bộ.

## Chạy bằng Maven

Mở PowerShell tại thư mục dự án và chạy:

```powershell
mvn clean javafx:run
```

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

Chạy unit test không cần MySQL bằng Maven offline:

```powershell
mvn -o test
```

Test JDBC/MySQL và JavaFX integration mặc định bị skip. Sau khi cấu hình database cục bộ, chạy toàn bộ test tích hợp bằng:

```powershell
mvn -o '-Dfoodmanagement.integrationTest=true' test
```

Unit test kiểm tra cấu hình, BCrypt, session, xác thực và chính sách tài khoản bằng repository giả lập. Integration test đăng nhập bằng tài khoản demo, tạo tài khoản kiểm thử ngẫu nhiên có tiền tố `testday3_`, kiểm tra đổi/đặt lại mật khẩu và khóa/mở tài khoản, rồi xóa đúng tài khoản kiểm thử đó. Test không thay đổi bốn tài khoản demo. MySQL chạy cục bộ có thể cần cho phép truy cập ngoài sandbox.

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

- [Kế hoạch 10 ngày](PLAN.md)
- [Tiến độ](PROGRESS.md)
- [Yêu cầu](docs/requirements.md)
- [Kiến trúc](docs/architecture.md)
- [Use Case](docs/usecase.md)
- [ERD sơ bộ](docs/erd.md)

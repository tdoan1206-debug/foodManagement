# Food Management Desktop

Ứng dụng desktop quản lý cửa hàng đồ ăn trên Windows, phát triển bằng Java 21, JavaFX, Maven, JDBC và MySQL 8. Giao diện và tài liệu sử dụng tiếng Việt; kiến trúc MVC kết hợp Service và DAO.

## Trạng thái

Ngày 2 xây dựng nền tảng schema, seed demo, cấu hình JDBC và DAO đọc cơ sở dữ liệu. Giao diện JavaFX hiện vẫn là màn hình kiểm tra khởi động; các luồng nghiệp vụ UI chưa được triển khai. Xem [PROGRESS.md](PROGRESS.md).

## Yêu cầu môi trường

- Windows 10/11 64-bit
- JDK 21
- Apache Maven 3.9 trở lên
- MySQL Server 8.0 (sẽ được dùng từ giai đoạn tích hợp cơ sở dữ liệu)

Java 21 đã được xác nhận trên máy hiện tại. Maven có trong cache của máy phát triển nhưng chưa có trong PATH; có thể mở project bằng IntelliJ IDEA hoặc cài Maven theo hướng dẫn chính thức mà không cần chỉnh sửa mã nguồn.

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

Các bài test cấu hình chạy bình thường bằng `mvn test`. Test tích hợp MySQL mặc định bị skip; sau khi cấu hình DB, chạy:

```powershell
mvn -Dfoodmanagement.integrationTest=true test
```

Test tích hợp sẽ truy vấn phiên bản/schema và danh mục thông qua DAO. Nó không tạo, sửa hay xóa dữ liệu.

## Tài liệu

- [Kế hoạch 10 ngày](PLAN.md)
- [Tiến độ](PROGRESS.md)
- [Yêu cầu](docs/requirements.md)
- [Kiến trúc](docs/architecture.md)
- [Use Case](docs/usecase.md)
- [ERD sơ bộ](docs/erd.md)

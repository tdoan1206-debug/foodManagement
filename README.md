# Food Management Desktop

Ứng dụng desktop quản lý cửa hàng đồ ăn trên Windows, phát triển bằng Java 21, JavaFX, Maven, JDBC và MySQL 8. Giao diện và tài liệu sử dụng tiếng Việt; kiến trúc dự kiến MVC kết hợp Service và DAO.

## Trạng thái

Ngày 1 mới khởi tạo bộ khung. Cửa sổ JavaFX hiện chỉ là màn hình kiểm tra khởi động; các nghiệp vụ và lưu trữ MySQL chưa được triển khai. Xem [PROGRESS.md](PROGRESS.md).

## Yêu cầu môi trường

- Windows 10/11 64-bit
- JDK 21
- Apache Maven 3.9 trở lên
- MySQL Server 8.0 (sẽ được dùng từ giai đoạn tích hợp cơ sở dữ liệu)

Java 21 đã được xác nhận trên máy hiện tại. Maven chưa có trong PATH.

## Chạy bằng Maven

Mở PowerShell tại thư mục dự án và chạy:

```powershell
mvn clean javafx:run
```

Hoặc dùng IntelliJ IDEA: mở thư mục chứa `pom.xml` dưới dạng Maven project, chọn JDK 21, sau đó chạy goal `javafx:run`.

## Cấu hình cơ sở dữ liệu

Chưa cần cấu hình DB cho màn hình khởi động ngày 1. Khi tích hợp JDBC, sao chép `src/main/resources/database.properties.example` thành `database.properties` và điền thông tin MySQL cục bộ. File cấu hình thật được `.gitignore` loại khỏi Git; không chia sẻ mật khẩu qua chat.

## Tài liệu

- [Kế hoạch 10 ngày](PLAN.md)
- [Tiến độ](PROGRESS.md)
- [Yêu cầu](docs/requirements.md)
- [Kiến trúc](docs/architecture.md)
- [Use Case](docs/usecase.md)
- [ERD sơ bộ](docs/erd.md)

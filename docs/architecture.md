# Kiến trúc hệ thống

## Tổng quan

Ứng dụng desktop JavaFX theo MVC, bổ sung Service và DAO. Luồng phụ thuộc: View (FXML/CSS) → Controller → Service → DAO → JDBC/MySQL. Model chứa dữ liệu và kiểu miền; Config cung cấp kết nối; Security xử lý BCrypt và vai trò; Util chứa định dạng tiền/ngày và xuất PDF.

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

## Thay đổi kiến trúc

Không thay đổi công nghệ so với yêu cầu tổng thể. JavaFX plugin Maven quản lý khởi chạy; ứng dụng chưa khai báo `module-info.java` ở giai đoạn khung để giảm rào cản plugin/module path, có thể bổ sung khi cần đóng gói.

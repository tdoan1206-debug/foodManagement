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
- Công việc I/O chạy nền bằng JavaFX Task/Service để giữ UI phản hồi.
- Cấu hình DB lấy từ file local hoặc biến môi trường; không đóng gói mật khẩu vào mã nguồn.

## Khởi tạo ngày 1

`Main` hiện dựng một Stage JavaFX tối thiểu để xác minh môi trường. Chưa có FXML/controller/service/DAO cho nghiệp vụ; không coi màn hình này là chức năng quản lý.

## Thay đổi kiến trúc

Không thay đổi công nghệ so với yêu cầu tổng thể. JavaFX plugin Maven quản lý khởi chạy; ứng dụng chưa khai báo `module-info.java` ở giai đoạn khung để giảm rào cản plugin/module path, có thể bổ sung khi cần đóng gói.

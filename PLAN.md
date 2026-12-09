# Kế hoạch triển khai trong 10 ngày

Kế hoạch phân kỳ để mỗi giai đoạn có đầu ra rõ ràng. Chỉ thực hiện ngày được người dùng yêu cầu; các ngày sau chưa triển khai.

| Ngày | Phạm vi | Đầu ra dự kiến |
|---|---|---|
| 1 | Khởi tạo, phân tích yêu cầu, kiến trúc và ERD sơ bộ | Maven/JavaFX khởi động, Git, tài liệu nền |
| 2 | MySQL schema/seed, cấu hình JDBC, kết nối và DAO nền | CSDL có ràng buộc, kiểm thử kết nối |
| 3 | Đăng nhập, BCrypt, phân quyền, quản lý tài khoản | Luồng xác thực và quản trị nhân viên |
| 4 | Danh mục và quản lý món ăn | CRUD có kiểm tra dữ liệu, trạng thái, ảnh/khuyến mại |
| 5 | Quản lý bàn và trạng thái phục vụ | CRUD bàn và ràng buộc đơn đang mở |
| 6 | Bán hàng và chi tiết đơn | Tạo/mở đơn, thêm món, sửa số lượng và ghi chú |
| 7 | Thanh toán và hóa đơn | Transaction thanh toán, chống trùng, PDF/in |
| 8 | Dashboard, lịch sử hóa đơn, thống kê | Truy vấn doanh thu và biểu đồ |
| 9 | Hoàn thiện UI/UX, kiểm thử tích hợp và xử lý lỗi | Ứng dụng ổn định, báo cáo kiểm thử |
| 10 | Đóng gói Windows, hướng dẫn và bàn giao | jpackage, README cuối, nghiệm thu |

## Nguyên tắc

- Giữ Java 21, JavaFX, Maven, JDBC và MySQL 8; MVC kết hợp Service/DAO.
- Không dùng Swing, SQL Server, Spring Boot hay giao diện web.
- Không đưa bí mật hoặc tài liệu gốc có thông tin cá nhân lên Git.
- Cập nhật `PROGRESS.md` sau mỗi ngày; chỉ đánh dấu đã kiểm thử khi có kết quả thực tế.

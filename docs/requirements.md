# Phân tích yêu cầu

## Nguồn

- `REQUIREMENTS.md`: yêu cầu tổng thể, công nghệ bắt buộc, phạm vi chức năng và quy tắc an toàn dữ liệu.
- `Nhóm13_Phát triển phần mềm ứng dụng.docx`: báo cáo môn học về phần mềm quản lý cửa hàng đồ ăn. Báo cáo nêu đăng nhập admin, quản lý bàn, món, chọn món/bán hàng, thanh toán, thống kê hóa đơn và xuất PDF. Mô hình cũ đề cập Java và SQL Server; dự án này tuân theo yêu cầu tổng thể mới là Java 21, JavaFX và MySQL 8.

## Vai trò và phân quyền

- Admin: quản lý nhân viên, bàn, danh mục, món ăn; xem dashboard, hóa đơn và thống kê.
- Nhân viên: thao tác bán hàng và thanh toán theo quyền được cấp; xem các dữ liệu cần cho ca làm.
- Xác thực bằng tài khoản đang hoạt động, mật khẩu BCrypt; mọi quyền nhạy cảm phải được kiểm tra trong service.

## Nghiệp vụ chính

1. Một bàn có không hoặc một đơn hàng đang phục vụ.
2. Đơn hàng chứa các dòng món với số lượng, ghi chú và giá tại thời điểm gọi món.
3. Khi thanh toán, hệ thống xác thực số tiền/giảm giá, ghi nhận phương thức, tạo hóa đơn và đóng đơn trong một transaction.
4. Đơn đã thanh toán là lịch sử bất biến; món/bàn được ngừng kinh doanh thay vì xóa khi có tham chiếu lịch sử.
5. Doanh thu chỉ tính hóa đơn đã thanh toán; thời gian hiển thị và báo cáo dùng Asia/Ho_Chi_Minh.
6. Trợ lý AI tiếng Việt được bổ sung vào phạm vi theo quyết định của người dùng, dự kiến ở Ngày 9; hiện **chưa triển khai**. Chatbot chỉ đề xuất từ thực đơn hợp lệ và không ghi món nếu người dùng chưa xác nhận.

## Yêu cầu phi chức năng

- Desktop JavaFX, giao diện tiếng Việt, đổi kích thước cửa sổ, truy vấn không chặn UI thread.
- JDBC PreparedStatement, giao dịch cho nghiệp vụ liên quan nhiều bảng, utf8mb4 và DECIMAL cho tiền.
- Không commit bí mật, dữ liệu khách hàng hoặc báo cáo DOCX có thông tin cá nhân.
- Lỗi DB phải được trình bày rõ ràng, không làm mất dữ liệu chưa lưu.

## Phạm vi Ngày 1

Phân tích tài liệu, khởi tạo Maven/JavaFX, tài liệu nền và kiểm tra khả năng build/khởi chạy. Không triển khai nghiệp vụ ngày sau trong giai đoạn này.

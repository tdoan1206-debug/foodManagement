# Hướng dẫn bảo vệ FoodManagement (5–7 phút)

## 1. Mở đầu — 30 giây

“FoodManagement là ứng dụng desktop JavaFX hỗ trợ cửa hàng đồ ăn quản lý món, bàn, gọi món, thanh toán mô phỏng và báo cáo. Mục tiêu là xây dựng một hệ thống demo có phân quyền rõ ràng và flow bán hàng hoàn chỉnh.”

## 2. Bài toán và mục tiêu — 45 giây

Nêu vấn đề: quản lý thủ công khó theo dõi món, bàn, đơn và doanh thu. Dự án tập trung vào một ứng dụng desktop dễ trình diễn, có dữ liệu demo, CRUD, POS, hóa đơn PDF và dashboard.

## 3. Công nghệ và thiết kế — 45 giây

Giới thiệu Java 21, JavaFX, Maven, MySQL/JDBC, MVC + Service + DAO, PDFBox và Gemini API tùy chọn. Database gồm roles/users, bàn, danh mục, món, khuyến mại, orders, order details và invoices. Ảnh người dùng lưu local ngoài thư mục cài đặt.

## 4. Demo chính — 2–3 phút

1. Đăng nhập `admin` / `Demo@123`.
2. Giới thiệu Dashboard và thống kê.
3. Mở danh mục/món ăn, cho thấy thumbnail và FileChooser.
4. Mở Bàn phục vụ, chọn bàn.
5. Vào POS, tìm/lọc món, thêm món, đổi số lượng và ghi chú.
6. Áp dụng khuyến mại, thanh toán tiền mặt hoặc chuyển khoản mô phỏng.
7. Xem lịch sử và xuất PDF tiếng Việt.
8. Mở Trợ lý AI, nhấn mạnh người dùng phải kiểm tra và xác nhận gợi ý.

## 5. Phân quyền — 45 giây

Đăng xuất và đăng nhập `nhanvien1` / `Demo@123`. STAFF dùng bàn, POS, thanh toán, lịch sử và AI; không quản lý tài khoản, danh mục, món, khuyến mại hoặc CRUD bàn. Giải thích rằng quyền được kiểm tra ở service, không chỉ ẩn nút UI.

## 6. Kiểm thử và đóng gói — 30 giây

Nêu `mvn -o clean test`: 302 test, 0 lỗi, 91 skipped do integration phụ thuộc MySQL test. Application image dùng bundled runtime tại AppData, không chứa secrets. Chưa có installer WiX.

## 7. Hạn chế và hướng phát triển — 30 giây

Thanh toán chuyển khoản và PDF chỉ mô phỏng; Gemini cần API/Internet; chưa có đa chi nhánh; một số license ảnh demo chưa xác minh; có thể bổ sung installer, test trên máy sạch và quản lý license ảnh.

## 8. Câu hỏi giáo viên có thể hỏi

### Vì sao dùng Service và DAO?

DAO phụ trách JDBC và truy vấn; Service giữ validation, transaction boundary và phân quyền; controller chỉ điều phối UI.

### Làm sao tránh STAFF gọi API quản trị?

Service kiểm tra `RoleCode.ADMIN` trước các thao tác ghi; UI chỉ là lớp hỗ trợ, không phải lớp bảo mật duy nhất.

### Thanh toán chuyển khoản có thật không?

Không. Đây là `TRANSFER_SIMULATED`, chỉ ghi nhận trạng thái trong database, không gọi ngân hàng.

### PDF có phải hóa đơn điện tử không?

Không. PDF là bản trình diễn dùng PDFBox, không có giá trị pháp lý.

### AI có tự thêm món hoặc tự thanh toán không?

Không. AI chỉ gợi ý; Java xác minh món/giá/số lượng và người dùng phải xác nhận trước khi ghi POS.

### Ảnh được lưu ở đâu?

Ảnh resource đi cùng ứng dụng; ảnh người dùng chọn lưu tại `%USERPROFILE%\.foodmanagement\images`, còn database chỉ lưu đường dẫn tương đối.

### Vì sao có test skipped?

Integration test cần MySQL test riêng và một số UI integration cần môi trường phù hợp. Không dùng database chính để giả lập kết quả.

### Có installer không?

Hiện có application image chạy độc lập bằng bundled runtime; installer EXE chưa tạo vì thiếu WiX.

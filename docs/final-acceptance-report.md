# Báo cáo nghiệm thu cuối FoodManagement

## 1. Tổng quan

FoodManagement là ứng dụng JavaFX Desktop quản lý cửa hàng đồ ăn, phục vụ bài tập và trình diễn với giáo viên. Dự án dùng kiến trúc MVC kết hợp controller JavaFX, service và DAO/repository JDBC.

## 2. Công nghệ và kiến trúc

- Java 21, JavaFX 21.0.6, Maven 3.9.12.
- MySQL 8, JDBC, BCrypt.
- Apache PDFBox 3.0.8 cho PDF tiếng Việt.
- Gson và Gemini API tùy chọn cho trợ lý AI.
- Tài nguyên FXML, CSS, fonts Noto Sans và ảnh local được đóng gói trong JAR.
- Ảnh người dùng lưu ngoài thư mục cài đặt tại `%USERPROFILE%\.foodmanagement\images`, database lưu đường dẫn tương đối.

## 3. Chức năng

Đã triển khai: đăng nhập, phân quyền, tài khoản, danh mục, món ăn, bàn, khuyến mại, POS, gọi món, thanh toán tiền mặt/chuyển khoản mô phỏng, PDF, lịch sử hóa đơn, thống kê, Dashboard, AI assistant và quản lý ảnh.

ADMIN quản trị tài khoản, danh mục, món, khuyến mại và CRUD bàn. ADMIN/STAFF dùng Dashboard phù hợp vai trò, POS, thanh toán, lịch sử và AI. Service vẫn kiểm tra quyền dù giao diện ẩn thao tác không được phép.

## 4. Database và demo data

`schema.sql` có 9 bảng InnoDB, PK/FK, unique/check/index và ràng buộc tối đa một đơn OPEN mỗi bàn. Seed có 1 ADMIN, 3 STAFF, 12 bàn, 5 danh mục, 24 món, 2 khuyến mại, 31 đơn, 31 chi tiết và 30 hóa đơn. Mật khẩu demo là `Demo@123` dưới dạng BCrypt.

Database mới chạy `schema.sql` rồi `seed.sql`. Database hiện tại không được chạy lại seed/reset; V1 chỉ dành cho database cũ thiếu `categories.image_path` và cần backup/phê duyệt.

## 5. Kiểm thử

Lượt cuối `mvn -o clean test`: 302 test, 0 failure/error, 91 skipped, BUILD SUCCESS. Các test skipped là integration/UI phụ thuộc cấu hình hoặc MySQL test. `DashboardUiTest` lượt cuối đạt 6/6; trước đó từng có một lần lỗi không ổn định nhưng đã chạy riêng và chạy full lại thành công.

MySQL test chưa được nghiệm thu trong lượt cuối; không giả lập PASS và không dùng database chính. Gemini test dùng fake/local logic, không gọi Gemini thật.

## 6. Đóng gói Windows

Application image nằm tại:

`C:\Users\vuman\AppData\Local\FoodManagementBuild\FoodManagement`

Image có `FoodManagement.exe`, bundled runtime, JavaFX module path, JAR/dependencies, FXML, CSS, fonts và images. Cấu hình database nằm ngoài package tại `%USERPROFILE%\.foodmanagement\database.properties`. Image không chứa database credentials hoặc API key.

Launcher đã chạy được sau khi thêm `foodmanagement.config`, `--module-path` và `--add-modules`. Tuy nhiên chưa thực hiện đầy đủ checklist UI thủ công từ EXE; MySQL/credentials và môi trường demo cần được xác nhận trước buổi trình bày.

Chưa có installer EXE vì máy chưa có WiX. Application image có thể dùng làm bản chạy độc lập.

## 7. Hình ảnh và license

Ảnh resource được ghi tại [image-sources.md](image-sources.md). Một số ảnh có CC BY/CC BY-SA với yêu cầu attribution; nhiều ảnh demo có trạng thái `UNVERIFIED`. Không tuyên bố sở hữu ảnh và không nên đưa ảnh `UNVERIFIED` vào GitHub công khai.

Food ID 10 chưa có ảnh đã xác minh; Food ID 12 chưa được xử lý theo phạm vi trước đó. Các ảnh đã tích hợp có fallback khi thiếu/hỏng.

## 8. Giới hạn

- Chuyển khoản là mô phỏng, không kết nối ngân hàng/POS thật.
- PDF không phải hóa đơn điện tử có giá trị pháp lý.
- Chưa có đồng bộ đa chi nhánh.
- Gemini cần API key và Internet; local fallback không phải AI offline.
- Metadata thành phần/dị ứng chưa đủ tin cậy.
- Integration test cần database `food_management_test` riêng.
- Chưa có WiX installer và chưa có nghiệm thu đầy đủ trên máy đích khác.

## 9. Chạy ứng dụng

Xem [installation.md](installation.md), [user-guide.md](user-guide.md) và [demo-script.md](demo-script.md). Tài khoản nhanh: `admin` hoặc `nhanvien1`, mật khẩu `Demo@123`.

## 10. Kết luận

**PASS WITH WARNINGS.** Mã nguồn, tài liệu, test suite và application image sẵn sàng cho review/bảo vệ. Cần ghi rõ trong buổi bàn giao rằng integration MySQL, checklist UI thủ công từ EXE và installer WiX chưa được nghiệm thu đầy đủ.

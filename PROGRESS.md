# Tiến độ dự án

## Ngày 1 — Khởi tạo dự án và phân tích thiết kế

### Đã hoàn thành

- Xác nhận thư mục gốc là `D:\FoodManagement`; đã đọc `REQUIREMENTS.md` và báo cáo gốc.
- Phân tích sơ bộ chức năng, kiến trúc MVC + Service/DAO và mô hình dữ liệu trong `docs/`.
- Xác nhận Git 2.53.0 và Java/Javac 21.0.9; khởi tạo repository nhánh `main`, cấu hình remote `origin`.
- Tạo `pom.xml`, lớp khởi động JavaFX, `.gitignore`, cấu hình MySQL mẫu và tài liệu khởi đầu.
- Đưa file DOCX báo cáo gốc vào `.gitignore` trước khi stage.

### Kiểm thử / môi trường

- Đã xác nhận Java 21 bằng đường dẫn JDK cài sẵn.
- Maven 3.9.12 có trong cache Maven Wrapper của máy (không có lệnh `mvn` trong PATH).
- Ban đầu lệnh ngoài sandbox bị DNS chặn; sau khi được phép chạy Maven ngoài sandbox, dependency/plugin đã tải được vào cache `.m2/` cục bộ của dự án.
- Build `mvn -Dmaven.repo.local=D:/FoodManagement/.m2/repository clean compile`: BUILD SUCCESS, biên dịch 1 source file với Java release 21.
- Chạy `org.openjfx:javafx-maven-plugin:0.0.8:run`: cửa sổ JavaFX mở thành công, tiến trình có tiêu đề `Food Management | Quản lý cửa hàng đồ ăn`; đã đóng phiên chạy thử.
- MySQL Server 8.0 có thư mục cài đặt; chưa xác nhận trạng thái dịch vụ hay kết nối do quyền truy cập Service Control Manager bị từ chối.
- GitHub remote đã truy cập được ngoài sandbox; `git ls-remote origin HEAD` không trả ref, xác nhận remote chưa có commit branch mặc định.
- Ban đầu `git add` bị Windows từ chối tạo `.git/index.lock`; không có tiến trình Git hoạt động và hiện không có lock tồn dư. Sẽ thử stage lại.
- Báo cáo DOCX, cache `.m2/` và cấu hình `database.properties` được xác nhận ignore.
- Đã stage danh sách file ngày 1 sau khi được cấp quyền ghi Git index ngoài sandbox; danh sách gồm 12 file, không chứa báo cáo gốc, cache build hoặc cấu hình bí mật.
- `git diff --cached --check` chỉ báo dòng trống cuối trong `REQUIREMENTS.md` do người dùng cung cấp; giữ nguyên tài liệu đầu vào.

### Chưa hoàn thành

- Xác nhận MySQL đang chạy và kết nối thực tế.
- Tạo commit ngày 1 và push; đây là các thao tác đang hoàn tất sau build thành công.

### Chưa triển khai (ngoài phạm vi ngày 1)

- Schema/seed SQL, DAO/service nghiệp vụ, đăng nhập, bán hàng, thanh toán, PDF, thống kê và các chức năng khác.

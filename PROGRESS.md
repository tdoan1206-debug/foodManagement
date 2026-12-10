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
## Ngày 2 — MySQL, schema, JDBC và model nền

**Trạng thái nghiệm thu: PASS WITH WARNINGS — Ngày 2 hoàn thành.**

### Đã triển khai

- Tạo `database/schema.sql` với 9 bảng InnoDB/utf8mb4, khóa ngoại RESTRICT, CHECK, UNIQUE và index.
- Tạo `database/seed.sql`: 1 admin, 3 nhân viên demo, 12 bàn, 5 danh mục, 24 món, 2 khuyến mại, 30 hóa đơn đã thanh toán, 30 đơn lịch sử và 1 đơn đang mở. Seed dùng ID cố định, xử lý trùng theo kiểu no-op để chạy lại không thêm trùng hoặc ghi đè.
- Thêm `DatabaseConfig` và `DatabaseConnection`; cấu hình local tại `database.properties` ngoài mã nguồn, có thông báo lỗi không chứa mật khẩu.
- Thêm model cho role, user, bàn, category, promotion, food, order, chi tiết đơn và invoice; tiền dùng `BigDecimal`.
- Thêm `DatabaseHealthDao` và `CategoryDao`, dùng `PreparedStatement`/try-with-resources.
- Thêm unit test cấu hình và xác nhận BCrypt cho các tài khoản mẫu; thêm kiểm thử JDBC/DAO có bật tường minh.
- Cập nhật README hướng dẫn DB và tài liệu ERD; không sửa `REQUIREMENTS.md` hay `PLAN.md`.

### Kiểm thử Ngày 2

- **PASS** — Maven `clean compile` bằng JDK 21: BUILD SUCCESS, biên dịch 16 source files.
- **PASS** — `mvn -Dmaven.repo.local=D:/FoodManagement/.m2/repository -Dfoodmanagement.integrationTest=true -o clean test`: 6 test, 0 lỗi, 0 skip.
- **PASS** — 3 test cấu hình JDBC và 1 test hash demo BCrypt.
- **PASS** — Kết nối JDBC thực tế thành công tới MySQL 8.0.44; `DatabaseHealthDao` và `CategoryDao` integration tests đều chạy và qua.
- **PASS** — JavaFX vẫn mở cửa sổ `Food Management | Quản lý cửa hàng đồ ăn` sau thay đổi Ngày 2.
- **PASS** — `schema.sql` và `seed.sql` đã thực thi trên database phát triển; xác nhận 9 bảng, dữ liệu demo tiếng Việt, khóa/ràng buộc và seed lặp không nhân bản/ghi đè.
- **PASS** — Thử nghiệm ràng buộc/rollback giữ nguyên dữ liệu demo; JavaFX mở cửa sổ khởi động bình thường.
- **Cảnh báo không chặn nghiệm thu** — Một truy vấn MySQL CLI bổ sung dùng PowerShell truyền host không đúng và không chạy. Kết nối JDBC, schema/seed, test ràng buộc và DAO đã được xác minh độc lập nên cảnh báo này không ảnh hưởng kết quả nghiệm thu.
- Lần chạy test đầu tiên phát hiện regex trong test BCrypt chưa khớp cấu trúc INSERT; đã sửa test và chạy lại thành công.

### Điều kiện và bước tiếp theo

- Ngày 2 đã nghiệm thu hoàn tất; bước tiếp theo là bắt đầu Ngày 3 sau khi người dùng xác nhận phiên làm việc mới.
- Mục tiêu Ngày 3 theo `PLAN.md`: đăng nhập, đăng xuất, BCrypt và phân quyền/tài khoản.
- Đã hoàn tất commit và push Ngày 2; các chỉnh sửa có trước của người dùng trong tài liệu được bảo toàn ngoài commit.

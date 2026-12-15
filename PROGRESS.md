# Tiến độ dự án

## Ngày 8 — Prompt 4 — Nghiệm thu cuối

**Hoàn thành, PASS WITH WARNINGS.** Prompt 1, 2.1–2.5, 3 và 3.1 đã hoàn tất. Người dùng xác nhận lịch sử hóa đơn, thống kê, Dashboard ADMIN/STAFF và thao tác đăng xuất, đăng nhập, chuyển tài khoản hoạt động bình thường.

### Lịch sử và thống kê

- ADMIN và STAFF xem lịch sử của mọi hóa đơn PAID, tìm theo mã, lọc ngày và phương thức, phân trang tại database, xem chi tiết và xuất lại PDF. Tên, giá món và tổng lấy dữ liệu đã lưu. Tên bàn và nhân viên dùng nhãn hiện hành theo schema.
- ADMIN xem doanh thu trước giảm, tổng giảm giá, doanh thu thực, số hóa đơn, trung bình hóa đơn, số lượng món, phương thức thanh toán và top món. Biểu đồ nhóm ngày/tháng, khoảng tối đa 366 ngày theo Asia/Ho_Chi_Minh. Doanh thu thực là tổng tiền phải trả đã lưu, không tính tiền khách đưa hoặc tiền thừa. Top món dùng giá snapshot trước giảm giá hóa đơn.
- Dashboard ADMIN hiển thị KPI kinh doanh, doanh thu 7 ngày, top 5 món tháng, trạng thái bàn, đơn OPEN và 5 hóa đơn gần nhất. Dashboard STAFF hiển thị dữ liệu vận hành và lịch sử gần nhất, có điều hướng nhanh và làm mới, không tải doanh thu hoặc top món.

### Review và kiểm thử

- Luồng POS, tiền mặt, chuyển khoản mô phỏng, lịch sử, PDF, thống kê và Dashboard đã được kiểm tra trên database riêng. Kiểm tra quyền ở Service và route, chống thanh toán trùng, rollback và bảo toàn snapshot.
- Đã sửa kết quả phân quyền đến muộn khi đổi phiên qua `SessionManager`, `SalesAccess` và các Service liên quan. `SessionSwitchAccessTest` kiểm tra phiên cũ không thể kết thúc hoặc cấp quyền cho phiên mới. Smoke JavaFX đã đăng nhập, điều hướng và đăng xuất ADMIN/STAFF. Người dùng đã nghiệm thu lại chuyển tài khoản.
- Full suite Prompt 3 đạt **204/204 PASS**, 0 failure, 0 error, 0 skipped. Default suite đạt 122 PASS và 82 skipped. Prompt 4 chỉ cập nhật Markdown, giữ nguyên mã nguồn và cấu hình nên sử dụng kết quả suite đã xác nhận.

| Giai đoạn | Full suite PASS |
| --- | ---: |
| Kết thúc Ngày 7 | 162 |
| Prompt 2.1 | 170 |
| Prompt 2.2 | 176 |
| Prompt 2.3 | 182 |
| Prompt 2.4 | 187 |
| Prompt 2.5 | 200 |
| Prompt 3 | 204 |

Tăng 42 test so với Ngày 7. Integration dùng `food_management_test` với tài khoản giới hạn quyền và guard kiểm tra database. Không dùng tài khoản root cho integration.

### Database và bàn giao

- Baseline được người dùng chấp nhận gồm 9 bảng, 166 dòng, 38 đơn, 42 chi tiết, 36 hóa đơn, 36 PAID, 2 OPEN và doanh thu 2.391.000 VNĐ. INV-1741 và INV-635 tổng 144.000 VNĐ là hai giao dịch nghiệm thu có chủ ý. Nguyên nhân tăng một dòng chi tiết chưa được xác định.
- Fingerprint SHA-256 của 9 bảng khớp giữa Prompt 3, 3.1 và lần kiểm tra trước commit. Không chạy schema/seed hoặc ghi database chính.
- Không còn thư mục audit tạm. Giữ nguyên chỉnh sửa cục bộ của `REQUIREMENTS.md` và loại khỏi commit.
- Cảnh báo còn lại gồm JavaFX unnamed module, API deprecated/unchecked, kiểm tra DPI 125% và bàn phím trong Ngày 10, chưa benchmark thống kê quy mô lớn. Xem [UI backlog](docs/ui-backlog.md) và [báo cáo review](docs/day8-prompt3-review.md).
- Ngày 9–11 giữ nguyên kế hoạch và chưa triển khai. Trợ lý AI chưa được tích hợp.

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

### Trạng thái tại thời điểm kết thúc Ngày 1

- MySQL chưa được xác nhận chạy/kết nối ở thời điểm này do giới hạn quyền của phiên đó; kết nối JDBC thực tế đã được xác minh trong kiểm thử Ngày 2.
- Đã tạo commit `c099a67` (`Day 01 - Project initialization`) trên `main` và push thành công lên `origin/main`.

### Kết quả Git

- Remote `origin`: `https://github.com/tdoan1206-debug/foodManagement.git`.
- `origin/main` đã được xác minh trỏ tới `c099a674cbe643089339e1f5d7798260ff1b14b0`.
- Working tree sạch sau push.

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

## Ngày 3 — Đăng nhập, phân quyền và quản lý tài khoản

**Trạng thái triển khai: HOÀN THÀNH — nghiệm thu PASS WITH WARNINGS ngày 10/12/2026.** Chưa triển khai nghiệp vụ của Ngày 4 trở đi.

### Đã triển khai

- Thêm `UserAccountDao`/`AccountRepository` cho tìm kiếm username, tải vai trò, lọc danh sách, kiểm tra username, tạo/cập nhật hồ sơ, đổi/đặt lại mật khẩu và bật/tắt tài khoản. DAO dùng `PreparedStatement`, try-with-resources và transaction cho thay đổi vai trò/trạng thái.
- Bổ sung BCrypt với cost 10, kiểm tra hash lỗi an toàn, giới hạn đầu vào theo 72 byte UTF-8 và che hash khỏi `UserAccount.toString()`.
- Thêm `AuthenticationService`, `AccountManagementService`, `SessionManager` và `UserSession` không lưu password/hash. ADMIN/STAFF đăng nhập, đăng xuất và tự đổi mật khẩu; quyền quản lý được xác minh ở service.
- Ngăn tài khoản đang đăng nhập tự vô hiệu hóa hoặc tự đổi vai trò; transaction serialize thay đổi ADMIN và giữ ít nhất một ADMIN hoạt động.
- Tạo màn hình login, khung điều hướng, danh sách/lọc tài khoản, form thêm/sửa, đặt lại và tự đổi mật khẩu bằng FXML; JDBC chạy nền.
- Tạo JavaFX CSS dùng chung và `docs/ui-guidelines.md` theo hướng ấm, trung tính, thao tác nghiệp vụ rõ; không có dashboard hay số liệu giả.
- Cải thiện `DatabaseConnection` để giữ exception gốc làm cause, đồng thời giữ thông báo người dùng không chứa thông tin kết nối.
- Cập nhật README, kiến trúc và Use Case; schema/database không thay đổi.

### Kiểm thử Ngày 3

- **PASS** — `mvn -o clean test`: 18 test, 0 lỗi; 4 test tích hợp bị bỏ qua theo cấu hình mặc định.
- **PASS** — Bật `foodmanagement.integrationTest=true` ngoài sandbox: 18 test, 0 lỗi, 0 bỏ qua; gồm JDBC login ADMIN/STAFF, tạo/tìm/sửa tài khoản, kiểm quyền STAFF, đổi/đặt lại mật khẩu, khóa/mở và tải các FXML trên JavaFX.
- Test MySQL chỉ tạo tài khoản ngẫu nhiên `testday3_` và xóa đúng tài khoản tạm; kiểm tra sau test còn 4 tài khoản ban đầu, không còn tài khoản test.
- **PASS** — Pha compile trong `mvn -o clean test`: biên dịch Java 21 thành công.
- **PASS** — Ứng dụng JavaFX mở cửa sổ `Đăng nhập | Food Management`; đã xem bố cục login. JavaFX integration smoke tải login, shell, accounts, account form và password form. Chưa thao tác thủ công qua toàn bộ màn hình bằng chuột/bàn phím do cửa sổ không thể được đưa lên foreground an toàn trong phiên desktop này.
- JavaFX smoke test có cảnh báo runtime về lớp JavaFX trên unnamed module; test vẫn qua. Dự án chưa dùng `module-info.java`.

### Git và bước tiếp theo

- Không commit/push. `REQUIREMENTS.md` và `PROGRESS.md` có thay đổi người dùng từ trước; nội dung cũ được giữ, phần tiến độ Ngày 3 được nối thêm.
- Ở thời điểm ghi nhận tiến độ triển khai, Ngày 3 chờ review/nghiệm thu riêng; trạng thái nghiệm thu mới nhất được ghi ở phần Review bên dưới.

### Tinh chỉnh UI/UX trước nghiệm thu — 10/12/2026

- Chốt định hướng **Warm Bistro Desktop** và cập nhật quy chuẩn chính thức tại `docs/ui-guidelines.md`: màu, chữ, nhịp khoảng cách, icon, component, CRUD, dialog, focus và resize. Các module tiếp theo cần dùng lại quy chuẩn này.
- Sửa nguyên nhân layout: thu sidebar về 232px; header dùng vùng co giãn và menu người dùng bên phải; bỏ ScrollPane ngoài danh sách; đặt nút thêm cạnh tiêu đề; để bảng co giãn, ẩn cột ngày tạo khi hẹp và đặt thao tác trong menu theo hàng.
- Thay FM bằng nhận diện đĩa/nĩa nhất quán trong JavaFX vector và PNG cửa sổ. Thêm icon outline chức năng; đưa trang tổng quan về lời chào và thao tác thật theo vai trò, không có dữ liệu giả hay copy tiến độ.
- Chuẩn hóa login, trường mật khẩu hiện/ẩn, trạng thái tải, form thêm/sửa và đổi/đặt lại mật khẩu. Dialog theo nội dung, hỗ trợ Escape/Enter, giữ nội dung khi validation lỗi và không cho hủy giữa lúc gửi thay đổi.
- Bổ sung scene-graph UI smoke/layout audit cho login, shell, CRUD, dialog và điều hướng STAFF/logout. Ảnh QA được tạo trong `target/ui-review/`, không phải tài nguyên phát hành.
- **PASS** — Maven 3.9.12 offline `clean compile` với Java 21.
- **PASS** — `mvn -o test`: 18 test, 0 lỗi, 4 integration test bị skip theo cấu hình mặc định.
- **PASS** — Integration test ngoài sandbox với MySQL: 18 test, 0 lỗi, 0 skip; gồm FXML/layout audit tại 1280×800, 1366×768, 1600×900 và 1920×1080, kiểm tra dialog và ẩn menu ADMIN với STAFF. Tài khoản thử nghiệm được dọn theo test; không đổi tài khoản demo hoặc schema.
- JavaFX hiện mở ở màn hình đăng nhập; cửa sổ bản mới nhất đang ở foreground để người dùng review. Scene graph snapshots đã được xem trực quan và smoke test đã điều hướng qua ADMIN/STAFF/logout; chưa tự gửi thao tác chuột/bàn phím trên desktop và chưa xác nhận scaling 125%.
- Tại thời điểm hoàn tất đợt tinh chỉnh UI, chưa commit/push và Ngày 3 còn chờ review; kết quả nghiệm thu mới nhất được ghi ở phần Review bên dưới. Không thay đổi database và chưa bắt đầu Ngày 4.

## Review chức năng Ngày 3 — 10/12/2026

**Kết quả review: PASS WITH WARNINGS — người dùng đã xác nhận nghiệm thu chức năng Ngày 3.**

- Sửa việc giữ session cũ khi ADMIN/STAFF thử đổi mật khẩu sau khi tài khoản bị vô hiệu hóa, không còn tồn tại hoặc đã đổi vai trò. Service xóa session và yêu cầu đăng nhập lại; bổ sung unit/integration test bằng tài khoản tạm.
- Sửa kiểm tra mật khẩu tối thiểu để đếm Unicode code point thay vì UTF-16 code unit; kiểm thử mật khẩu 4 emoji bị từ chối và giới hạn 72 byte UTF-8 vẫn đúng.
- Mở rộng JavaFX integration smoke: xác nhận trạng thái tải vai trò ban đầu khóa nút Lưu, sau đó ComboBox tải đủ ADMIN/STAFF và chọn đúng STAFF trong cả form thêm và form sửa; xác nhận getter hai PasswordInput của form tạo đã khởi tạo.
- “Đang tải vai trò…” là trạng thái bất đồng bộ tạm thời, không phải lỗi tải. Integration test MySQL xác nhận dữ liệu vai trò tải thành công và nút Lưu được bật.
- **PASS** — Maven 3.9.12 offline `clean compile` với Java 21.
- **PASS** — `mvn -o test`: 22 test, 0 lỗi, 0 thất bại; 6 test tích hợp bị skip theo cấu hình mặc định.
- **PASS** — `mvn -o -Dfoodmanagement.integrationTest=true test` ngoài sandbox: 22 test, 0 lỗi, 0 bỏ qua; gồm 3 integration test MySQL và JavaFX/FXML smoke. Kiểm thử chỉ tạo/xóa tài khoản `testday3_`; không sửa 4 tài khoản demo.
- **PASS** — Truy vấn chỉ đọc sau kiểm thử: `food_management` còn 9 bảng, 2 vai trò, 4/4 tài khoản demo hoạt động với hash BCrypt cost 10; không còn tài khoản test. Dữ liệu Ngày 2 giữ nguyên: 12 bàn, 5 danh mục, 24 món, 31 đơn (30 đã thanh toán, 1 đang mở), 31 chi tiết đơn và 30 hóa đơn. Không chạy schema/seed và không thay đổi database.
- **PASS** — Đã khởi chạy bản mới nhất bằng `mvn -o javafx:run`; cửa sổ `Đăng nhập | Food Management` đang mở để người dùng review. Không đóng các cửa sổ phiên trước.
- Chưa thực hiện thao tác chuột/bàn phím thủ công xuyên toàn bộ ứng dụng. Integration test xác nhận service với MySQL, FXML, vai trò, session, bố cục và đăng xuất; không mô phỏng mọi thao tác nhập/lưu trực tiếp từ cửa sổ.
- Không chạy bài kiểm thử đồng thời thực sự để đưa hệ thống tới tình trạng chỉ còn một ADMIN, vì việc đó đòi hỏi thay đổi vai trò/trạng thái tài khoản demo. DAO đã được review: các cập nhật vai trò/trạng thái serialize bằng khóa dòng role ADMIN trong transaction; unit test xác nhận chính sách chặn bỏ ADMIN cuối cùng.
- JavaFX phát cảnh báo cấu hình unnamed module và compiler báo API TableView deprecated; không làm thất bại build/test. Không có lỗi thẩm mỹ cụ thể được ghi nhận; đợt polish toàn diện vẫn hoãn theo định hướng mới.
- Không sửa schema/seed, không reset/revert; `REQUIREMENTS.md` và nội dung tiến độ trước review được giữ nguyên. Chưa bắt đầu Ngày 4.

## Ngày 4 — Quản lý danh mục và món ăn

**Trạng thái nghiệm thu: PASS — 11/12/2026.**

### Đã triển khai

- Hoàn thiện backend danh mục: tải tất cả/trạng thái hoạt động, tìm theo ID/tên/trạng thái, thêm/sửa, kích hoạt/ngừng sử dụng và xóa có kiểm tra tham chiếu; quyền ADMIN và validation ở service.
- Ngừng sử dụng danh mục bị từ chối khi còn ít nhất một món đang bán. Không tự sửa món. Xóa cứng chỉ khi không có món tham chiếu, kể cả món đã ngừng bán. DAO dùng transaction/khóa phù hợp khi kiểm tra và cập nhật trạng thái.
- Hoàn thiện backend món ăn: tìm kiếm/lọc, thêm/sửa, bật/tắt bán, kiểm tra danh mục/khuyến mại và bảo vệ món đã được tham chiếu trong chi tiết đơn hàng. Không xóa món có lịch sử bán.
- Thêm màn hình danh mục, form danh mục, danh sách món và form món trong FXML; controller được nối qua `AppControllerFactory`, điều hướng theo quyền và CSS hiện hành. Không thay schema, seed hoặc kiến trúc MVC + Service + DAO.
- Đối ứng nhất quán: tạo hoặc chuyển món sang trạng thái đang bán yêu cầu danh mục đang hoạt động; thao tác món và danh mục không thay đổi chi tiết đơn/hóa đơn lịch sử.

### Kiểm thử và dữ liệu

- `mvn -o clean test`: **39 test**, 25 thành công, 14 integration test được skip theo cấu hình mặc định, 0 thất bại/lỗi.
- `mvn -o -Dfoodmanagement.integrationTest=true test`: **39/39 thành công**, 0 thất bại, lỗi hoặc bỏ qua; gồm unit/service, DAO/MySQL và JavaFX/FXML integration. Test FXML danh sách món dùng baseline thực tế và fixture theo ID, không phụ thuộc số món demo cố định; tìm kiếm và lọc vẫn được xác minh.
- Người dùng đã tự chạy ứng dụng và xác nhận kiểm thử thủ công chức năng quản lý danh mục, món ăn và giới hạn quyền STAFF.
- Theo xác nhận của người dùng, đã sao lưu trước khi dọn đúng Category 166 `TEST_NGAY4`, Food 168 `fdgsgs` và User 71 `tien`; khôi phục Category 3, Food 12 và Food 19 về đúng giá trị seed đã đối chiếu. Xóa món trước danh mục; transaction kiểm tra khóa ngoại và giữ nguyên bảng đơn hàng, chi tiết đơn, hóa đơn.
- Kiểm tra chỉ đọc sau test: 9 bảng, 5 danh mục, 24 món, 31 đơn, 31 chi tiết đơn, 30 hóa đơn và 4 tài khoản; không còn fixture đã nhận diện, không có danh mục ngừng hoạt động chứa món đang bán. Category 3 và Food 12/19 khớp seed; dữ liệu lịch sử không đổi.

### Cảnh báo và bàn giao

- Còn cảnh báo JavaFX unnamed module và API `TableView` deprecated đã ghi tại [docs/ui-backlog.md](docs/ui-backlog.md); không ảnh hưởng build/test.
- Hoãn kiểm thử chuột/bàn phím toàn diện và Windows DPI 125%; tiếp tục theo kế hoạch polish cuối dự án. Người dùng đã xác nhận thao tác thủ công trong phạm vi danh mục, món ăn và quyền STAFF.
- README được bổ sung hướng dẫn chạy `mvn -o javafx:run`, trạng thái, nghiệp vụ và kiểm thử. `REQUIREMENTS.md` được giữ nguyên; thay đổi tiến độ Ngày 1 có trước vẫn được bảo toàn.
- Theo `PLAN.md`, ngày tiếp theo là quản lý bàn và trạng thái phục vụ. Chưa bắt đầu Ngày 5.

## Ngày 5 — Quản lý bàn và trạng thái phục vụ

**Trạng thái nghiệm thu: PASS WITH WARNINGS — Ngày 5 hoàn thành ngày 12/12/2026.**

### Mục tiêu và kết quả

- Hoàn thiện repository/DAO, RestaurantTableService, trạng thái bàn suy ra, màn hình Bàn phục vụ, form dùng chung thêm/sửa, thao tác đổi trạng thái/xóa, điều hướng và phân quyền.
- AVAILABLE: bàn hoạt động, không có đơn OPEN. OCCUPIED: bàn hoạt động, có đơn OPEN. INACTIVE: bàn ngừng hoạt động. Trạng thái không được lưu dư thừa trong database; PAID/CANCELLED không làm bàn bận.
- ADMIN có thể CRUD theo quy tắc nghiệp vụ. STAFF chỉ xem, tìm kiếm, lọc và làm mới; Service từ chối ghi. Người chưa đăng nhập không vào màn hình bàn.
- Không ngừng/xóa bàn đang có đơn OPEN; không xóa bàn có lịch sử đơn; mọi liên kết lịch sử đơn/hóa đơn được bảo toàn. Bàn inactive có đơn OPEN được nhận diện và báo rõ, không tự sửa.
- Người dùng xác nhận nghiệm thu thủ công thành công. Kiểm thử luồng JavaFX → Controller → Service → DAO → MySQL dùng fixture ngẫu nhiên và cleanup; không ghi lên dữ liệu bàn demo.

### Kiến trúc

- RestaurantTableDao/RestaurantTableRepository dùng PreparedStatement, try-with-resources, tổng hợp số đơn OPEN trong một truy vấn và thứ tự bàn ổn định.
- RestaurantTableService áp dụng quyền, kiểm tra session, tên trùng, sức chứa 1–100, giới hạn trường và quy tắc tham chiếu lịch sử.
- Đổi trạng thái và xóa khóa dòng bàn trong transaction. UNIQUE trên orders.active_table_id cùng khóa ngoại tiếp tục là lớp bảo vệ cuối.
- Điều hướng sidebar và form được nối qua AppNavigator, MainController và AppControllerFactory; controller không truy cập JDBC trực tiếp.
- Không sửa schema.sql hoặc seed.sql; không thêm cột trạng thái phục vụ.

### Kiểm thử và dữ liệu

- Tổng test từ đầu Ngày 5: 39 trước triển khai; Prompt 2.1: 45; Prompt 2.2: 56; Prompt 2.3: 57; Prompt 2.4: 58; Prompt 3: 59 — tổng cộng 20 test bổ sung.
- mvn -o clean compile: BUILD SUCCESS; biên dịch 61 source file.
- mvn -o test: 59 test, 0 lỗi/thất bại; 24 integration test bị skip theo cấu hình mặc định.
- mvn -o -Dfoodmanagement.integrationTest=true test: 59/59 test thành công, 0 lỗi, thất bại hoặc skip; gồm UI-to-MySQL và các fixture tích hợp.
- Snapshot sau nghiệm thu: 9 bảng khớp baseline; 12 bàn hoạt động, 1 đơn OPEN, 30 đơn PAID, 0 CANCELLED, 30 hóa đơn; không có bàn inactive chứa đơn OPEN hoặc lệch đơn/hóa đơn. Không còn fixture nhận diện. Không reset database hoặc chạy seed.

### Cảnh báo và bàn giao

- JavaFX vẫn cảnh báo lớp được nạp từ unnamed module; AccountsController dùng API TableView deprecated; Git cảnh báo chuẩn hóa LF/CRLF trên một số file. Không ảnh hưởng build/test.
- Khi ứng dụng khởi chạy từ Codex, kết nối MySQL từng thất bại dù MySQL80 đang chạy. Người dùng chạy trực tiếp bằng PowerShell và kết nối thành công; sandbox là nguyên nhân khả dĩ, chưa được xác minh tuyệt đối. Hướng dẫn chạy trực tiếp được ghi trong README.
- Các hạng mục grid 2–4 cột, mật độ thẻ, spacing form, menu thao tác, tương phản, bàn phím vật lý và DPI 125% được ghi trong docs/ui-backlog.md để đánh giá tập trung Ngày 10.
- Hợp đồng Ngày 6: khóa dòng bàn bằng SELECT ... FOR UPDATE, xác nhận bàn đang hoạt động và chưa có đơn OPEN, tạo đơn OPEN trong cùng transaction và tận dụng UNIQUE trên active_table_id. Chưa triển khai nghiệp vụ tạo đơn, CRUD khuyến mại, bán hàng, thanh toán hoặc AI.

## Quyết định bổ sung phạm vi — Trợ lý AI gợi ý món ăn

- Người dùng chính thức bổ sung trợ lý AI tiếng Việt vào phạm vi đồ án; dự kiến triển khai trong Ngày 9 theo kế hoạch 11 ngày.
- **Trạng thái: CHƯA TRIỂN KHAI.** Chưa có AI Client, chatbot hay API/model được cấu hình; phiên cập nhật này chỉ thay đổi tài liệu, không gọi API AI và không yêu cầu API key.
- Phạm vi yêu cầu gồm gợi ý món/combo dựa trên ngân sách, số khách và sở thích; chỉ lấy thực đơn đang bán thuộc danh mục hoạt động; xác minh giá, khuyến mại, quyền và đơn đang mở bằng service trước khi ghi món sau xác nhận của người dùng. Có chế độ gợi ý theo quy tắc khi AI không khả dụng.
- Unit/integration test mặc định phải chạy không cần API AI thật và không phát sinh chi phí; test API thật chỉ khi có cấu hình và cho phép rõ ràng.
- Rà soát mã hiện tại: có truy vấn danh sách/khuyến mại còn hiệu lực để phục vụ món ăn, nhưng chưa có CRUD khuyến mại. Theo quyết định chính thức của người dùng, CRUD khuyến mại được đưa vào đầu Ngày 6, trước bán hàng/gọi món; trạng thái vẫn là **CHƯA TRIỂN KHAI**.
- Phạm vi Ngày 6 gồm quản lý khuyến mại, bán hàng, tạo/mở đơn, thêm món, cập nhật số lượng/ghi chú và tích hợp khuyến mại. Chia thành các prompt nhỏ theo nhóm nghiệp vụ; kiểm thử sau từng nhóm, báo cáo và dừng để người dùng review.
- Kế hoạch Ngày 5–11 được đồng bộ trong `PLAN.md`; không bắt đầu Ngày 5 hoặc Ngày 9 trong phiên cập nhật tài liệu này.

## Cập nhật triển khai — Ngày 6, Prompt 2.1: Backend quản lý khuyến mại

- **Trạng thái: ĐÃ HOÀN THÀNH, CHỜ NGƯỜI DÙNG NGHIỆM THU.** Chỉ triển khai DAO, service và test cho CRUD khuyến mại; chưa bắt đầu Prompt 2.2 hoặc nghiệp vụ bán hàng/gọi món/thanh toán. Không sửa `schema.sql`, `seed.sql` hoặc `REQUIREMENTS.md`.
- `PromotionDao` và `PromotionRepository` hỗ trợ truy vấn, tạo, sửa, kích hoạt/vô hiệu hóa và xóa khuyến mại. Các thao tác thay đổi khóa dòng khuyến mại; xóa từ chối nếu còn món tham chiếu, đồng thời xử lý tranh chấp khóa ngoại. Thời hạn dùng giờ DB cho truy vấn hiện hành; ánh xạ DATETIME dùng `LocalDateTime`.
- `PromotionService` chỉ cho ADMIN thao tác quản trị, kiểm tra lại tài khoản/role từ DB, xác thực tên, phần trăm giảm và khoảng hiệu lực; xử lý tên trùng, liên kết món và lỗi khóa/deadlock. Vô hiệu hóa không gỡ liên kết khỏi món.
- Bổ sung kiểm thử unit cho CRUD, validate, phân quyền, phiên cũ, liên kết và lỗi cạnh tranh; bổ sung kiểm thử MySQL cho CRUD, khung thời gian, vô hiệu hóa và quy tắc giữ liên kết. Kiểm thử hồi quy xác nhận món đã gán khuyến mại cũ vẫn bán được và giữ liên kết khi khuyến mại hết hạn; không cho gán mới khuyến mại chưa hiệu lực/hết hạn. Không cần sửa `FoodService` vì hành vi hiện hữu đã đáp ứng quy tắc này.
- `mvn -o clean compile`: BUILD SUCCESS, 63 source file. Unit suite: 70 test, 0 lỗi/thất bại, 28 test tích hợp/UI được skip theo cấu hình mặc định. Bộ integration có liên quan chạy với MySQL: 11/11 test thành công, 0 lỗi/thất bại/skip.
- Sau integration, truy vấn chỉ đọc xác nhận baseline dữ liệu: 9 bảng; 12 bàn; 5 danh mục; 24 món; 2 khuyến mại; 1 đơn OPEN, 30 PAID, 0 CANCELLED; 31 chi tiết, 30 hóa đơn. Không còn fixture `testday6promo`; không chạy schema hoặc seed.
- `REQUIREMENTS.md` vẫn giữ nguyên thay đổi có sẵn của người dùng. Không commit hoặc push. Git vẫn ở `main`, HEAD đồng bộ `origin/main` tại commit `48bf9a1` trước phần triển khai; thay đổi Prompt 2.1 chưa commit.
- **Cảnh báo chuyển tiếp Prompt 3:** deadlock khi dọn dẹp fixture của FXML smoke test và lần chạy integration tổng thể bị treo ở Prompt 1 vẫn chưa được xử lý; lần retry cô lập trước đó thành công. Không chạy lại FXML integration trong Prompt 2.1. Cần giữ cảnh báo này cho review/kiểm thử tích hợp Prompt 3.
- Git có cảnh báo chuẩn hóa LF/CRLF trên một số file. Không phát hiện lỗi `git diff --check`.

## Cập nhật triển khai — Ngày 6, Prompt 2.2: Giao diện quản lý khuyến mại

- **Trạng thái: ĐÃ HOÀN THÀNH, CHỜ NGƯỜI DÙNG NGHIỆM THU.** Chỉ bổ sung màn hình quản lý khuyến mại; không bắt đầu Prompt 2.3, bán hàng, tích hợp khuyến mại vào đơn hoặc thanh toán. Không sửa `schema.sql`, `seed.sql` hay `REQUIREMENTS.md`.
- Tệp mới: `src/main/java/com/foodmanagement/ui/controller/PromotionsController.java`, `src/main/java/com/foodmanagement/ui/controller/PromotionFormController.java`, `src/main/resources/fxml/promotions.fxml`, `src/main/resources/fxml/promotion-form.fxml`, `src/test/java/com/foodmanagement/ui/PromotionUiIntegrationTest.java`.
- Tệp tích hợp đã sửa: `src/main/java/com/foodmanagement/Main.java`, `src/main/java/com/foodmanagement/ui/AppControllerFactory.java`, `src/main/java/com/foodmanagement/ui/IconFactory.java`, `src/main/java/com/foodmanagement/ui/controller/MainController.java`, `src/main/resources/fxml/main.fxml`, `src/main/resources/css/app.css`, `src/test/java/com/foodmanagement/ui/FxmlSmokeIntegrationTest.java` (cập nhật constructor factory), cùng tệp tiến độ này.
- ADMIN mở được mục Khuyến mại từ sidebar; STAFF không thấy mục này, không tải được FXML qua factory và bị từ chối ở service. Controller chỉ gọi `PromotionService`, thao tác JDBC chạy qua `UiTaskRunner`; lỗi SQL thô không hiển thị.
- Danh sách có tìm theo tên không phân biệt dấu, lọc theo trạng thái kích hoạt, làm mới, trạng thái rỗng/lỗi và thao tác sửa, bật/tắt, xóa có xác nhận. Cột kích hoạt tách biệt với hiệu lực theo thời gian. Ngày giờ được rút gọn tại cửa sổ 1000px, đầy đủ ở 1280px và giữ giá trị đầy đủ trong tooltip.
- Form tạo/sửa có tên, phần trăm giảm, ngày và giờ bắt đầu/kết thúc, trạng thái kích hoạt; kiểm tra bắt buộc, mức giảm, thời gian, tên trùng và lưu không làm mất dữ liệu khi lỗi. Form sửa tải dữ liệu mới nhất, phát hiện bản ghi đã bị đổi hoặc xóa trước khi ghi. Vô hiệu hóa giữ nguyên `promotion_id`; xóa vẫn do `PromotionService` từ chối khi món tham chiếu.
- Áp dụng `$unslop` theo Warm Bistro hiện hữu: giữ nền giấy ngà, nâu chủ đạo, font Segoe UI, icon nét mảnh và kiểu bảng/nút chung; không thêm gradient, card trang trí hay hiệu ứng. Render đã xem ở Stage 1000×640 và 1280×720; form FXML cũng đã render để kiểm tra cắt chữ và bố cục. Không redesign màn hình cũ.
- `mvn -o clean compile`: BUILD SUCCESS, 65 source file. `mvn -o test`: 72 test, 0 lỗi/thất bại, 30 integration/UI test bỏ qua theo cấu hình mặc định. UI integration cô lập chạy với `-Dfoodmanagement.integrationTest=true`: 2/2 test thành công, có timeout; bao phủ FXML/điều hướng, lọc/trạng thái, tạo hợp lệ, dữ liệu sai/trùng tên, dữ liệu sửa cũ/mất, lỗi tải và chặn STAFF.
- Kiểm thử nghiệp vụ/MySQL chạy riêng: `PromotionManagementIntegrationTest` 4/4, `PromotionServiceTest` 7/7, `FoodServiceTest` 4/4; tổng 15 test, không lỗi/thất bại/skip. Không chạy lại full integration FXML đã có cảnh báo treo.
- Truy vấn MySQL chỉ đọc sau kiểm thử xác nhận baseline như trước: 12 bàn, 5 danh mục, 24 món, 2 khuyến mại, 1 OPEN, 30 PAID, 0 CANCELLED, 31 chi tiết, 30 hóa đơn; không còn fixture `testday6promo`. Không chạy schema hoặc seed.
- Kiểm tra DPI 125%, thao tác bàn phím vật lý và review thủ công trên máy người dùng vẫn thuộc backlog UI/UX cuối dự án. Cảnh báo deadlock khi dọn FXML fixture và lần treo integration tổng thể từ Prompt 1 vẫn mở để review ở Prompt 3.
- `REQUIREMENTS.md` giữ nguyên thay đổi sẵn có của người dùng. Không commit hoặc push; các thay đổi Prompt 2.1 và 2.2 vẫn chưa commit.

## Ngày 6 — Prompt 2.3: Backend tạo và mở đơn hàng theo bàn

- **Trạng thái: CHỜ NGHIỆM THU.** Bổ sung `OrderRepository`, `OrderDao`, `OrderOpenResult`, `OrderDataIntegrityException` và `OrderService`; chưa nối giao diện bán hàng.
- Service xác minh session và đọc lại trạng thái/vai trò tài khoản ở DB. Theo `docs/requirements.md` và UC-07, ADMIN và STAFF có thể mở/tạo đơn; `created_by` luôn lấy từ session.
- `openOrCreateForTable(tableId)` xác nhận ID, khóa dòng bàn bằng `SELECT is_active ... FOR UPDATE`, rồi khóa/đọc các đơn OPEN trên cùng Connection. Bàn không tồn tại hoặc inactive bị từ chối; inactive có OPEN và nhiều OPEN được báo là dữ liệu bất nhất, không tự sửa. Nếu có một OPEN thì trả đúng bản ghi cũ, giữ nguyên người tạo/thời gian; nếu chưa có thì insert OPEN và đọc lại bằng generated key trong cùng transaction.
- Transaction dùng cùng thứ tự khóa với `RestaurantTableDao` (dòng bàn trước, đơn sau), rollback khi lỗi, đóng tài nguyên bằng try-with-resources. UNIQUE `orders.active_table_id` giữ vai trò ràng buộc cuối. Deadlock/lock timeout được đổi thành lỗi nghiệp vụ tiếng Việt, không retry vô hạn. Không đổi schema/seed; bàn vẫn suy ra trạng thái từ đơn OPEN.
- API cho Prompt 2.4: `OrderService.openOrCreateForTable(long)`, `findById(long)`, `findOpenByTableId(long)`, `hasOpenOrder(long)`, `findDetailsByOrderId(long)`. Mọi API kiểm tra phân quyền tại Service; đọc chi tiết chưa thực hiện thêm/sửa/xóa món.
- Tệp thêm: `src/main/java/com/foodmanagement/dao/OrderDao.java`, `OrderRepository.java`, `OrderOpenResult.java`, `OrderDataIntegrityException.java`, `src/main/java/com/foodmanagement/service/OrderService.java`, `src/test/java/com/foodmanagement/service/OrderServiceTest.java`, `src/test/java/com/foodmanagement/dao/OrderManagementIntegrationTest.java`.
- `mvn clean compile`: BUILD SUCCESS, 70 source file. `mvn test`: 88 test, 0 lỗi/thất bại, 36 integration/UI test bỏ qua theo cấu hình mặc định; 10 `OrderServiceTest` đều qua.
- MySQL integration trong sandbox ban đầu timeout ở bước mở socket. Chạy lại ngoài sandbox theo quyền đã cấp cho kiểm thử: `OrderManagementIntegrationTest` 6/6 và `RestaurantTableManagementIntegrationTest` 6/6, đều qua; xác nhận 2 session/kết nối mở cùng bàn hội tụ về một đơn OPEN, race mở đơn/ngừng bàn giữ trạng thái nhất quán, insert lỗi rollback và lịch sử PAID/CANCELLED không đổi. Audit read-only riêng sau đó 1/1 qua.
- Snapshot chỉ đọc sau test: 12 bàn, 5 danh mục, 24 món, 3 khuyến mại, 1 đơn OPEN, 30 PAID, 0 CANCELLED, 31 chi tiết, 30 hóa đơn; không còn fixture `testday6order_`. **Số khuyến mại hiện tại là 3 so với 2 trong snapshot Prompt 2.2 trước đó**; Prompt 2.3 và các test này không ghi bảng khuyến mại, nên giữ nguyên dữ liệu hiện có, không xóa hoặc hiệu chỉnh.
- Không chạy lại full FXML integration đã có cảnh báo deadlock/treo từ trước. Git vẫn có thay đổi Prompt 2.1/2.2 và chỉnh sửa `REQUIREMENTS.md` sẵn có; đã giữ nguyên, không commit/push. Không triển khai gọi món, cập nhật chi tiết, tính tiền, khuyến mại trên đơn hoặc thanh toán.

## Ngày 6 — Prompt 2.4: Giao diện bán hàng và gọi món

- **Trạng thái: HOÀN THÀNH, CHỜ NGƯỜI DÙNG NGHIỆM THU.** Bổ sung màn hình POS và nghiệp vụ thêm món có ghi MySQL thật. Chưa triển khai Prompt 2.5/2.6, thanh toán, hóa đơn, giảm khuyến mại, sửa ghi chú, xóa món hoặc điều chỉnh số lượng thủ công. Không sửa `database/schema.sql`, `database/seed.sql` hoặc `REQUIREMENTS.md`.
- Sidebar có mục Bán hàng cho ADMIN/STAFF. `SalesController` dùng `AppNavigator`, `UiTaskRunner` và các service; không truy cập JDBC. Bàn được tải từ trạng thái suy ra hiện có: thao tác chủ động mới mở/tạo đơn, bàn đang phục vụ mở lại đơn OPEN, bàn inactive hoặc có trạng thái bất nhất bị chặn. Rời màn hình không hủy đơn.
- POS có vùng thực đơn và vùng đơn hiện tại; đọc món đang bán và danh mục hoạt động từ DB, tìm kiếm không phân biệt dấu, lọc danh mục, trạng thái tải/rỗng/lỗi, giá VND, số lượng/đơn giá snapshot/thành tiền/tạm tính. Gọi món gửi Service chạy nền và chỉ cập nhật giao diện khi nhận dòng đã ghi thành công. Quay lại bàn rồi mở lại đọc được đúng dữ liệu đã lưu.
- API thêm mới: `OrderRepository.addFoodToOpenOrder(orderId, foodId, quantity)`, `OrderDao.addFoodToOpenOrder(...)`, `OrderService.addFoodToOpenOrder(...)` và kết quả `OrderItemAddResult`. Service kiểm tra ADMIN/STAFF, session/tài khoản còn hiệu lực, mã và số lượng 1–1000; giá luôn lấy tại backend trong transaction. Thêm `CategoryService.findActiveForSales()` chỉ đọc cho ADMIN/STAFF; các API quản trị danh mục vẫn ADMIN-only.
- Transaction khóa theo thứ tự bàn → đơn → danh mục → món → dòng chi tiết. Trước khi ghi, kiểm tra bàn còn hoạt động, đơn OPEN và đúng bàn, món còn kinh doanh, danh mục đang hoạt động. Rollback được kiểm thử bằng lỗi xảy ra sau INSERT nhưng trước khi đọc lại dòng. Không retry tự động.
- Quy tắc gộp: chỉ tăng số lượng của cùng food ID khi tên snapshot khớp chính xác theo byte, đơn giá hiện tại bằng đơn giá snapshot và ghi chú là NULL. Giá/tên đã đổi hoặc dòng có ghi chú sẽ được giữ riêng; không cập nhật lại giá hay tên lịch sử. Khuyến mại hết hạn/vô hiệu hóa không ngăn gọi món đủ điều kiện và không tự động giảm giá. Kiểu tiền dùng `BigDecimal` và `DECIMAL`; không có cột tổng đơn cần đồng bộ trong schema hiện tại.
- Tệp mới cho Prompt 2.4: `src/main/java/com/foodmanagement/dao/OrderConnectionProvider.java`, `src/main/java/com/foodmanagement/dao/OrderItemAddResult.java`, `src/main/java/com/foodmanagement/ui/controller/SalesController.java`, `src/main/resources/fxml/sales.fxml`, `src/test/java/com/foodmanagement/dao/OrderItemAddIntegrationTest.java`, `src/test/java/com/foodmanagement/ui/SalesUiIntegrationTest.java`. Tệp tích hợp/được mở rộng: `OrderDao`, `OrderRepository`, `OrderService`, `CategoryService`, `Main.java`, `AppControllerFactory`, `IconFactory`, `MainController`, `main.fxml`, `app.css`, `OrderServiceTest`, `CategoryServiceTest`, và tiến độ này. Các thay đổi chưa commit của Prompt 2.1–2.3 cùng nội dung người dùng có sẵn trong `REQUIREMENTS.md` vẫn được giữ.
- Áp dụng `$unslop` cho JavaFX/FXML/CSS theo Warm Bistro Desktop: nền ngà, nâu chủ đạo, Segoe UI, icon nét mảnh và CSS dùng chung; không thêm gradient/hiệu ứng trang trí, không redesign phần khác. Đã render và xem POS ở Stage 1000×640 và 1280×720; bố cục hai vùng, nút gọi món, trạng thái đơn, giá và tạm tính đọc rõ. Không phát hiện clipping hoặc nút bị che. Không phát sinh mục UI backlog mới.
- `mvn clean compile`: BUILD SUCCESS, biên dịch 73 source file. `mvn test`: 101 test được phát hiện; 56 chạy, 0 lỗi/thất bại; 45 integration/UI test được bỏ qua theo cấu hình mặc định. MySQL integration gọi món: 7/7; hồi quy tạo/mở đơn, bàn, món, danh mục và khuyến mại: 24/24; JavaFX → Service → DAO → MySQL cho ADMIN/STAFF: 2/2. Các test có fixture UUID riêng, timeout hữu hạn, dọn fixture do test tạo và đối chiếu baseline trước/sau.
- Baseline chỉ đọc trước và sau các fixture Prompt 2.4: 12 bàn, 5 danh mục, 24 món, 3 khuyến mại, 1 đơn OPEN, 30 PAID, 0 CANCELLED, 31 chi tiết, 30 hóa đơn. Giữ nguyên số khuyến mại 3; không xóa hoặc khôi phục bản ghi. Không chạy schema/seed.
- `git diff --check` sạch. Không commit hoặc push. Cảnh báo còn lại: JavaFX unnamed module, API TableView deprecated sẵn có, cảnh báo LF/CRLF và các integration FXML tổng thể từng có deadlock/treo vẫn chưa chạy lại ở chế độ toàn bộ; các nhóm nghiệp vụ cần thiết đã chạy riêng có timeout/cleanup. Chưa bắt đầu Prompt 2.5 hoặc 2.6.

## Ngày 6 — Prompt 2.5: Cập nhật đơn hàng và tính tiền

- **Trạng thái: HOÀN THÀNH, CHỜ NGƯỜI DÙNG NGHIỆM THU.** Bổ sung chỉnh sửa dòng món và tính tạm tính vào POS; không triển khai giảm khuyến mại, thanh toán, hóa đơn, hủy đơn hoặc Prompt 2.6. Không sửa `database/schema.sql`, `database/seed.sql` hoặc `REQUIREMENTS.md`.
- API thêm: `OrderRepository/OrderDao.changeDetailQuantity(orderId, detailId, delta)`, `updateDetailNote(...)`, `deleteDetail(...)`, `findSummaryByOrderId(...)`; Service tương ứng xác thực phiên, tài khoản còn hoạt động và role ADMIN/STAFF trước mọi thao tác. Thay đổi số lượng là tương đối `+1/-1`, giới hạn 1–1000; không nhận số lượng tuyệt đối từ giao diện cũ.
- Tăng món chỉ được phép khi bàn còn hoạt động, đơn vẫn OPEN, danh mục/món hiện tại đủ điều kiện kinh doanh và tên cùng giá hiện hành khớp snapshot của dòng đã gọi. Nếu đổi tên/giá, tăng dòng cũ bị từ chối để nhân viên gọi món mới theo giá hiện hành. Giảm hoặc xóa vẫn được phép nếu món/danh mục đã ngừng hoạt động; luôn giữ `food_id`, tên snapshot và giá snapshot của dòng còn lại.
- Ghi chú được `strip`, lưu NULL khi rỗng, hỗ trợ Unicode và giới hạn 255 code point theo cột `VARCHAR(255)`. Sửa ghi chú không thay đổi số lượng/đơn giá/tổng. Xóa kiểm tra đúng đơn OPEN và chỉ xóa dòng chi tiết. Xóa dòng cuối giữ đơn OPEN, tạm tính `0.00` và bàn OCCUPIED; không hủy đơn hoặc giải phóng bàn.
- `orders` không có cột lưu tổng tiền. `OrderDetail.lineTotal()` dùng `unit_price × quantity` không làm tròn; `OrderSummary` đọc header và các dòng trong một truy vấn nhất quán, rồi tính tạm tính bằng `BigDecimal`. Tạm tính phải nằm trong giới hạn `DECIMAL(14,2)` dùng cho `invoices.subtotal`; khi thêm/tăng, DAO đọc khóa các dòng hiện tại sau dòng đơn và kiểm tra khoản tiền dự kiến trước khi ghi. Không có VAT/phụ phí/khuyến mại. UI hiển thị thành tiền từ cùng công thức và lấy tạm tính do backend trả về.
- Các mutation dùng cùng connection/transaction; khóa theo thứ tự bàn → đơn → danh mục → món → chi tiết (các thao tác không cần món bỏ qua hai khóa giữa). Khóa dòng đơn tuần tự hóa thay đổi từ các kết nối độc lập; các dòng chi tiết khi kiểm tra giới hạn được khóa theo ID. Deadlock/lock timeout dùng thông báo nghiệp vụ có timeout hữu hạn, không retry vô hạn. Có kiểm thử rollback sau khi mutation đã ghi nhưng bước đọc lại chi tiết phát sinh lỗi.
- POS có nút tăng/giảm, giá snapshot, thành tiền, sửa ghi chú và xóa có xác nhận; giảm bị khóa ở số lượng 1. Dialog ghi chú giữ nội dung và mở khi lưu lỗi. JDBC chạy trên `UiTaskRunner`; trong khi mutation, các điều khiển bị khóa, rồi giao diện nạp lại summary từ DB sau cả thành công lẫn xung đột/lỗi. Request sequence và order ID chặn kết quả cũ ghi đè bàn/đơn khác. Trạng thái đơn rỗng hiển thị tạm tính 0.
- Tệp mới cho Prompt 2.5: `src/main/java/com/foodmanagement/dao/OrderDetailMutationResult.java`, `src/main/java/com/foodmanagement/model/OrderSummary.java`. Tệp mở rộng: `OrderDao.java`, `OrderRepository.java`, `OrderItemAddResult.java`, `OrderService.java`, `OrderDetail.java`, `SalesController.java`, `app.css`, `OrderServiceTest.java`, `OrderItemAddIntegrationTest.java`, `OrderManagementIntegrationTest.java`, `SalesUiIntegrationTest.java` và tài liệu tiến độ này. Không cần sửa `sales.fxml`; không phát sinh vấn đề cần thêm vào `docs/ui-backlog.md`.
- Áp dụng `$unslop` phù hợp JavaFX/FXML/CSS, giữ Warm Bistro Desktop hiện tại: nền ngà, nâu chủ đạo, Segoe UI, icon outline và nút gọn; không redesign. Đã render và xem ảnh POS ở 1000×640, 1280×720. Không thấy clipping, ghi chú dài dùng cell tự co giãn/cuộn danh sách. Ảnh: `target/ui-review/sales-1000.png`, `target/ui-review/sales-1280.png`.
- `mvn clean compile`: BUILD SUCCESS. `mvn test`: 115 test phát hiện, 59 chạy thành công, 56 integration/UI test skip theo cấu hình mặc định, 0 lỗi/thất bại. Integration chạy riêng trên MySQL: `OrderItemAddIntegrationTest` 17/17; `OrderManagementIntegrationTest` 6/6; `SalesUiIntegrationTest` 3/3. Hồi quy riêng cũng qua: `FoodManagementIntegrationTest`, `CategoryManagementIntegrationTest`, `PromotionManagementIntegrationTest`, `RestaurantTableManagementIntegrationTest`, `RestaurantTableDaoIntegrationTest`. UI integration bao phủ ADMIN/STAFF, tăng/giảm, ghi chú Unicode, hủy/xác nhận xóa, xóa dòng cuối, đơn rỗng, trạng thái bàn và mở lại đơn.
- Snapshot ban đầu và sau các fixture Prompt 2.5 được đối chiếu chỉ đọc, gồm số lượng bản ghi và tổng tiền: 12 bàn, 5 danh mục, 24 món, 3 khuyến mại, 3 đơn OPEN, 30 PAID, 0 CANCELLED, 36 chi tiết, 30 hóa đơn; giá trị chi tiết `2,316,000.00`, giá trị chi tiết OPEN `313,000.00`, tổng subtotal hóa đơn `2,003,000.00`, tổng tiền hóa đơn `2,003,000.00`. So sánh động trước/sau bằng nhau; fixture test đã dọn, dữ liệu nghiệm thu Prompt 2.4 và 3 khuyến mại được giữ nguyên. Không chạy schema/seed.
- `git diff --check` sạch. Git vẫn ở `main`, `HEAD` bằng `origin/main` tại `48bf9a1`; các thay đổi Prompt 2.1–2.5 và nội dung có sẵn của người dùng trong `REQUIREMENTS.md` còn chưa commit. Không commit/push. Cảnh báo LF/CRLF và JavaFX unnamed module vẫn hiện; không chạy full FXML integration tổng thể do cảnh báo deadlock/treo đã ghi từ trước, thay vào đó đã chạy các lớp liên quan riêng có timeout.

## Ngày 6 — Prompt 2.6: Tích hợp khuyến mại vào đơn hàng

- **Trạng thái: HOÀN THÀNH, CHỜ NGƯỜI DÙNG NGHIỆM THU.** Chỉ tính/hiển thị khuyến mại trên đơn OPEN và cập nhật tài liệu; không thêm thanh toán hoặc tạo hóa đơn Ngày 7. Không sửa `database/schema.sql`, `database/seed.sql` hay `REQUIREMENTS.md`.
- `OrderDao` đọc header, dòng chi tiết, liên kết khuyến mại hiện tại của món và một `CURRENT_TIMESTAMP` trong cùng SELECT. `OrderPricingService` dùng một thời điểm DB cho toàn đơn; chỉ dùng liên kết hiện tại nếu promotion hợp lệ, đang bật và thời gian thuộc `[starts_at, ends_at)`. `Promotion.isUsableAt` là predicate dùng chung cho menu, danh sách quản trị và đơn hàng. Dữ liệu liên kết/phần trăm không hợp lệ báo lỗi nghiệp vụ.
- Giá gốc lấy từ `unit_price` snapshot × số lượng. Giảm phần trăm tính bằng `BigDecimal`, làm tròn `HALF_UP` đến hai số lẻ theo từng dòng, rồi cộng subtotal/discount/total. Hạn mức đã được người dùng chấp thuận là `999999999999.99`. Tóm tắt đơn không ghi DB và không áp dụng lại khuyến mại cho PAID/CANCELLED; invoice cũ giữ nguyên.
- POS hiển thị ưu đãi còn hiệu lực ở menu; từng dòng có giá gốc, mức tiết kiệm, thành tiền sau ưu đãi; footer có tạm tính, giảm giá và tổng dự kiến. Không thêm điều khiển thanh toán. Giữ Warm Bistro Desktop và `$unslop`; render/đã xem ở 1000×640 và 1280×720, không thấy clipping.
- API lưu giá gốc khi gọi món không đổi. Do `order_details` hiện không có snapshot promotion và đơn OPEN được tính động, thay đổi trạng thái promotion hoặc liên kết món làm thay đổi lần đọc giá tiếp theo của đơn OPEN. Tài liệu `docs/architecture.md` ghi rõ chính sách và hợp đồng Ngày 7: thanh toán phải khóa order và tính lại từ snapshot dòng món trong transaction; không lấy tổng trên UI làm nguồn ghi invoice.
- Unit test mới kiểm tra ranh giới bắt đầu inclusive/kết thúc exclusive, làm tròn từng dòng, promotion tắt/hết hạn, link/phần trăm lỗi, đơn rỗng và giới hạn tổng. MySQL integration kiểm tra đổi link, phần trăm, trạng thái bật/tắt, đọc đồng thời với thay đổi promotion và giữ baseline tiền hóa đơn. JavaFX integration kiểm tra hiển thị mức giảm/tổng và refresh khi promotion bị tắt.
- Kiểm tra cuối: `mvn clean compile` BUILD SUCCESS (82 source file); `mvn test` 124 test phát hiện, 0 lỗi/thất bại, 59 integration/UI test bỏ qua theo cấu hình mặc định. Chạy MySQL riêng: `OrderItemAddIntegrationTest` 19/19, `OrderManagementIntegrationTest` 6/6, regression nhóm tài khoản/danh mục/món/khuyến mại/bàn và Promotion UI 34/34, `SalesUiIntegrationTest` 4/4; tất cả không lỗi/thất bại/skip. Không chạy lại full FXML integration tổng thể do cảnh báo treo/deadlock từ phiên trước.
- Audit DB chỉ đọc sau integration: 12 bàn, 5 danh mục, 24 món, 3 khuyến mại, 3 OPEN, 30 PAID, 0 CANCELLED, 31 dòng chi tiết, 30 invoice; tổng giá snapshot dòng `2,058,000.00`, dòng OPEN `55,000.00`, invoice subtotal `2,003,000.00`, invoice discount `0.00`, invoice total `2,003,000.00`. Snapshot Prompt 2.5 ghi 36 chi tiết / `2,316,000.00` / OPEN `313,000.00`; chênh lệch không được tự khôi phục vì có thể là thay đổi thủ công. Các DB fixture test chụp baseline động trước/sau và xác nhận không để lại thay đổi.
- `REQUIREMENTS.md` và các thay đổi Prompt 2.1–2.5 của người dùng được giữ nguyên. Không chạy schema/seed, không commit/push. Git vẫn ở `main`, `HEAD` bằng `origin/main` tại `48bf9a1`; Prompt 2.6 đang chờ nghiệm thu. Cảnh báo JavaFX unnamed module, API TableView deprecated sẵn có và LF/CRLF vẫn còn.

## Ngày 6 — Prompt 3: Review và tổng kiểm thử

- **Kết luận tại Prompt 3: PASS WITH WARNINGS.** Người dùng đã nghiệm thu để tiếp tục Prompt 4. Không thêm nghiệp vụ, không triển khai thanh toán/hóa đơn/PDF/AI, không sửa `database/schema.sql` hoặc `database/seed.sql`, không tạo migration, không commit/push ở bước đó.
- Nguyên nhân suite UI không chạy liền mạch được tái hiện: `FxmlSmokeIntegrationTest` gọi `Platform.exit()` sau lớp, trong khi `PromotionUiIntegrationTest` và `SalesUiIntegrationTest` lại gọi `Platform.startup()` trong cùng Surefire JVM; hai lớp sau lỗi `IllegalStateException: Platform.exit has been called`. Đã cấu hình Surefire `reuseForks=false` để mỗi lớp sở hữu vòng đời JavaFX riêng và `forkedProcessTimeoutInSeconds=180`. Sau sửa, ba lớp UI chạy liền mạch 10/10 và full suite thành công 124/124 trong 1 phút 17 giây.
- Deadlock lịch sử khi dọn FXML fixture không được tái hiện. `FxmlSmokeIntegrationTest` chạy 4/4 trong bốn lượt (riêng, trước và sau sửa Surefire, và full suite); các lượt hoàn tất cleanup. Đã kiểm tra đóng Stage trước khi cleanup và thứ tự xóa fixture food → promotion → category. Không còn dump/thread dump cũ đủ thông tin để xác định nguyên nhân của lần deadlock trước, nên không tuyên bố đã sửa deadlock đó.
- Kiểm tra khóa bằng hai connection MySQL với fixture riêng mô phỏng promotion → food `FOR UPDATE` và food → cập nhật cùng liên kết promotion; không nhận deadlock `1213` hoặc lock timeout. Fixture riêng được dọn. Không sửa thứ tự khóa production khi chưa có bằng chứng. Luồng đơn tiếp tục theo hợp đồng bàn → đơn → danh mục → món → chi tiết; mutations dùng cùng transaction, try-with-resources và rollback khi lỗi. Integration bao phủ mở bàn đồng thời, mở đơn/ngừng bàn, gọi món/cập nhật chi tiết và rollback.
- Review tính tiền xác nhận `BigDecimal`, không dùng `float`/`double` cho tiền; tính giảm từng dòng `HALF_UP`, áp dụng khuyến mại động chỉ cho đơn OPEN với một `CURRENT_TIMESTAMP` trong truy vấn tính giá, điều kiện `[bắt đầu, kết thúc)`. Đơn giá/tên snapshot không bị ghi đè. Giới hạn `999999999999.99` tương thích `DECIMAL(14,2)` của hóa đơn. Không tìm thấy đường ghi tiền hoặc cập nhật lịch sử hóa đơn trong Ngày 6.
- Review quyền xác nhận `PromotionService` giới hạn ADMIN; API bán hàng kiểm tra session, tài khoản còn hoạt động và vai trò ADMIN/STAFF ở Service; Controller dùng Service, không truy cập JDBC trực tiếp. SQL dùng `PreparedStatement`. Không thấy mật khẩu/cấu hình DB bị thêm vào Git hoặc log.
- Áp dụng `$unslop` cho JavaFX/FXML/CSS: đã xem ảnh khuyến mại và POS ở 1000×640, 1280×720 cùng form khuyến mại; giữ Warm Bistro Desktop, không thấy cắt chữ hoặc nút bị che, không phát sinh mục thẩm mỹ mới cho `docs/ui-backlog.md`. UI integration dùng Stage thật, MySQL và kiểm tra route ADMIN/STAFF, khuyến mại, POS, mở đơn, gọi món và cập nhật summary. Không có công cụ điều khiển desktop tương tác trong phiên, nên chưa thao tác thủ công trực tiếp trên cửa sổ ứng dụng OS.
- Kiểm thử: `mvn -o clean compile` BUILD SUCCESS, biên dịch 82 source file; `mvn -o test` mặc định phát hiện 124 test, 65 pass, 59 integration/UI skip theo property mặc định, không lỗi/thất bại. Nhóm DAO/MySQL chạy 51/51; FXML 4/4; Promotion UI 2/2; Sales UI 4/4. Sau sửa harness, full suite với `-Dfoodmanagement.integrationTest=true` chạy đủ 124/124, 0 failure/error/skip. Property dùng đúng theo README. Không có test bị vô hiệu hóa.
- Baseline JDBC chỉ đọc trước/sau giống hệt trên cả 9 bảng: 2 role, 4 user, 12 bàn, 5 danh mục, 3 khuyến mại, 24 món, 33 đơn (3 OPEN, 30 PAID, 0 CANCELLED), 31 chi tiết, 30 hóa đơn. Tổng snapshot chi tiết `2,058,000.00`, phần OPEN `55,000.00`, invoice subtotal `2,003,000.00`, discount `0.00`, total `2,003,000.00`. Hash dữ liệu các bảng khớp; trùng OPEN/bàn, bàn inactive có OPEN, orphan FK, số lượng/đơn giá và công thức hóa đơn sai đều bằng 0. Không còn fixture `testday6promo`, `testday6pos` hoặc `testday6lockprobe`. Không chạy schema/seed và không chỉnh dữ liệu demo.
- Cảnh báo: JavaFX vẫn nạp từ unnamed module; `AccountsController` có API `TableView` deprecated sẵn có; Git tiếp tục cảnh báo LF/CRLF nhưng `git diff --check` không có lỗi whitespace. Deadlock lịch sử nêu trên chưa có nguyên nhân gốc xác minh; suite hiện tại không tái hiện.
- Bàn giao Ngày 7: có `OrderSummary` và `OrderPricingService` để tái sử dụng phép tính; thanh toán cần nạp snapshot/tính lại trong cùng transaction giữ khóa đơn. API đọc snapshot hiện mở connection riêng và không khóa order, nên chưa thể dùng nguyên trạng làm giao dịch thanh toán nguyên tử. Schema lưu tổng discount trong invoice nhưng không lưu promotion/discount snapshot theo từng dòng; nếu PDF cần lịch sử ưu đãi chi tiết thì cần quyết định nghiệp vụ/schema ở Ngày 7. Chưa triển khai thanh toán hoặc hóa đơn.
- Tệp Prompt 3 thay đổi: `pom.xml`, mục này của `PROGRESS.md`. Các thay đổi Prompt 2.1–2.6 và thay đổi có sẵn của người dùng trong `REQUIREMENTS.md` được giữ nguyên. Tại thời điểm đó Git ở `main`, HEAD bằng `origin/main` tại `48bf9a1`, chưa commit/push.

## Ngày 6 — Prompt 4: Hoàn thiện tài liệu và kết thúc

- **Trạng thái: HOÀN TẤT, PASS WITH WARNINGS.** Các Prompt 2.1–2.6 đã được nghiệm thu; Prompt 3 đạt PASS WITH WARNINGS. Ngày 6 kết thúc tại đây; không triển khai thanh toán, hóa đơn/PDF, dashboard hoặc AI của các ngày sau.
- Cập nhật `README.md` về tính năng, chạy app và test; `PLAN.md` đánh dấu Ngày 6 hoàn tất; `docs/architecture.md`, `docs/erd.md` và `docs/usecase.md` mô tả mô hình/luồng Ngày 6, phép tính khuyến mại và giới hạn bàn giao thanh toán. `REQUIREMENTS.md` trong workspace được cập nhật trạng thái Ngày 6 trong khi giữ nguyên các nội dung chỉnh sửa sẵn có của người dùng. Không sửa `docs/ui-backlog.md`; hạng mục polish được giữ cho Ngày 10.
- Xác nhận lại bằng `mvn -o clean compile`: BUILD SUCCESS, 82 source file. Full suite `mvn -o '-Dfoodmanagement.integrationTest=true' test`: 124/124 pass, 0 failure/error/skip, BUILD SUCCESS trong 1 phút 23 giây. JavaFX unnamed-module warning và API `TableView` deprecated có sẵn vẫn được ghi nhận.
- Baseline JDBC chỉ đọc trước và sau suite khớp fingerprint SHA-256 trên cả 9 bảng, tổng 144 dòng. Số liệu giữ nguyên: 12 bàn, 5 danh mục, 24 món, 3 khuyến mại, 33 đơn (3 OPEN, 30 PAID, 0 CANCELLED), 31 chi tiết và 30 hóa đơn. Tổng giá snapshot dòng `2,058,000.00`, phần OPEN `55,000.00`; invoice subtotal `2,003,000.00`, discount `0.00`, total `2,003,000.00`. Không chạy schema/seed và không chỉnh dữ liệu demo.
- Cảnh báo còn lại: lần deadlock lịch sử khi dọn FXML fixture chưa tái hiện và không có dump để xác định nguyên nhân gốc; không kết luận rằng nguyên nhân đã được sửa. Chưa thao tác trực tiếp cửa sổ OS trong phiên này. Bàn giao Ngày 7 giữ nguyên: phải tính lại trong cùng transaction khóa đơn; không dùng snapshot API hiện tại như giao dịch nguyên tử; schema chưa lưu lịch sử ưu đãi theo từng dòng.

## Ngày 7 — Prompt 2.1: Backend thanh toán mô phỏng và hóa đơn

- **Trạng thái Prompt 2.1: HOÀN THÀNH KỸ THUẬT, CHỜ NGƯỜI DÙNG NGHIỆM THU.** Chỉ triển khai backend thanh toán và đọc hóa đơn; Ngày 7 chưa được đánh dấu hoàn tất. Không sửa `database/schema.sql`, `database/seed.sql`, giao diện, PDF hoặc thư viện phụ thuộc.
- Bổ sung `InvoiceDao`/`InvoiceRepository`, `PaymentService`, `PaymentRequest`, `InvoiceDetails` bất biến và exception nghiệp vụ có reason/message. `OrderDao.readPricingSnapshot(Connection, orderId)` cho phép tái sử dụng phép tính hiện tại trong cùng connection thanh toán; `OrderPricingService` và quy tắc khuyến mại Ngày 6 được giữ nguyên.
- API cho Prompt 2.2: `quoteOrder(orderId)`, `pay(PaymentRequest)`, `findInvoiceById(invoiceId)` và `findInvoiceByOrderId(orderId)`. Request mang quote đơn hàng đã xác nhận để so sánh; user ID/vai trò không nhận từ giao diện mà được lấy từ session. Service xác thực tài khoản hiện hành và transaction thanh toán khóa đọc lại trạng thái hoạt động/vai trò từ DB.
- CASH bắt buộc tiền nhận, không âm, tối đa hai chữ số thập phân, không vượt `DECIMAL(14,2)`, đủ tổng và tính tiền thừa bằng `BigDecimal`. TRANSFER_SIMULATED không nhận số tiền do người dùng nhập; backend đặt amount received bằng total và change bằng 0. Tổng 0 được hỗ trợ. Không có ngân hàng, API bên ngoài hay phương thức thật.
- Transaction dùng READ COMMITTED, xác thực tài khoản rồi theo hợp đồng bàn → đơn → chi tiết. Dòng chi tiết được khóa theo ID; một SELECT đọc snapshot món/khuyến mại và `CURRENT_TIMESTAMP` chung, sau đó tính lại bằng service Ngày 6. Không khóa promotion/food để tránh đảo thứ tự khóa đã có. Nếu quote khác snapshot hiện tại, trả `QUOTE_CHANGED` trước khi ghi. INSERT invoice, UPDATE đơn OPEN → PAID và đọc lại invoice nằm trong cùng transaction; mọi lỗi trước commit rollback. Mã `INV-<orderId>` là duy nhất theo order, phù hợp cột 30 ký tự; UNIQUE `invoices.order_id`, khóa bàn/đơn và kiểm tra affected rows ngăn thanh toán lặp.
- Hóa đơn lưu toàn bộ trường tiền/phương thức/thời điểm theo schema. Chi tiết đọc từ `OrderDetail` snapshot và tổng tiền lưu ở invoice, không tính lại khuyến mại lịch sử hoặc suy diễn discount theo từng món. Thanh toán thành công làm bàn AVAILABLE theo logic suy ra từ không còn đơn OPEN; lỗi giữ đơn OPEN, bàn OCCUPIED và chi tiết nguyên vẹn.
- Bổ sung 15 test: quy tắc tiền và quyền; MySQL CASH/transfer; hóa đơn và chi tiết snapshot; stale quote; xác thực lại tài khoản bị khóa trong transaction; thanh toán trùng đồng thời; tranh chấp với sửa/hủy; rollback thật sau khi INSERT invoice. Đồng bộ bằng latch/barrier và timeout hữu hạn, không dùng `Thread.sleep`; fixture được dọn sau mỗi test.
- Kiểm thử: `mvn -o clean compile` BUILD SUCCESS (89 source files); `mvn -o test` 139 test phát hiện, 73 pass, 66 integration/UI skip theo mặc định; `mvn -o '-Dfoodmanagement.integrationTest=true' test` 139/139 PASS, 0 lỗi/thất bại/skip. Trong lượt tích hợp, `SalesUiIntegrationTest` 4/4 và `FxmlSmokeIntegrationTest` 4/4; lỗi timing POS lịch sử không tái hiện. Không sửa hoặc nới assertion UI.
- Fingerprint SHA-256 và số dòng trước/sau integration khớp trên đủ 9 bảng, tổng 144 dòng: roles 2, users 4, restaurant_tables 12, categories 5, promotions 3, foods 24, orders 33, order_details 31, invoices 30. Không còn fixture test; không chạy schema/seed và không thay đổi dữ liệu demo.
- Cảnh báo hiện tại: JavaFX unnamed-module warning và API `TableView` deprecated có sẵn vẫn xuất hiện; Git báo LF/CRLF trên `OrderDao.java`. Branch `main`, HEAD và local `origin/main` cùng ở `6f30197`; chưa làm mới ref từ remote. Thay đổi `REQUIREMENTS.md` có trước của người dùng vẫn được giữ nguyên; không commit/push. Không triển khai UI, PDF, Prompt 2.2 hoặc Ngày 8.

## Ngày 7 — Prompt 2.2: Giao diện thanh toán mô phỏng

- **Trạng thái: HOÀN THÀNH KỸ THUẬT, CHỜ NGƯỜI DÙNG NGHIỆM THU.** Tích hợp modal thanh toán vào POS; không viết lại backend Prompt 2.1. Không thêm thư viện PDF, xuất PDF, lịch sử hóa đơn, schema/seed hoặc nghiệp vụ Ngày 8. `REQUIREMENTS.md` được giữ nguyên.
- Thêm `PaymentDialogController` và `payment.fxml`; sửa `SalesController`, `sales.fxml`, `AppControllerFactory`, `Main` và `app.css`. Factory chỉ mở controller cho ADMIN/STAFF. Nút Thanh toán chỉ hoạt động với đơn OPEN có món, menu đã tải, session hợp lệ và không có thao tác sửa/thanh toán khác.
- Dialog lấy quote mới nhất qua `PaymentService.quoteOrder`; controller không tự tính giảm giá. CASH dùng `BigDecimal`, kiểm tra dấu, scale, giới hạn DECIMAL(14,2), đủ tiền và tiền thừa; có nút Vừa đủ, hỗ trợ tổng 0. TRANSFER_SIMULATED gửi `amountReceived = null`, không gọi dịch vụ ngoài. Khi gặp `QUOTE_CHANGED`, cập nhật toàn bộ quote, kiểm tra lại tiền nhận và yêu cầu xác nhận chủ động; không tự retry.
- Thanh toán và quote chạy bằng `UiTaskRunner`. Nút xác nhận/đóng/phương thức bị khóa đúng lúc đang xử lý; lỗi commit chưa rõ được đối soát bằng hóa đơn và trạng thái đơn trước khi cho thao tác lại. Sau thành công hiển thị mã hóa đơn/tổng/phương thức/tiền nhận/tiền thừa, xóa cart cũ và refresh bàn từ service. Lỗi refresh được báo riêng với kết quả thanh toán.
- Áp dụng `$unslop` phù hợp JavaFX 21/FXML/CSS: giữ Warm Bistro Desktop, màu giấy ngà/nâu, font và nút chung; phân cấp tổng tiền, giữ nội dung gọn, tăng tương phản radio chọn phương thức. Không thêm gradient, icon/trang trí dư thừa hoặc redesign POS. Đã xem ảnh Stage tiền mặt, chuyển khoản mô phỏng và thành công trong `target/ui-review/`; chưa kiểm tra Windows DPI 125% hay thao tác cửa sổ OS bằng chuột/bàn phím vật lý.
- Test bổ sung: 3 unit test tiền mặt/quote/request; 5 MySQL JavaFX test cho ADMIN CASH/double fire, STAFF chuyển khoản, đơn rỗng/hủy/thiếu tiền, quote thay đổi/xác nhận lại, session hết hiệu lực; 1 FXML/CSS smoke test. Theo dõi lỗi timing lịch sử `#addFoodButton`; chỉ bổ sung chờ đến khi cell/control được materialize, giữ nguyên assertion.
- `mvn -o clean compile`: BUILD SUCCESS, 90 source files. `mvn -o test`: 148 test, 0 lỗi/thất bại, 71 integration/UI skip theo cấu hình mặc định. `mvn -o '-Dfoodmanagement.integrationTest=true' test`: **148/148 PASS**, không skip. JavaFX tiếp tục cảnh báo unnamed module; API deprecated hiện có vẫn báo khi compile.
- Fingerprint trước/sau integration khớp toàn bộ 9 bảng, 144 dòng: categories 5, foods 24, invoices 30, order_details 31, orders 33, promotions 3, restaurant_tables 12, roles 2, users 4. SHA-256 từng bảng giữ nguyên; các fixture đã được dọn. Lần kết nối MySQL trong sandbox bị timeout; đã chạy fingerprint và integration ngoài sandbox theo quy trình được yêu cầu. Không chạy schema/seed.
- `PROGRESS.md`, mã nguồn POS, FXML/CSS và test là các thay đổi Prompt 2.2. Các thay đổi Prompt 2.1 đang chờ nghiệm thu vẫn giữ nguyên; thay đổi có trước của người dùng trong `REQUIREMENTS.md` vẫn còn. Branch `main`, HEAD `6f30197`; không commit/push. Chưa bắt đầu Prompt 2.3.

## Ngày 7 — Prompt 2.3: Backend xuất hóa đơn PDF

- **Trạng thái Prompt 2.3: HOÀN THÀNH KỸ THUẬT, CHỜ NGƯỜI DÙNG NGHIỆM THU.** Ngày 7 chưa được đánh dấu hoàn tất; không sửa giao diện thanh toán, schema/seed hoặc backend thanh toán, không bắt đầu Prompt 2.4.
- Bổ sung `org.apache.pdfbox:pdfbox:3.0.8` làm dependency PDF duy nhất. Đã tải từ Maven Central và build/test offline thành công sau khi cache dependency. PDFBox 3.0.8 là bản ổn định thuộc dòng 3.0 và tương thích Java 21 của dự án.
- Đóng gói Noto Sans static Regular/Bold v2.015 (`src/main/resources/fonts/*.ttf`, khoảng 844 KiB tổng cộng) cùng `OFL.txt` và attribution. Font được nhúng bằng `PDType0Font`, bao gồm ký tự tiếng Việt và `₫`; ký tự thiếu glyph làm tác vụ lỗi rõ ràng thay vì âm thầm mất nội dung. Giấy phép SIL Open Font License 1.1 cho phép phân phối font theo điều khoản kèm theo.
- Thêm `InvoicePdfService`, `InvoicePdfException`, `InvoicePdfMetadataRepository`, `InvoicePdfMetadataDao`, `InvoicePdfMetadata` và 9 unit test. API dùng cho Prompt 2.4: lấy `InvoiceDetails` qua `PaymentService.findInvoiceById(...)`, rồi gọi `InvoicePdfService.write(details, destination)`; `suggestedFileName(details)` tạo tên gợi ý an toàn. Service không phụ thuộc JavaFX, không tạo/thanh toán invoice và không ghi MySQL; DAO metadata chỉ đọc tên bàn/nhân viên hiện tại.
- PDF khổ A5 dọc, nền trắng/chữ đậm, ngày `dd/MM/yyyy HH:mm`, tiền tiếng Việt bằng `BigDecimal`. Chi tiết dùng tên/giá snapshot, số lượng và thành tiền trước khuyến mại; các tổng subtotal/discount/total/phương thức/tiền nhận/tiền thừa lấy nguyên trạng từ invoice. Hỗ trợ tổng 0 và cả `TRANSFER_SIMULATED`; không có mã giao dịch giả. Tên dài được xuống dòng theo glyph/chiều rộng; bảng lặp trên trang nội dung tiếp, hóa đơn nhiều trang có số trang và trang tổng kết riêng nếu tổng không còn vừa. Hóa đơn ghi rõ nội dung mô phỏng, không thay thế hóa đơn thuế.
- Chặn ghi đè tệp có sẵn; đích phải thuộc thư mục có sẵn/quyền ghi. Render vào tệp tạm cùng thư mục rồi tạo đích mới, kiểm tra kích thước và dọn tệp tạm/đích dở dang nếu lỗi. Không thêm FileChooser, mở hoặc in PDF.
- Unit test PDF: **9/9 PASS**, kiểm tra đọc ngược văn bản, glyph/font nhúng, tiền mặt có giảm, chuyển khoản không giảm, tổng 0, giá trị tối đa, dữ liệu sai/glyph thiếu, đường dẫn và không ghi đè, phân trang/nội dung dài. Integration test MySQL trong `InvoiceDaoIntegrationTest` xác nhận hóa đơn cũ vẫn dùng snapshot khi đổi tên/giá món và khuyến mại fixture; trước/sau xuất giữ nguyên cả chín fingerprint và fixture được dọn.
- Build/regression: `mvn -o clean compile` BUILD SUCCESS, 95 source files. `mvn -o test`: 158 tests, 86 PASS và 72 integration/UI skip, không lỗi. Full `mvn -o '-Dfoodmanagement.integrationTest=true' test`: lượt đầu gặp một lỗi selector UI thoáng qua ở `SalesUiIntegrationTest` (nút dòng chưa được tìm thấy); test class chạy riêng **9/9 PASS**, sau đó full suite chạy lại **158/158 PASS**, 0 skip/failure/error. Không sửa UI hoặc nới assertion. JavaFX unnamed-module warning và cảnh báo API deprecated sẵn có còn xuất hiện.
- Fingerprint JDBC chỉ đọc trước/sau lượt full integration thành công: cùng serializer với `InvoiceDaoIntegrationTest.snapshot()` — `SELECT * FROM <table> ORDER BY id`; mỗi ô cập nhật SHA-256 bằng null marker (1 byte), độ dài UTF-8 (4 byte big-endian), rồi giá trị `String.valueOf` UTF-8. Cả hai snapshot cùng tổng 144 dòng và toàn bộ hash:
  - `roles` 2 — `cffe0cd7ede14846f21c6e9920d5b40d3587b552cc8a62a9094ec63afcff7896`
  - `users` 4 — `9e67eff18749c7f895b2485a7ca12202b1cf6c73aeffbb8713e531a28cb3c468`
  - `restaurant_tables` 12 — `70d1e17401bd20c4240e1f45dc15dc8c82c7ff57cf1b31c8bf1e4b99d53460bd`
  - `categories` 5 — `a650ad0d10749e7f3b261154d226f0965d1040899395341f01993521098d1a72`
  - `promotions` 3 — `02277d9d30ad3a4e0bb55f04586b5aeac72796f60fbf7657c831d6ec05e766bf`
  - `foods` 24 — `ac8697d6544d217baeec4954aeb51655b0f83b1c5a7a43e074b613fd4fe3a8b2`
  - `orders` 33 — `7863715fd8249f728f4c0721700908022cc0371cc02f2cda8c6f81818384ff99`
  - `order_details` 31 — `431f51309a04c8c5ac3291198a7dcfb9b521778e9f3d843919b662d84e0b70b9`
  - `invoices` 30 — `8572ed63f73c8c963367ced539c8874bb2c0db7603cbe4df1c84b189915cf991`
- Các hash hiện khớp baseline Prompt 1 được ghi trong báo cáo phiên làm việc này. Prompt 2.2 có báo hash khác nhưng không lưu đủ hash/chi tiết serializer trong tài liệu repo để tái lập đối chiếu trực tiếp; không suy luận rằng dữ liệu giữa hai prompt chỉ giống nhau vì cùng 144 dòng. Không chạy `schema.sql`/`seed.sql` và không thay đổi dữ liệu demo.
- Đã render và xem trực quan hóa đơn thường có tiếng Việt/khuyến mại và hóa đơn giả định dài 10 trang; PDF mẫu/ảnh chỉ nằm trong thư mục `target/pdf-review/` đã ignore. Giới hạn dữ liệu: schema không lưu snapshot tên bàn và tên nhân viên, nên PDF truy xuất tên hiện tại; tổng discount chỉ có ở invoice, không phân bổ lại theo món. Thay đổi trước đó trong `REQUIREMENTS.md` được giữ nguyên; không commit/push.

## Ngày 7 — Prompt 2.4: Giao diện xem và xuất hóa đơn PDF

- **Trạng thái Prompt 2.4: HOÀN THÀNH KỸ THUẬT, CHỜ NGƯỜI DÙNG NGHIỆM THU.** Chỉ mở rộng trạng thái thanh toán thành công để xem và lưu PDF của hóa đơn vừa trả. Không triển khai lịch sử hóa đơn, không đánh dấu hoàn tất toàn bộ Ngày 7 và không bắt đầu Prompt 3/Ngày 8.
- Áp dụng `$unslop` cho JavaFX 21/FXML/CSS: giữ Warm Bistro Desktop, dùng màu giấy/ngà và màu nhấn nâu hiện có, chỉ thêm phân cấp gọn cho chi tiết hóa đơn/trạng thái PDF; không redesign POS hoặc thêm trang trí. Nội dung chi tiết nằm trong vùng cuộn, nút Đóng luôn nằm ở footer. Đã xem ảnh do JavaFX integration test chụp tại `target/ui-review/payment-success.png` và `target/ui-review/invoice-details.png`; không thấy clipping ngoài phần danh sách chi tiết được cuộn. Không phát hiện vấn đề thẩm mỹ cần chuyển sang `docs/ui-backlog.md`, nên không sửa backlog.
- Mở rộng `PaymentDialogController` và `payment.fxml` để xem mã hóa đơn/đơn hàng, bàn, thời điểm, nhân viên, dòng món với tên/đơn giá snapshot/số lượng/thành tiền, cùng các tổng và phương thức/tiền nhận/tiền thừa. Controller lấy chi tiết bằng `PaymentService.findInvoiceById(...)`; chỉ hiển thị số tiền lưu trong Invoice và `OrderDetail`, không tính lại khuyến mại hoặc tổng. `PaymentService` xác thực session, tài khoản còn hoạt động và role ADMIN/STAFF trước khi đọc. Tên bàn/nhân viên lấy từ metadata hiện thời vì schema không lưu snapshot lịch sử; nếu truy vấn metadata lỗi, hóa đơn vẫn hiển thị với trường metadata báo không khả dụng.
- Bổ sung `InvoicePdfExportActions` và `JavaFxInvoicePdfExportActions`; cập nhật `AppControllerFactory` để cấp `InvoicePdfService` và adapter cho controller. FileChooser mở trên JavaFX thread, dùng tên an toàn `suggestedFileName(...)` và bộ lọc PDF; hủy không làm gì. Truy vấn lại hóa đơn có kiểm tra quyền rồi gọi `InvoicePdfService.write(...)` trên `UiTaskRunner`, khóa thao tác xuất lặp trong khi chạy. Chuẩn hóa đuôi `.pdf`; service giữ nguyên quy tắc không ghi đè/tệp tạm. Thành công hiện thông báo cho phép chọn mở; `Desktop` API chỉ mở đúng tệp vừa lưu và chạy ngoài JavaFX thread. Lỗi ghi/mở PDF được báo riêng, không thay đổi trạng thái PAID hoặc tạo invoice mới.
- Tệp Prompt 2.4: thêm `src/main/java/com/foodmanagement/ui/InvoicePdfExportActions.java` và `JavaFxInvoicePdfExportActions.java`; mở rộng `src/main/java/com/foodmanagement/ui/controller/PaymentDialogController.java`, `src/main/java/com/foodmanagement/ui/AppControllerFactory.java`, `src/main/java/com/foodmanagement/service/InvoicePdfService.java`, `src/main/resources/fxml/payment.fxml`, `src/main/resources/css/app.css`, `src/test/java/com/foodmanagement/ui/SalesUiIntegrationTest.java`, `src/test/java/com/foodmanagement/ui/FxmlSmokeIntegrationTest.java`, `src/test/java/com/foodmanagement/ui/controller/PaymentDialogControllerTest.java` và mục tiến độ này. `docs/ui-backlog.md`, schema, seed và nội dung sẵn có trong `REQUIREMENTS.md` không bị sửa trong Prompt 2.4.
- `mvn -o clean compile`: BUILD SUCCESS, 97 source files. `mvn -o test`: 159 tests phát hiện, 87 PASS và 72 integration/UI test được skip theo cấu hình mặc định; 0 failure/error. `PaymentDialogControllerTest` 4/4 và `InvoicePdfServiceTest` 9/9 PASS. Full `mvn -o '-Dfoodmanagement.integrationTest=true' test`: **159/159 PASS**, không skip/failure/error; `SalesUiIntegrationTest` 9/9 và `FxmlSmokeIntegrationTest` 5/5 PASS. Có cảnh báo JavaFX unnamed module và API deprecated sẵn có.
- Kiểm thử JavaFX xác nhận ADMIN/CASH và STAFF/TRANSFER_SIMULATED xem đúng hóa đơn; PDF đọc lại được bằng PDFBox và có tiếng Việt; FileChooser được gọi trên JavaFX thread, metadata/PDF/open chạy ngoài thread; xuất lặp bị khóa; hủy lưu không tạo tệp; tệp cũ không bị ghi đè; lỗi đường dẫn và lỗi mở được báo mà hóa đơn vẫn PAID; không tạo invoice thứ hai; đóng dialog làm POS/bàn hoạt động trở lại. Adapter FileChooser/OS được thay bằng fake trong test, không phụ thuộc tương tác hệ điều hành.
- Theo dõi regression selector: một lượt `SalesUiIntegrationTest` trước đó gặp control của dòng chưa được materialize khi test tra selector; nguyên nhân quan sát được là đồng bộ với virtualized ListCell. Đã thêm chờ control hiện diện trước khi thực hiện thao tác và vẫn giữ assertion gốc; lượt chạy class riêng sau thay đổi 9/9 và full suite lượt này 159/159 PASS. Đây là giảm race đã quan sát, chưa kết luận mọi flakiness JavaFX đã được xử lý. Không tăng timeout tùy tiện hoặc bỏ assertion.
- Fingerprint JDBC chỉ đọc trước/sau full integration, dùng cùng serializer với `InvoiceDaoIntegrationTest.snapshot()` (`SELECT * ... ORDER BY id`, SHA-256 trên null marker, độ dài 4 byte big-endian và giá trị UTF-8). Cả hai lần đều **156 dòng**, hash giữ nguyên trên cả 9 bảng; không còn fixture test:
  - `roles` 2 — `cffe0cd7ede14846f21c6e9920d5b40d3587b552cc8a62a9094ec63afcff7896`
  - `users` 4 — `9e67eff18749c7f895b2485a7ca12202b1cf6c73aeffbb8713e531a28cb3c468`
  - `restaurant_tables` 12 — `70d1e17401bd20c4240e1f45dc15dc8c82c7ff57cf1b31c8bf1e4b99d53460bd`
  - `categories` 5 — `a650ad0d10749e7f3b261154d226f0965d1040899395341f01993521098d1a72`
  - `promotions` 3 — `02277d9d30ad3a4e0bb55f04586b5aeac72796f60fbf7657c831d6ec05e766bf`
  - `foods` 24 — `ac8697d6544d217baeec4954aeb51655b0f83b1c5a7a43e074b613fd4fe3a8b2`
  - `orders` 36 — `40735751d950f773608cccc675f722a41c882f7d5a138b601f7c2bc5f801eeb4`
  - `order_details` 38 — `0b51b4db25a2424440ff39aa380bb9ba61a98614cfebc98ce969e7e6738905ab`
  - `invoices` 32 — `8724154d51cd54fe9f47014025bc62cb17ce508ed3920d94ac67e38b6d18a4eb`
- Cảnh báo dữ liệu: snapshot hiện tại có 156 dòng, trong khi mục Prompt 2.3 ghi nhận 144 dòng (hiện orders 36/order_details 38/invoices 32; mục cũ ghi 33/31/30). Sai khác đã có trong fingerprint **trước** lượt integration Prompt 2.4 và toàn bộ snapshot giữ nguyên sau lượt chạy; không suy đoán nguyên nhân, không chạy schema/seed, không xóa/khôi phục dữ liệu. Vì vậy xác nhận được test không làm thay đổi baseline hiện tại, nhưng không khẳng định dữ liệu vẫn trùng baseline lịch sử Prompt 2.3.
- Không có công cụ điều khiển cửa sổ OS trong phiên này nên chưa thao tác smoke test thủ công; ảnh nêu trên là ảnh chụp tự động từ JavaFX integration test, không phải ảnh thao tác tay. Không commit/push. Git vẫn ở `main`, HEAD và local `origin/main` cùng `6f30197be3632d32bcffe2a1b7ae6cd715ba7e6a`; các thay đổi chờ nghiệm thu từ Prompt 2.1–2.3 và chỉnh sửa người dùng có trước trong `REQUIREMENTS.md` được giữ nguyên.

## Ngày 7 — Prompt 3: Review, kiểm tra an toàn và tổng kiểm thử

- **Trạng thái: REVIEW KỸ THUẬT HOÀN TẤT, CHỜ NGƯỜI DÙNG NGHIỆM THU. Chưa đánh dấu hoàn tất Ngày 7, chưa commit/push và chưa bắt đầu Prompt 4.** Không sửa schema/seed, không xóa/sửa dữ liệu MySQL, không thay đổi nghiệp vụ POS/khuyến mại.
- Điều tra dữ liệu chỉ đọc: Prompt 2.3 ghi 144 dòng (`orders` 33, `order_details` 31, `invoices` 30); trước và sau các lượt Prompt 3 là 156 dòng (`36/38/32`). Snapshot Prompt 3 trước/sau bằng nhau trên cả 9 bảng, theo đúng serializer JDBC SHA-256 đã ghi ở mục Prompt 2.4 (thứ tự PK `id`, null marker, độ dài UTF-8 4 byte big-endian, rồi giá trị UTF-8). Snapshot trước/sau Prompt 3 không chứng minh được lịch sử 144→156 đã được giải quyết.
- Các bản ghi hiện có ngoài dải seed: đơn 634 (bàn 1, actor 1, hiện PAID; mở 13/12/2026 22:12:35, hóa đơn 377 `INV-634`, chuyển khoản mô phỏng, tổng 20.000); đơn 635 (bàn 3, actor 2, OPEN, mở 13/12/2026 22:16:12); các đơn 1741 (bàn 1, OPEN, mở 14:58:34), 1742 (bàn 2, PAID, hóa đơn 378 `INV-1742`, tổng 78.500 từ subtotal 85.000 và giảm 6.500, thanh toán 15:06:26), 1743 (bàn 4, OPEN, mở 15:06:38). Chi tiết 969–975 gắn với các món seed và giá snapshot; hai hóa đơn hiện liên kết với 634 và 1742. Các bảng 1–4 là bàn seed. Không có dấu hiệu tên fixture `testday*` trong những bản ghi này.
- Các test tích hợp hiện tại dùng fixture bàn/tên ngẫu nhiên có tiền tố và teardown riêng; không tìm thấy fixture tồn dư sau full suite. Dấu hiệu hiện tại phù hợp với hoạt động ứng dụng trên bàn seed (có thể là thao tác tay hoặc smoke test), nhưng không có log thao tác bền vững hoặc snapshot theo từng dòng từ Prompt 2.3 để quy nguồn chính xác. Vì vậy nguyên nhân và ý định của người tạo các dòng vẫn **chưa xác định**; giữ nguyên toàn bộ dữ liệu, chờ người dùng xác nhận trước mọi đề xuất sửa/xóa.
- Review thanh toán: `PaymentService` kiểm tra ADMIN/STAFF và đọc lại tài khoản/role/active; DAO kiểm tra actor trong transaction, khóa bàn → đơn → chi tiết, kiểm tra đơn OPEN/đơn rỗng/đơn khác trên bàn/invoice đã tồn tại và so quote hiện tại trước khi ghi. Tiền dùng `BigDecimal`; UI không quyết định tổng; tiền mặt kiểm tra số nhận và tiền thừa, chuyển khoản dùng tổng server tính, hỗ trợ tổng 0. `uq_invoices_order` và `uq_invoices_number` cùng kiểm tra trạng thái ngăn thanh toán trùng. Runtime/SQL failures rollback; lỗi commit được UI đối soát bằng cách đọc invoice/order. Invoice number `INV-<orderId>` có kiểm tra UNIQUE; xung đột mã khác đơn sẽ thất bại an toàn, không có xung đột hiện tại.
- Review locking: `InvoiceDao` dùng `READ_COMMITTED` và cùng thứ tự bàn → đơn → chi tiết như mutation đơn; test bao phủ trả trùng, rollback và thanh toán song song với sửa/hủy. Thay đổi giá món không sửa `unit_price` snapshot của món đã gọi; giá/khuyến mại hiện tại được đọc trong một truy vấn pricing snapshot có `CURRENT_TIMESTAMP`, nên tính toán hóa đơn nhất quán theo snapshot của truy vấn mà không cần khóa thêm food/promotion. Cập nhật promotion sau truy vấn không làm thay đổi snapshot hóa đơn đang xử lý; không có bằng chứng về deadlock hoặc race gây dữ liệu lệch, nên không thêm khóa/isolation/schema.
- Review UI/controller: payment dialog chặn đóng trong lúc thanh toán/đối soát; luồng xem chi tiết/PDF có sequence để bỏ callback cũ. Phát hiện và sửa lỗi callback xuất/mở PDF có thể chạm node hoặc hiện alert sau khi dialog đóng: `onHidden` nay vô hiệu hóa `pdfExportSequence` và `pdfOpenSequence`. Controller vẫn lớn và gánh nhiều trạng thái dialog; không refactor diện rộng cuối ngày, có thể đánh giá tách trách nhiệm trong backlog kỹ thuật Ngày 10.
- Review JavaFX synchronization: `SalesUiIntegrationTest` và `FxmlSmokeIntegrationTest` dùng JavaFX pulse thay polling bằng `Thread.sleep`; selector dòng món vẫn gắn ID chi tiết, chờ control được materialize và giữ nguyên assertion. FXML smoke thay sleep cố định bằng barrier của `UiTaskRunner`, đồng thời đợi kết quả dialog trước truy vấn fixture. Helper tương tự trong `PromotionUiIntegrationTest` cũng chuyển sang pulse; hiện không còn `Thread.sleep` trong test UI. Chạy `SalesUiIntegrationTest` ba lượt Maven độc lập: lượt 1 **11/11 PASS**, lượt 2 **11/11 PASS**, lượt 3 **11/11 PASS**; đây là chưa tái hiện flakiness trong ba lượt này, không khẳng định tuyệt đối đã hết race.
- Bổ sung 3 test: hai regression đóng payment dialog khi xuất PDF/đang mở PDF và một test hai export đồng thời cùng đích, xác nhận đúng một export thắng, file PDF đọc được và không còn `.tmp`. Test cạnh tranh cùng đường dẫn PASS.
- Review PDF: PDFBox 3.0.8; Noto Sans Regular/Bold được nhúng và có OFL/attribution; dữ liệu invoice/line snapshot được in từ DB, không tính lại promotion hoặc chia discount theo món; metadata tên bàn/nhân viên là tên hiện tại vì schema không lưu snapshot lịch sử. Renderer wrap tên món, lặp header trang tiếp theo, trang tổng kết khi cần; đích dùng `CREATE_NEW`, tệp tạm cùng thư mục và cleanup. `Desktop.open` nhận đúng `Path`, không gọi shell. Hệ điều hành không được mở PDF thật trong test vì adapter được giả lập.
- Review ảnh tự động JavaFX theo `$unslop`: Warm Bistro Desktop được giữ nguyên; ảnh tiền mặt/chuyển khoản, trạng thái thành công và chi tiết hóa đơn cho thấy tổng/nút hành động đọc được, nội dung dài cuộn được và footer Đóng vẫn hiện. Không phát hiện clipping tái hiện trong ảnh cuối, không thêm mục `docs/ui-backlog.md`. Chưa thao tác smoke test bằng cửa sổ OS; cần người dùng kiểm tra thủ công trước nghiệm thu giao diện.
- Kiểm tra toàn vẹn DB chỉ đọc: số đếm bất thường đều 0 cho invoice trùng order/mã, invoice mồ côi hoặc gắn đơn chưa PAID, đơn PAID thiếu invoice, nhiều đơn OPEN trên bàn, chi tiết mồ côi, tổng tiền/tiền nhận/thừa không hợp lệ, chuyển khoản nhận/thừa sai và subtotal lệch tổng các dòng snapshot. Các FK, UNIQUE, CHECK kỳ vọng cho `orders`, `order_details`, `invoices` đều còn.
- Build/test cuối sau thay đổi Prompt 3: `mvn -o clean compile` **BUILD SUCCESS** (97 main sources); `mvn -o test` **162 test, 88 PASS, 74 integration/UI SKIP đúng do không bật flag, 0 failure/error**; `mvn -o '-Dfoodmanagement.integrationTest=true' test` **162/162 PASS, 0 skip/failure/error**. Nhóm riêng: `PaymentServiceTest` 3/3, `InvoiceDaoIntegrationTest` 8/8, `InvoicePdfServiceTest` 10/10, `PaymentDialogControllerTest` 4/4, `FxmlSmokeIntegrationTest` 5/5; Sales UI ba lượt như trên. Full suite hoàn tất lại sau khi đổi helper promotion.
- `git diff --check` sạch (chỉ cảnh báo chuẩn hóa LF/CRLF). `main` ở HEAD `6f30197be3632d32bcffe2a1b7ae6cd715ba7e6a`, bằng local `origin/main`; không fetch/commit/push. Các sửa đổi Prompt 2.1–2.4 và chỉnh sửa người dùng có trước trong `REQUIREMENTS.md` vẫn còn nguyên. Cảnh báo môi trường còn JavaFX unnamed-module và API deprecated sẵn có. Mức sẵn sàng kỹ thuật cho Prompt 4: **có**, nhưng nghiệm thu cuối Ngày 7 còn phụ thuộc xác nhận dữ liệu lịch sử và kiểm tra UI thủ công của người dùng.

## Ngày 7 — Prompt 4: Nghiệm thu và hoàn tất

- **Trạng thái: HOÀN TẤT, PASS WITH WARNINGS.** Người dùng xác nhận nghiệm thu Prompt 3, hoàn tất checklist thủ công đăng nhập → POS/gọi món → thanh toán tiền mặt/tiền thừa → chuyển khoản mô phỏng → xem/lưu/mở PDF → kiểm tra trạng thái bàn. Đây là xác nhận của người dùng; Codex không trực tiếp điều khiển cửa sổ hệ điều hành.
- Người dùng xác nhận hai lần thanh toán thử khoảng 14:58 và 15:06 ngày 14/12/2026 là thao tác có chủ ý và chấp nhận giữ dữ liệu hiện có. Baseline Prompt 2.3 là 144 dòng; Prompt 3 là 156 dòng; baseline trước kiểm thử Prompt 4 sau thao tác nghiệm thu là **163 dòng**. Việc xác nhận hai giao dịch không truy nguồn toàn bộ 12 dòng chênh lệch lịch sử; không xóa/sửa dữ liệu để khớp baseline cũ.
- Chụp snapshot JDBC read-only trước và sau test bằng cùng serializer `InvoiceDaoIntegrationTest.snapshot()`: `SELECT * FROM <table> ORDER BY id`; SHA-256 trên null marker, độ dài UTF-8 4 byte big-endian, rồi chuỗi UTF-8 của giá trị. Cả hai snapshot là 163 dòng và hash trên cả 9 bảng giữ nguyên:
  - `roles` 2 — `cffe0cd7ede14846f21c6e9920d5b40d3587b552cc8a62a9094ec63afcff7896`
  - `users` 4 — `9e67eff18749c7f895b2485a7ca12202b1cf6c73aeffbb8713e531a28cb3c468`
  - `restaurant_tables` 12 — `70d1e17401bd20c4240e1f45dc15dc8c82c7ff57cf1b31c8bf1e4b99d53460bd`
  - `categories` 5 — `a650ad0d10749e7f3b261154d226f0965d1040899395341f01993521098d1a72`
  - `promotions` 3 — `02277d9d30ad3a4e0bb55f04586b5aeac72796f60fbf7657c831d6ec05e766bf`
  - `foods` 24 — `ac8697d6544d217baeec4954aeb51655b0f83b1c5a7a43e074b613fd4fe3a8b2`
  - `orders` 38 — `67e20d69283b0c8039048470a11330923fd89fd6868828660899736e7856933f`
  - `order_details` 41 — `2fffde04d86d2ca9ddb74a25d184dd1d6b403dbf12d6ebcd1fae5e73eba5aef7`
  - `invoices` 34 — `97358dda08182e4b9f527aee5c3938efb85062b9f606c0b1c85a670d827f3fb8`
- Truy vấn integrity read-only trước/sau test đều sạch: invoice trùng order/mã, invoice mồ côi, invoice thuộc đơn chưa PAID, đơn PAID thiếu invoice, nhiều đơn OPEN trên một bàn, order_detail mồ côi, tiền/tổng sai, chuyển khoản nhận/thừa sai và subtotal lệch dòng snapshot đều **0**. FK/UNIQUE/CHECK yêu cầu còn đủ. Không chạy `schema.sql` hoặc `seed.sql`.
- Kiểm thử cuối: `mvn -o clean compile` BUILD SUCCESS với 97 source files; `mvn -o test` phát hiện 162, 88 chạy PASS và 74 integration/UI skip đúng do property mặc định; `mvn -o '-Dfoodmanagement.integrationTest=true' test` **162/162 PASS, 0 failure/error/skip**. Các nhóm Prompt 3 đã chạy riêng và ba lượt Sales UI đều 11/11 như ghi ở trên.
- Tài liệu cập nhật: `README.md`, `PLAN.md`, mục Prompt 4 này, một dòng trạng thái Ngày 7 trong `REQUIREMENTS.md`, `docs/architecture.md`, `docs/erd.md`, `docs/usecase.md`, `docs/ui-backlog.md`. Kế hoạch Ngày 8 dashboard/lịch sử/thống kê, Ngày 9 AI, Ngày 10 polish/tổng test và Ngày 11 tài liệu/đóng gói được giữ nguyên. Không đổi schema/seed, không thêm feature, không redesign/refactor.
- Giới hạn còn lại: dữ liệu lịch sử trước Prompt 3 không có snapshot theo dòng để quy nguồn chính xác; người dùng đã chấp nhận baseline hiện tại. PDF không phải hóa đơn thuế; tên bàn/nhân viên là tên hiện thời; discount lưu ở tổng invoice. Cảnh báo JavaFX unnamed module, API deprecated và một số mục DPI/keyboard/UI polish còn trong backlog Ngày 10.
- `REQUIREMENTS.md` còn thay đổi rewrite có trước của người dùng; cập nhật trạng thái Ngày 7 nằm trong cùng vùng diff với phần rewrite nên file được giữ ngoài index/commit, không hoàn tác. Không đưa cấu hình DB, `target`, PDF hoặc ảnh test vào Git; font Noto Sans đi cùng `OFL.txt` và attribution.

## Ngày 8 — Prompt 2.1, tạm dừng ở bước môi trường kiểm thử

- Người dùng xác nhận ADMIN và STAFF được xem toàn bộ lịch sử, chi tiết và xuất lại PDF. Thống kê doanh thu toàn cửa hàng dành cho ADMIN. Doanh thu món dùng giá trị trước giảm giá; bộ lọc ngày dùng múi giờ Asia/Ho_Chi_Minh.
- Baseline trước triển khai khớp Prompt 1, gồm 9 bảng và 163 dòng. `food_management_test` không hiển thị với tài khoản hiện tại. MySQL từ chối lệnh tạo database kiểm thử với tài khoản ứng dụng. Chưa khởi tạo schema hoặc seed ở bất kỳ database nào.
- Đã bổ sung cấu hình mẫu, công cụ khởi tạo chỉ cho database kiểm thử mới và kiểm tra URL cùng `SELECT DATABASE()` trên mọi kết nối integration qua `DatabaseConnection`. Thiếu cấu hình hoặc sai database sẽ dừng, không dùng cấu hình ứng dụng thay thế.
- Công cụ kiểm tra script `--validate` thành công mà không kết nối MySQL. Build offline thành công. Test mặc định có 165 test, 91 thành công, 74 bỏ qua, 0 lỗi hoặc thất bại. Ba test mới kiểm tra cơ chế chặn.
- Fingerprint SHA-256 của cả 9 bảng sau build/test khớp trước triển khai và baseline Prompt 1. Không phát sinh dữ liệu trên database chính.
- Chưa chạy integration suite vì môi trường riêng chưa sẵn sàng. Cần quản trị viên cấp tài khoản/quyền cho database kiểm thử và cấu hình cục bộ theo README.
- Chưa triển khai backend lịch sử, chi tiết và xuất lại PDF. Prompt 2.1 chưa hoàn tất. Chưa bắt đầu Prompt 2.2. Không thay đổi schema, seed, giao diện hoặc `REQUIREMENTS.md`.

## Ngày 8 — Prompt 2.1.1 hoàn thành backend lịch sử hóa đơn

- Quản trị viên đã tạo database kiểm thử riêng. Xác minh kết nối bằng tài khoản `food_test`, không có quyền toàn cục hiển thị. Database ban đầu không có bảng, routine, event hoặc trigger. `--initialize-empty` khởi tạo 9 bảng và seed trên database kiểm thử.
- Guard kiểm tra URL, database thực tế và từ chối tài khoản root. Test cũ chuyển điều kiện cấu hình sang file kiểm thử. Cấu hình ứng dụng và schema/seed gốc giữ nguyên.
- Regression trước triển khai đạt 165/165. Backend bổ sung tìm kiếm chuỗi thường, lọc ngày theo giờ Việt Nam và phương thức, phân trang có thứ tự ổn định, chi tiết hóa đơn PAID và xuất lại PDF qua dịch vụ Ngày 7. ADMIN và STAFF đều được đọc toàn bộ lịch sử sau khi kiểm tra tài khoản.
- Dữ liệu món và tổng tiền lấy từ snapshot đã lưu. Tên bàn và nhân viên là tên hiện tại do schema chưa lưu snapshot riêng.
- `mvn -o clean compile` thành công với 104 source. `mvn -o test` có 94 PASS, 76 SKIPPED, 0 FAIL/ERROR. `mvn -o '-Dfoodmanagement.integrationTest=true' test` đạt 170/170 PASS, 0 SKIPPED. Hai integration test lịch sử mới kiểm tra lọc, phân trang, quyền, snapshot và PDF.
- Sau regression, database kiểm thử còn 9 bảng, 141 dòng theo seed, 30 hóa đơn PAID và không có hóa đơn liên kết đơn sai trạng thái. Fingerprint SHA-256 của cả 9 bảng database chính khớp trước triển khai và Prompt 1, giữ nguyên 163 dòng.
- Còn cảnh báo JavaFX unnamed module và API deprecated đã có. Prompt 2.1 hoàn thành, sẵn sàng Prompt 2.2 sau review. Chưa triển khai giao diện, Dashboard, thống kê hoặc AI.

## Ngày 8 — Prompt 2.2 giao diện lịch sử hóa đơn

**Kết luận PASS WITH WARNINGS.** Chức năng và regression tự động đạt. Chưa nghiệm thu thủ công trên máy người dùng và chưa kiểm tra DPI 125%.

- Áp dụng `$unslop` cho JavaFX, FXML và CSS hiện có. Giữ Warm Bistro Desktop, dùng IconFactory, màu và typography hiện hành. Đã xem ảnh chụp JavaFX ở kích thước thông thường và 1000×600, điều chỉnh cột thao tác để nhãn hiển thị đầy đủ.
- Sidebar mở lịch sử cho ADMIN và STAFF. Bộ lọc mã, ngày và phương thức dùng Service, hỗ trợ Enter, xóa bộ lọc và phân trang tại database với 20 dòng mỗi trang. Làm mới chuyển về trang hợp lệ khi số kết quả giảm.
- Dialog hiển thị thông tin thanh toán, snapshot món và giá, ghi chú và tổng đã lưu. Tiền khách đưa và tiền thừa chỉ hiển thị cho tiền mặt. Tên bàn và nhân viên là nhãn hiện tại theo schema.
- Xuất PDF qua dịch vụ hiện có, hỗ trợ hủy và từ chối ghi đè. Truy vấn và xuất chạy ngoài luồng JavaFX. Màn hình xử lý lỗi kết nối, phiên và hóa đơn không tồn tại, bỏ kết quả khi view đã rời scene.
- Route kiểm tra vai trò, Service xác minh phiên và tài khoản còn quyền. STAFF xem và xuất được hóa đơn của nhân viên khác. Không có thao tác sửa hoặc xóa.
- `mvn -o clean compile` thành công với 107 source. `mvn -o test` đạt 100 PASS, 0 FAIL, 0 ERROR, 76 SKIPPED. `mvn -o '-Dfoodmanagement.integrationTest=true' test` đạt 176 PASS, 0 FAIL, 0 ERROR, 0 SKIPPED.
- Sáu test JavaFX mới kiểm tra điều hướng, bộ lọc, phân trang, chi tiết, xuất/hủy PDF, không ghi đè, lỗi phiên, truy vấn cũ và kích thước nhỏ. PDF thật được tạo trong thư mục tạm với metadata kiểm thử. Hộp chọn tệp và mở ứng dụng hệ thống được thay bằng adapter kiểm thử. FXML smoke và integration MySQL đều đạt. Guard bắt buộc `food_management_test` và tài khoản không phải root.
- Fingerprint trước và sau trùng cả 9 bảng. Database chính giữ nguyên 163 dòng, 34 hóa đơn, 34 đơn PAID, 4 đơn OPEN và doanh thu 2.247.000 VNĐ. Đối chiếu bằng giao dịch chỉ đọc.

| Bảng | Số dòng | SHA-256 trước và sau |
| --- | ---: | --- |
| roles | 2 | `cffe0cd7ede14846f21c6e9920d5b40d3587b552cc8a62a9094ec63afcff7896` |
| users | 4 | `9e67eff18749c7f895b2485a7ca12202b1cf6c73aeffbb8713e531a28cb3c468` |
| restaurant_tables | 12 | `70d1e17401bd20c4240e1f45dc15dc8c82c7ff57cf1b31c8bf1e4b99d53460bd` |
| categories | 5 | `a650ad0d10749e7f3b261154d226f0965d1040899395341f01993521098d1a72` |
| promotions | 3 | `02277d9d30ad3a4e0bb55f04586b5aeac72796f60fbf7657c831d6ec05e766bf` |
| foods | 24 | `ac8697d6544d217baeec4954aeb51655b0f83b1c5a7a43e074b613fd4fe3a8b2` |
| orders | 38 | `67e20d69283b0c8039048470a11330923fd89fd6868828660899736e7856933f` |
| order_details | 41 | `2fffde04d86d2ca9ddb74a25d184dd1d6b403dbf12d6ebcd1fae5e73eba5aef7` |
| invoices | 34 | `97358dda08182e4b9f527aee5c3938efb85062b9f606c0b1c85a670d827f3fb8` |

### Tệp Prompt 2.2

- Sửa `src/main/java/com/foodmanagement/Main.java`, `ui/AppControllerFactory.java`, `ui/IconFactory.java`, `ui/UiTaskRunner.java`, `ui/controller/MainController.java` trong cùng cây Java.
- Thêm `ui/InvoiceHistoryPresentation.java`, `ui/controller/InvoiceHistoryController.java`, `ui/controller/InvoiceHistoryDetailController.java` trong cây Java trên.
- Sửa `src/main/resources/css/app.css`, `src/main/resources/fxml/main.fxml`. Thêm `invoice-history.fxml` và `invoice-history-detail.fxml` trong thư mục fxml.
- Thêm `src/test/java/com/foodmanagement/ui/InvoiceHistoryUiTest.java`. Cập nhật `PROGRESS.md` và `docs/ui-backlog.md`.
- Các thay đổi từ Prompt 2.1.1 và `REQUIREMENTS.md` của người dùng được giữ nguyên. Không commit hoặc push.

### Nghiệm thu thủ công

Chạy `mvn -o javafx:run` từ thư mục dự án với JDK 21 và MySQL đang hoạt động.

- [ ] Đăng nhập ADMIN, mở Lịch sử hóa đơn.
- [ ] Tìm mã, lọc ngày và phương thức, xóa bộ lọc, chuyển trang.
- [ ] Mở chi tiết, xuất và mở PDF bằng ứng dụng hệ thống.
- [ ] Kiểm tra tiếng Việt, tên món, số lượng và tổng tiền.
- [ ] Đăng nhập STAFF, xem hóa đơn của nhân viên khác.
- [ ] Quay lại Bán hàng và các màn hình cũ phù hợp vai trò.

Còn cảnh báo JavaFX unnamed module, API deprecated và unchecked. Kiểm tra chuột, bàn phím, DPI và hộp thoại hệ thống cần người dùng xác nhận. Sẵn sàng review Prompt 2.2. Chưa bắt đầu Prompt 2.3.

## Ngày 8 — Prompt 2.3 backend thống kê

**PASS WITH WARNINGS.** Người dùng xác nhận đã nghiệm thu thủ công Prompt 2.2 và cho phép triển khai backend thống kê.

- `StatisticsService` kiểm tra phiên và đọc lại tài khoản, vai trò ADMIN trong database. STAFF bị từ chối. Khi tài khoản bị khóa hoặc đổi vai trò, phiên cũ bị kết thúc. Quyền lịch sử hóa đơn giữ nguyên.
- `StatisticsDao` và `StatisticsRepository` tổng hợp bằng SQL có tham số trong transaction chỉ đọc REPEATABLE READ. Các nhóm chỉ số dùng cùng snapshot. Chỉ tính hóa đơn gắn đơn PAID, có dòng món, subtotal khớp giá dòng và số tiền/phương thức hợp lệ.
- Doanh thu thực tế lấy tổng `total_amount`, trước giảm lấy `subtotal`, giảm giá lấy `discount_amount`. Trung bình chia cho số hóa đơn và làm tròn HALF_UP đến hai chữ số. Số món là tổng quantity.
- Giá trị bán món lấy `unit_price × quantity` trước giảm giá cấp hóa đơn. Nhóm theo `food_id`, lấy tên snapshot mới nhất trong kỳ và không lọc món đã ngừng bán. Xếp theo số lượng, giá trị và ID.
- Khoảng ngày bao gồm hai đầu theo Asia/Ho_Chi_Minh. SQL dùng `paid_at >= start` và `paid_at < end + 1 ngày`. DATETIME lưu giờ địa phương, không chuyển múi giờ lần nữa. Tối đa 366 ngày. Service bổ sung ngày/tháng và phương thức trống bằng 0.
- API `report(period, granularity)` mặc định top 5. Overload thứ ba nhận giới hạn 1–100. `today(granularity, topLimit)` và `currentMonth(granularity, topLimit)` dùng đồng hồ giờ Việt Nam.
- `mvn -o clean compile` thành công với 117 source. `mvn -o test` có 104 PASS, 0 FAIL, 0 ERROR, 78 SKIPPED. `mvn -o '-Dfoodmanagement.integrationTest=true' test` đạt 182 PASS, 0 FAIL, 0 ERROR, 0 SKIPPED.
- Bổ sung 4 unit test và 2 integration test thống kê. Fixture kiểm tra số tiền trùng nhau, nhiều dòng món, trạng thái, biên ngày/tháng/năm, snapshot, thứ hạng và quyền. Integration dùng food_management_test với food_test, guard vẫn bật. Sau chạy còn 141 dòng seed và không còn fixture thống kê.
- Đối chiếu API với SQL độc lập trên database chính trong giao dịch chỉ đọc. Kỳ 10/11/2026–14/12/2026 có 34 hóa đơn, 55 món, trước giảm 2.263.000 VNĐ, giảm 16.000 VNĐ, doanh thu 2.247.000 VNĐ, trung bình 66.088,24 VNĐ. Tiền mặt 24 hóa đơn, 1.648.500 VNĐ. Chuyển khoản 10 hóa đơn, 598.500 VNĐ.
- Ngày 15/12/2026 theo giờ Việt Nam có 0 hóa đơn, doanh thu 0. Tháng 12/2026 có 13 hóa đơn, doanh thu 1.022.000 VNĐ.

| Top món | Số lượng | Giá trị trước giảm (VNĐ) |
| --- | ---: | ---: |
| Bánh flan | 7 | 140.000 |
| Gỏi cuốn tôm thịt | 5 | 175.000 |
| Trà đào cam sả | 4 | 140.000 |
| Nước suối | 4 | 60.000 |
| Bò lúc lắc | 3 | 285.000 |

Fingerprint SHA-256 trước và sau trùng nhau. Database chính giữ 163 dòng, 34 hóa đơn, 34 đơn PAID và 4 đơn OPEN.

| Bảng | Số dòng | SHA-256 trước và sau |
| --- | ---: | --- |
| roles | 2 | `cffe0cd7ede14846f21c6e9920d5b40d3587b552cc8a62a9094ec63afcff7896` |
| users | 4 | `9e67eff18749c7f895b2485a7ca12202b1cf6c73aeffbb8713e531a28cb3c468` |
| restaurant_tables | 12 | `70d1e17401bd20c4240e1f45dc15dc8c82c7ff57cf1b31c8bf1e4b99d53460bd` |
| categories | 5 | `a650ad0d10749e7f3b261154d226f0965d1040899395341f01993521098d1a72` |
| promotions | 3 | `02277d9d30ad3a4e0bb55f04586b5aeac72796f60fbf7657c831d6ec05e766bf` |
| foods | 24 | `ac8697d6544d217baeec4954aeb51655b0f83b1c5a7a43e074b613fd4fe3a8b2` |
| orders | 38 | `67e20d69283b0c8039048470a11330923fd89fd6868828660899736e7856933f` |
| order_details | 41 | `2fffde04d86d2ca9ddb74a25d184dd1d6b403dbf12d6ebcd1fae5e73eba5aef7` |
| invoices | 34 | `97358dda08182e4b9f527aee5c3938efb85062b9f606c0b1c85a670d827f3fb8` |

### Tệp Prompt 2.3

- Thêm `StatisticsRepository.java`, `StatisticsDao.java` trong `src/main/java/com/foodmanagement/dao` và `StatisticsService.java` trong thư mục service.
- Thêm `StatisticsPeriod.java`, `StatisticsGranularity.java`, `RevenueOverview.java`, `RevenuePoint.java`, `PaymentStatistics.java`, `BestSellingFood.java`, `StatisticsReport.java` trong thư mục model.
- Thêm `src/test/java/com/foodmanagement/service/StatisticsServiceTest.java` và `src/test/java/com/foodmanagement/dao/StatisticsIntegrationTest.java`.
- Sửa `PROGRESS.md` và `docs/architecture.md`. Giữ các thay đổi trước đó và `REQUIREMENTS.md` của người dùng.

### Giới hạn

- Mỗi báo cáo thực hiện bốn truy vấn tổng hợp trong cùng snapshot. Truy vấn kiểm tra subtotal và xếp tên món có chi phí theo số dòng trong kỳ. EXPLAIN truy vấn lọc tháng trên dữ liệu hiện tại chọn `idx_invoices_paid_at`. Chưa đo tải lớn.
- Chưa triển khai UI, biểu đồ hoặc Dashboard. Không thay đổi schema, seed, cấu hình hoặc dữ liệu chính. Không commit hay push. HEAD vẫn là `653e09b`.
- Còn cảnh báo JavaFX unnamed module và API deprecated/unchecked từ mã hiện có. Sẵn sàng review trước Prompt 2.4. Chưa bắt đầu Prompt 2.4.

## Ngày 8 — Prompt 2.4 giao diện thống kê

**PASS WITH WARNINGS.** Giao diện và kiểm thử tự động hoàn thành. Nghiệm thu thủ công còn chờ người dùng.

- Áp dụng `$unslop` với Warm Bistro Desktop, CSS và IconFactory hiện có. Tiêu đề và bộ lọc nằm trên KPI, tiếp theo là biểu đồ doanh thu, phương thức thanh toán và top 5. Hai vùng cuối đặt cạnh nhau khi đủ rộng.
- Mặc định tháng hiện tại và nhóm ngày theo giờ Việt Nam. Hỗ trợ hôm nay, tháng này, khoảng tùy chọn tối đa 366 ngày, nhóm ngày/tháng và làm mới. Kỳ sai hoặc truy vấn lỗi xóa báo cáo cũ.
- KPI gồm doanh thu thực tế, số hóa đơn, giảm giá và trung bình. Thông tin phụ gồm doanh thu trước giảm và số lượng món. LineChart giữ mọi điểm và có tooltip. PieChart chỉ hiển thị khi có doanh thu, kèm số hóa đơn và tỷ trọng. Bảng giữ thứ tự món từ Service và chú thích giá trị trước giảm.
- ADMIN truy cập qua sidebar và kiểm tra tại Service. STAFF không thấy mục và bị từ chối khi tạo controller. Lịch sử hóa đơn vẫn dành cho ADMIN và STAFF. Tác vụ chạy nền, bỏ kết quả cũ và kết quả của view đã đóng.
- Đã chụp giao diện JavaFX dùng dữ liệu thật ở kích thước 1360×780 và 1000×600. Đã sửa bố cục khi thu hẹp và màu biểu đồ thanh toán. Ảnh nằm trong `target/ui-review` và có thể bị xóa khi chạy clean.
- Đối chiếu chỉ đọc từ 10/11/2026 đến 14/12/2026 cho subtotal 2.263.000 VNĐ, giảm 16.000 VNĐ, doanh thu 2.247.000 VNĐ, 34 hóa đơn, trung bình 66.088,24 VNĐ và 55 món. Tiền mặt có 24 hóa đơn với 1.648.500 VNĐ, chuyển khoản có 10 hóa đơn với 598.500 VNĐ. Top 5 khớp Prompt 2.3. Ngày 15/12 có doanh thu 0, tháng 12 có 1.022.000 VNĐ.
- Fingerprint SHA-256 của cả 9 bảng chính khớp trước và sau. Giữ nguyên 163 dòng, 34 hóa đơn, 34 đơn PAID và 4 đơn OPEN.
- `mvn -o clean compile` thành công với 118 source. `mvn -o test` có 109 PASS, 78 SKIPPED, 0 FAIL/ERROR. `mvn -o '-Dfoodmanagement.integrationTest=true' test` có 187 PASS, 0 SKIPPED, 0 FAIL/ERROR. Guard chỉ cho phép database kiểm thử và tài khoản không phải root.
- Năm test JavaFX mới kiểm tra quyền, mặc định và bộ lọc, nhóm, KPI, biểu đồ, bảng, trạng thái rỗng và tổng bằng 0, lỗi kết nối, phiên hết hiệu lực hoặc quyền thay đổi, làm mới, bố cục hẹp và kết quả bất đồng bộ đến muộn. FXML smoke và regression màn hình cũ đều đạt khi bật integration.

### Tệp Prompt 2.4

- Thêm `src/main/java/com/foodmanagement/ui/controller/StatisticsController.java`, `src/main/resources/fxml/statistics.fxml` và `src/test/java/com/foodmanagement/ui/StatisticsUiTest.java`.
- Sửa `Main.java`, `AppControllerFactory.java`, `IconFactory.java`, `MainController.java`, `main.fxml` và `app.css` để đăng ký route, sidebar và giao diện.
- Sửa `PROGRESS.md`, `docs/architecture.md` và `docs/ui-backlog.md`.

### Giới hạn và nghiệm thu

- Còn cảnh báo JavaFX unnamed module, API deprecated và unchecked trong mã hiện có. DPI 125%, thao tác bàn phím và mật độ biểu đồ với 366 ngày cần xem thêm trong đợt tinh chỉnh.
- Không sửa schema, seed, cấu hình chính hay REQUIREMENTS.md. Không triển khai Dashboard, chatbot hoặc xuất báo cáo. Không commit hoặc push. HEAD vẫn là `653e09b`.
- Sẵn sàng để người dùng review Prompt 2.4. Chưa bắt đầu Prompt 2.5.

## Ngày 8 — Prompt 2.5 Dashboard ADMIN và STAFF

**PASS WITH WARNINGS.** Người dùng đã nghiệm thu thủ công Prompt 2.4. Dashboard hoàn thành kiểm thử tự động, chờ nghiệm thu thủ công.

- Mở rộng tuyến Tổng quan trước đây được dựng trong `MainController`. Dashboard mới dùng FXML, CSS và IconFactory hiện có theo hướng Warm Bistro Desktop của `$unslop`.
- ADMIN thấy doanh thu hôm nay và tháng, hóa đơn hôm nay, đơn đang mở, biểu đồ 7 ngày, tình trạng phục vụ, top 5 món tháng và 5 hóa đơn gần nhất. Nút nhanh mở Bán hàng, Quản lý bàn, Lịch sử hóa đơn và Thống kê.
- STAFF thấy bàn trống, đang phục vụ, ngừng hoạt động, đơn đang mở và hóa đơn gần nhất. Nút nhanh mở Bán hàng và Lịch sử hóa đơn. Nhánh STAFF không gọi StatisticsService và không nhận DTO doanh thu hoặc top món.
- `DashboardDao` tổng hợp trạng thái bàn và số đơn OPEN trong một truy vấn chỉ đọc. `DashboardService` xác minh tài khoản, vai trò qua SalesAccess, dùng InvoiceHistoryService và StatisticsService theo quyền. Báo cáo tháng cung cấp cả KPI hôm nay và top món. Khi tuần đi qua tháng trước, Service đọc thêm các ngày còn thiếu.
- Tải nền qua UiTaskRunner. Làm mới xóa dữ liệu cũ, bỏ callback của view đã rời màn hình và chặn dữ liệu khi phiên thay đổi. Không polling.

### Đối chiếu database chính

Đọc lúc 15/12/2026 theo giờ Việt Nam. Bàn trống 8, đang phục vụ 4, ngừng hoạt động 0, đơn OPEN 4. Không có bàn ngừng hoạt động còn đơn OPEN.

| Chỉ số | Giá trị |
| --- | ---: |
| Doanh thu hôm nay | 0 VNĐ |
| Hóa đơn hôm nay | 0 |
| Doanh thu tháng 12 | 1.022.000 VNĐ |
| 09/12 | 110.000 VNĐ |
| 10/12–13/12 | 0 VNĐ mỗi ngày |
| 14/12 | 244.000 VNĐ |
| 15/12 | 0 VNĐ |

Top tháng gồm Bánh flan 5, Bò lúc lắc 2, Phở bò 2, Bún bò Huế 2 và Cơm chiên dương châu 2. Năm hóa đơn gần nhất theo thứ tự là INV-2025, INV-2024, INV-1742, INV-634 và DEMO-2026-0101.

Fingerprint SHA-256 của cả 9 bảng khớp trước và sau. Các giá trị trùng bảng fingerprint ở Prompt 2.3. Database chính giữ 163 dòng, 34 hóa đơn, 34 đơn PAID, 4 đơn OPEN và tổng doanh thu 2.247.000 VNĐ.

### Kiểm thử và tệp

- `mvn -o clean compile` thành công với 124 source. `mvn -o test` có 120 PASS, 80 SKIPPED, 0 FAIL/ERROR. `mvn -o '-Dfoodmanagement.integrationTest=true' test` có 200 PASS, 0 SKIPPED/FAIL/ERROR.
- 13 test mới gồm 6 test Service, 2 integration và 5 JavaFX. Kiểm tra quyền, kỳ qua tháng, số liệu, điều hướng, làm mới, dữ liệu rỗng, lỗi, phiên thay đổi, callback muộn và cửa sổ hẹp. Integration dùng food_management_test với guard tài khoản food_test.
- Ảnh JavaFX dùng dữ liệu thật nằm trong `target/ui-review`. Ảnh được tạo qua phiên hiển thị có kiểm soát và truy vấn chỉ đọc. Nghiệm thu đăng nhập và thao tác thủ công vẫn chờ người dùng.
- Thêm DashboardDao, DashboardRepository, DashboardOperations, DashboardData, DashboardService, DashboardController, dashboard.fxml, DashboardFixture và các test DashboardServiceTest, DashboardIntegrationTest, DashboardUiTest.
- Sửa Main.java, AppControllerFactory.java, AppNavigator.java, MainController.java, app.css, PROGRESS.md, docs/architecture.md và docs/ui-backlog.md.

### Giới hạn

- Còn cảnh báo JavaFX unnamed module, API deprecated và unchecked. DPI 125% và điều hướng bàn phím cần kiểm tra trong Ngày 10.
- Giữ nguyên schema, seed, cấu hình database chính và REQUIREMENTS.md. Không triển khai AI, không commit hoặc push. HEAD vẫn là `653e09b`.
- Sẵn sàng review Prompt 2.5. Chưa bắt đầu Prompt 3 hoặc Ngày 9.

## Ngày 8 — Prompt 3 — Review tích hợp và tổng kiểm thử

**PASS WITH WARNINGS**. Báo cáo chi tiết, danh sách tệp và fingerprint từng bảng nằm trong [báo cáo Prompt 3](docs/day8-prompt3-review.md).

- Người dùng đã nghiệm thu thủ công Prompt 2.4, gồm khoảng 366 ngày, và Prompt 2.5 cho ADMIN và STAFF.
- `mvn -o clean compile` thành công. `mvn -o test` đạt 122 PASS, 82 SKIPPED. `mvn -o '-Dfoodmanagement.integrationTest=true' test` đạt 204 PASS, 0 FAIL, 0 ERROR, 0 SKIPPED.
- Bổ sung kiểm thử xuyên suốt POS, thanh toán, lịch sử, PDF, thống kê và Dashboard trên database kiểm thử. Smoke JavaFX đăng nhập và điều hướng cả hai vai trò trên database kiểm thử.
- Sửa việc truy vấn phân quyền hoàn tất sau khi đổi phiên có thể kết thúc nhầm phiên mới. Kiểm thử chuyển phiên đã bổ sung.
- Fingerprint cả 9 bảng của database chính và database kiểm thử trùng trước và sau. Baseline chính khi bắt đầu có 166 dòng, 36 hóa đơn, 36 PAID, 2 OPEN và doanh thu 2.391.000 VNĐ. Mốc này khác Prompt 2.5 từ trước kiểm thử, chưa xác định được tác nhân thay đổi.
- Còn cảnh báo JavaFX unnamed module, API deprecated và unchecked. Các mục DPI và thẩm mỹ tiếp tục theo backlog Ngày 10.
- Giữ nguyên REQUIREMENTS.md, schema và seed. Chưa commit, push hoặc bắt đầu Prompt 4. Sẵn sàng để người dùng review.

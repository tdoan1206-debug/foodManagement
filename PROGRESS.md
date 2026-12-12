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

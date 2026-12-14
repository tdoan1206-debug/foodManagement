# Food Management Desktop

Ứng dụng desktop quản lý cửa hàng đồ ăn trên Windows, phát triển bằng Java 21, JavaFX, Maven, JDBC và MySQL 8. Giao diện và tài liệu sử dụng tiếng Việt; kiến trúc MVC kết hợp Service và DAO.

## Trạng thái

Ngày 7 đã hoàn thành và được người dùng nghiệm thu sau khi kiểm thử toàn suite **162/162 PASS** và xác nhận checklist giao diện thủ công. Ngày 7 bổ sung thanh toán tiền mặt/chuyển khoản mô phỏng, lưu hóa đơn, xem hóa đơn vừa thanh toán và xuất PDF tiếng Việt. Chi tiết fingerprint, giới hạn và cảnh báo xem trong [PROGRESS.md](PROGRESS.md). Ngày 6 đã hoàn thành **PASS WITH WARNINGS** sau nghiệm thu thủ công: quản lý khuyến mại, bán hàng POS, đơn theo bàn, gọi món và tính khuyến mại động. Ngày 5 quản lý bàn đã hoàn thành **PASS WITH WARNINGS**; Ngày 4 quản lý danh mục/món ăn **PASS**; Ngày 3 đăng nhập, tài khoản và phân quyền đã hoàn thành. Cảnh báo kỹ thuật và UI/UX hoãn đến Ngày 10 được ghi trong [docs/ui-backlog.md](docs/ui-backlog.md).

Trợ lý AI gợi ý món ăn đã được bổ sung vào phạm vi đồ án và dự kiến triển khai trong Ngày 9. **AI chưa được triển khai và hiện chưa có chatbot hoạt động.** Nhà cung cấp/model API sẽ được chọn khi bước vào ngày đó.

## Ngày 4 — Quản lý danh mục và món ăn

- ADMIN có thể xem, tìm kiếm, lọc, thêm, sửa, kích hoạt/ngừng sử dụng danh mục; quản lý món ăn, trạng thái bán, giá, danh mục, đường dẫn ảnh và khuyến mại. Quyền được kiểm tra trong service; STAFF không được gọi nghiệp vụ quản lý này.
- Không thể ngừng sử dụng danh mục còn món đang bán. Món cần được ngừng bán hoặc chuyển danh mục trước; thao tác danh mục không tự đổi trạng thái món. Xóa cứng danh mục chỉ được phép khi không có món nào tham chiếu.
- Món thuộc danh mục ngừng hoạt động không thể được tạo hoặc chuyển sang trạng thái đang bán. Món đã có chi tiết đơn hàng không thể bị xóa; dùng trạng thái ngừng bán để giữ lịch sử. Khuyến mại mới chỉ được gán khi đang áp dụng được.
- Backend theo MVC + Service + DAO: `CategoryService`/`FoodService` xử lý quyền và quy tắc; repository/DAO thực hiện JDBC, truy vấn và transaction. Giao diện dùng controller JavaFX, FXML và CSS hiện có theo Warm Bistro Desktop.
- Kiểm thử cuối: `mvn -o clean test` đạt 39 test (25 thành công, 14 integration test bị bỏ qua theo cấu hình mặc định); bật integration đạt 39/39 (0 thất bại, lỗi hoặc bỏ qua). Người dùng đã tự khởi chạy ứng dụng và xác nhận thủ công luồng quản lý danh mục, món ăn và giới hạn quyền STAFF.
- Sau kiểm thử, database giữ baseline 9 bảng, 5 danh mục, 24 món, 31 đơn, 31 chi tiết đơn, 30 hóa đơn và 4 tài khoản; fixture đã được dọn. Lịch sử đơn/hóa đơn được giữ nguyên.
- Hạng mục polish toàn diện, kiểm thử chuột/bàn phím xuyên màn hình và kiểm tra DPI 125% vẫn theo backlog cuối dự án. Ngày tiếp theo theo [PLAN.md](PLAN.md) là quản lý bàn và trạng thái phục vụ.

## Ngày 5 — Bàn phục vụ

- Mở **Bàn phục vụ** từ sidebar. ADMIN có thể thêm, sửa tên/sức chứa/ghi chú, ngừng sử dụng, kích hoạt lại và xóa bàn chưa có lịch sử đơn hàng. Xóa hoặc ngừng một bàn đang có đơn OPEN bị từ chối; bàn có lịch sử được giữ lại.
- STAFF có thể xem trạng thái, tìm kiếm, lọc và làm mới; giao diện không hiển thị thao tác CRUD và `RestaurantTableService` từ chối các thao tác ghi. Người chưa đăng nhập không thể mở màn hình bàn.
- `AVAILABLE` (**Còn trống**) nghĩa là bàn hoạt động và không có đơn OPEN; `OCCUPIED` (**Đang phục vụ**) nghĩa là bàn hoạt động và có đơn OPEN; `INACTIVE` (**Ngừng hoạt động**) nghĩa là bàn đã ngừng sử dụng. Trạng thái được suy ra từ `restaurant_tables.is_active` và `orders.status`; không có cột trạng thái phục vụ bổ sung trong database. PAID/CANCELLED không làm bàn thành OCCUPIED.
- Thông tin mô tả không làm thay đổi liên kết đơn/hóa đơn. Bàn có lịch sử không xóa cứng để bảo toàn tham chiếu.
- Người dùng đã xác nhận nghiệm thu thủ công thành công. Tổng test từ đầu Ngày 5 tăng từ **39 lên 59**; integration test cuối đạt **59/59**, không lỗi hoặc skip. Snapshot chín bảng khớp baseline và không còn fixture.
- Trạng thái responsive grid, mật độ thẻ, khoảng đệm form, kích thước menu thao tác, kiểm thử bàn phím vật lý và DPI 125% được chuyển vào [UI/UX backlog](docs/ui-backlog.md) để xử lý tập trung trong Ngày 10.

## Ngày 6 — Khuyến mại và nghiệp vụ bán hàng

- ADMIN quản lý chương trình khuyến mại theo phần trăm: xem, tạo, sửa, bật/tắt và xóa khi không có món tham chiếu. Khuyến mại mới chỉ được gán cho món khi đang áp dụng được; liên kết cũ được giữ khi khuyến mại hết hạn hoặc bị tắt.
- ADMIN và STAFF sử dụng POS. Bàn hoạt động chưa có đơn sẽ mở đơn OPEN; bàn đang phục vụ mở lại đơn OPEN hiện có. Trạng thái bàn được suy ra từ `restaurant_tables.is_active` và đơn, không thêm cột trạng thái riêng.
- Thực đơn chỉ hiển thị món đang bán thuộc danh mục hoạt động. Gọi món đọc lại dữ liệu hiện hành trong Service/DAO và lưu tên cùng đơn giá snapshot; có thể tăng/giảm số lượng, sửa ghi chú và xóa dòng trong khi đơn OPEN. Xóa món cuối không đóng đơn.
- `OrderPricingService` tính subtotal, giảm giá và tổng bằng `BigDecimal`. Khuyến mại được tính động cho đơn OPEN trong khoảng `[bắt đầu, kết thúc)`, làm tròn HALF_UP từng dòng; thay đổi khuyến mại không ghi đè đơn giá snapshot.
- **Ranh giới:** Ngày 6 không triển khai thanh toán, tạo hóa đơn, PDF hoặc AI. Thanh toán mô phỏng và PDF thuộc Ngày 7; dashboard/lịch sử thuộc Ngày 8; trợ lý AI thuộc Ngày 9.
- Kiểm thử cuối: `mvn -o clean compile` BUILD SUCCESS với 82 source file; `mvn -o test` mặc định phát hiện 124 test, 65 pass và 59 integration/UI test skip. Bật MySQL/UI bằng `mvn -o '-Dfoodmanagement.integrationTest=true' test`: 124/124 pass, không failure/error/skip. Baseline/fingerprint chín bảng MySQL trước/sau giống nhau.

## Ngày 7 — Thanh toán mô phỏng và hóa đơn PDF

- ADMIN và STAFF có thể thanh toán đơn OPEN bằng tiền mặt hoặc chuyển khoản mô phỏng. Ứng dụng tính tổng ở backend, kiểm tra tiền khách đưa/tiền thừa, phát hiện quote thay đổi, chống thanh toán lặp và lưu hóa đơn cùng trạng thái đơn trong transaction MySQL. Chuyển khoản chỉ ghi nhận mô phỏng; ứng dụng không kết nối ngân hàng hoặc cổng thanh toán.
- Sau khi thanh toán, dialog hiển thị kết quả và cho xem chi tiết hoặc lưu PDF nhiều trang. PDF dùng Apache PDFBox 3.0.8 và font Noto Sans Regular/Bold được nhúng để hỗ trợ tiếng Việt; giấy phép SIL Open Font License 1.1 và attribution nằm trong `src/main/resources/fonts/README.md` và `OFL.txt`. Tệp có sẵn không bị ghi đè.
- PDF dùng tên món/đơn giá snapshot và các tổng đã lưu. Schema hiện không lưu snapshot tên bàn/nhân viên và không lưu discount riêng từng món; PDF dùng tên bàn/nhân viên hiện thời và giữ discount ở mức tổng hóa đơn. PDF là bản demo, không phải hóa đơn điện tử thuế.
- Hướng dẫn: mở **Bán hàng**, chọn bàn và gọi món; nhấn **Thanh toán**, chọn **Tiền mặt** hoặc **Chuyển khoản mô phỏng**. Với tiền mặt nhập số khách đưa và kiểm tra tiền thừa; với chuyển khoản xác nhận giao dịch mô phỏng. Sau thành công, chọn **Xem chi tiết hóa đơn** hoặc **Xuất PDF**; có thể mở tệp bằng ứng dụng mặc định. Nếu tệp đích đã tồn tại, chọn tên khác.
- Không có lịch sử hóa đơn đầy đủ, dashboard/thống kê, API thanh toán thật hoặc chức năng in hóa đơn thuế. Lịch sử và thống kê thuộc Ngày 8; trợ lý AI thuộc Ngày 9.
- Lệnh build và kiểm thử: `mvn -o clean compile`, `mvn -o test`, `mvn -o '-Dfoodmanagement.integrationTest=true' test`. Suite tích hợp cuối chạy đủ 162/162 test, không skip. Baseline DB và giới hạn lịch sử được ghi trong [PROGRESS.md](PROGRESS.md).

## Yêu cầu môi trường

- Windows 10/11 64-bit
- JDK 21
- Apache Maven 3.9 trở lên
- MySQL Server 8.0

Java 21, JavaFX 21.0.6, Maven 3.9.12 và MySQL 8 đã được xác nhận trên máy phát triển. Nếu Maven chưa có trong PATH, có thể chạy Maven goal trong IntelliJ IDEA hoặc dùng Maven 3.9.12 tại cache cục bộ.

## Chạy bằng Maven

Mở PowerShell tại thư mục dự án và chạy:

```powershell
mvn -o javafx:run
```

Máy phát triển đã cấu hình Maven 3.9.12 trong PATH cấp User; mở PowerShell mới để nhận PATH cập nhật. Cần cấu hình MySQL cục bộ trong `database.properties` trước khi chạy.

Hoặc dùng IntelliJ IDEA: mở thư mục chứa `pom.xml` dưới dạng Maven project, chọn JDK 21, sau đó chạy goal `javafx:run`.

## Cấu hình và khởi tạo MySQL

1. Cài và khởi chạy MySQL Server 8.0 trên máy Windows. Tạo một tài khoản MySQL cục bộ có quyền tạo/sử dụng database `food_management`; không dùng tài khoản/mật khẩu production.
2. Trong PowerShell tại thư mục dự án, sao chép file mẫu:

   ```powershell
   Copy-Item src/main/resources/database.properties.example database.properties
   ```

3. Mở `database.properties` bằng editor cục bộ và điền `db.url`, `db.username`, `db.password`. File này bị `.gitignore` loại khỏi Git. Không gửi mật khẩu trong chat hoặc commit file này.
4. Mở MySQL Workbench hoặc MySQL Command Line Client và chạy `database/schema.sql`, sau đó chạy `database/seed.sql`. `schema.sql` dùng `CREATE DATABASE IF NOT EXISTS`, không xóa database. Seed dùng ID mẫu cố định, có thể chạy lại mà không tạo thêm bản ghi hoặc ghi đè các dòng trùng.

URL mặc định: `jdbc:mysql://localhost:3306/food_management?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Ho_Chi_Minh`. Có thể thay bằng URL phù hợp với cổng máy của bạn.

Tài khoản trình diễn: `admin`, `nhanvien1`, `nhanvien2`, `nhanvien3`; mật khẩu demo chung là `Demo@123`. Đây là tài khoản giả lập được seed bằng BCrypt, không dùng cho hệ thống thật.

## Kiểm thử JDBC

Chạy kiểm thử mặc định bằng Maven offline:

```powershell
mvn -o test
```

Test JDBC/MySQL và JavaFX integration mặc định bị skip. Sau khi cấu hình database cục bộ, chạy toàn bộ test tích hợp bằng:

```powershell
mvn -o '-Dfoodmanagement.integrationTest=true' test
```

Unit test kiểm tra cấu hình, BCrypt, session, xác thực và quy tắc service. Integration test dùng MySQL và JavaFX; fixture có tiền tố `testday3_`, `testday4*`, `testday4ui_*`, `testday5*`, `testday6add_`, `testday6order_`, `testday6pos_`, `testday6promo*` và `testpay_`. Test dọn chính xác fixture đã tạo kể cả khi có lỗi, không dùng dữ liệu demo làm mục tiêu xóa/cập nhật. Surefire chạy từng test class trong fork riêng để tôn trọng vòng đời singleton của JavaFX; mỗi fork có timeout 180 giây.

Kiểm thử cuối Ngày 7: `mvn -o clean compile` thành công với 97 source file. `mvn -o test` phát hiện 162 test; integration/UI test bị skip khi property chưa bật. Lệnh tích hợp ở trên chạy đủ 162/162, không có failure, error hoặc skip. MySQL cục bộ có thể cần được cho phép truy cập ngoài sandbox.

Nếu ứng dụng được một công cụ chạy trong sandbox không kết nối được MySQL trong khi dịch vụ MySQL80 đang chạy và cấu hình cục bộ hợp lệ, có thể mở PowerShell trực tiếp và chạy:

```powershell
Set-Location D:\FoodManagement
mvn -o javafx:run
```

Sandbox là một nguyên nhân khả dĩ của lỗi kết nối, chưa được xác minh tuyệt đối; không cần đổi mã nguồn hoặc cấu hình hệ thống nếu chạy trực tiếp thành công.

## Đăng nhập và tài khoản

- Tài khoản demo: `admin`, `nhanvien1`, `nhanvien2`, `nhanvien3`; mật khẩu demo là `Demo@123`.
- ADMIN được tìm kiếm, lọc, thêm, sửa, đặt lại mật khẩu và kích hoạt/vô hiệu hóa tài khoản. STAFF không thể truy cập nghiệp vụ này; service kiểm tra quyền dù giao diện ẩn mục điều hướng.
- ADMIN và STAFF tự đổi mật khẩu bằng cách xác minh mật khẩu hiện tại. Mật khẩu mới được lưu bằng BCrypt, tối thiểu 8 Unicode code point và tối đa 72 byte UTF-8.
- Hệ thống không cho vô hiệu hóa tài khoản đang đăng nhập, thay đổi vai trò của chính mình hoặc bỏ quản trị viên hoạt động cuối cùng. Ưu tiên vô hiệu hóa thay vì xóa tài khoản.
- Session chỉ giữ ID, username, tên hiển thị và vai trò; không giữ mật khẩu hay hash. Service xóa session cũ khi phát hiện tài khoản không còn hoạt động hoặc vai trò đã thay đổi.

## Giao diện và thiết kế

- Màn hình JavaFX/FXML nằm trong `src/main/resources/fxml/`; stylesheet dùng chung ở `src/main/resources/css/app.css`.
- Đăng nhập và truy vấn tài khoản chạy nền, không chặn JavaFX Application Thread.
- Quy ước màu sắc, chữ, khoảng cách, thành phần và trạng thái focus được ghi trong [docs/ui-guidelines.md](docs/ui-guidelines.md).
- Khung chính chỉ bật màn hình đã có; không hiển thị dashboard hoặc số liệu giả.

## Tài liệu

- [Kế hoạch 11 ngày](PLAN.md)
- [Tiến độ](PROGRESS.md)
- [Yêu cầu](docs/requirements.md)
- [Kiến trúc](docs/architecture.md)
- [Use Case](docs/usecase.md)
- [ERD sơ bộ](docs/erd.md)
- [UI/UX backlog](docs/ui-backlog.md)

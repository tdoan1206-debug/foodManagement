# Food Management Desktop

Ứng dụng desktop quản lý cửa hàng đồ ăn trên Windows, phát triển bằng Java 21, JavaFX, Maven, JDBC và MySQL 8. Giao diện và tài liệu sử dụng tiếng Việt; kiến trúc MVC kết hợp Service và DAO.

## Trạng thái hiện tại

Đây là ứng dụng JavaFX Desktop phục vụ bài tập và trình diễn với giáo viên, không phải hệ thống thương mại. Các tài liệu thao tác và cài đặt nằm tại [docs/user-guide.md](docs/user-guide.md), [docs/installation.md](docs/installation.md) và [docs/demo-script.md](docs/demo-script.md).

Ảnh món ăn/danh mục được đóng gói local và có fallback offline. Một số ảnh có trạng thái `UNVERIFIED`; xem [docs/image-sources.md](docs/image-sources.md). Food ID 10 chưa có ảnh đã xác minh; Food ID 12 chưa được xử lý theo phạm vi nghiệm thu.

## Trạng thái nghiệm thu

**Ngày 10 hoàn thành, PASS WITH WARNINGS.** Toàn bộ UI/UX desktop được chuẩn hóa theo Warm Bistro Desktop bằng `$unslop`: login, shell, Dashboard ADMIN/STAFF, bàn, POS, thanh toán, CRUD, tài khoản, lịch sử hóa đơn, thống kê và trợ lý AI. DashboardUiTest chạy độc lập 5 lần đều 6/6; unit suite 298 test với 91 skipped; hai full integration độc lập đều 298/298, không failure/error/skipped. Chưa nghiệm thu trực quan đầy đủ ở các viewport/DPI; chưa đo mới fingerprint database chính do thiếu credential read-only phù hợp. Xem chi tiết trong [PROGRESS.md](PROGRESS.md). Ngày 11 đã bổ sung nền tảng và tài nguyên hình ảnh; một số ảnh còn thiếu hoặc `UNVERIFIED` được ghi rõ trong tài liệu nguồn.

ADMIN xem thống kê doanh thu trước/sau giảm giá, số và giá trị trung bình hóa đơn, số lượng món, phương thức thanh toán, biểu đồ theo ngày/tháng và top món. Khoảng thống kê tối đa 366 ngày theo giờ Asia/Ho_Chi_Minh. Dashboard ADMIN có KPI kinh doanh, biểu đồ 7 ngày, top 5 món tháng, trạng thái bàn và hóa đơn gần nhất. Dashboard STAFF hiển thị thông tin phục vụ, đơn OPEN và hóa đơn gần nhất, không tải báo cáo doanh thu hoặc top món. Cả hai có làm mới và điều hướng nhanh.

Ứng dụng hỗ trợ đăng nhập và phân quyền, quản lý tài khoản, đổi mật khẩu, quản lý danh mục, món, bàn và khuyến mại, POS và gọi món, thanh toán tiền mặt hoặc chuyển khoản mô phỏng, xuất PDF tiếng Việt, lịch sử hóa đơn, dashboard theo vai trò và thống kê. Chuyển khoản không kết nối ngân hàng hay cổng thanh toán thật. Trợ lý AI chỉ gợi ý; người dùng quyết định có thêm combo vào POS hay không. Các tinh chỉnh UI/UX tiếp tục theo kế hoạch Ngày 10.

Kết quả cuối Ngày 8 và giới hạn được ghi trong [PROGRESS.md](PROGRESS.md) và [báo cáo review](docs/day8-prompt3-review.md).

Ngày 7 đã hoàn thành và được người dùng nghiệm thu sau khi kiểm thử toàn suite **162/162 PASS** và xác nhận checklist giao diện thủ công. Ngày 7 bổ sung thanh toán tiền mặt/chuyển khoản mô phỏng, lưu hóa đơn, xem hóa đơn vừa thanh toán và xuất PDF tiếng Việt. Chi tiết fingerprint, giới hạn và cảnh báo xem trong [PROGRESS.md](PROGRESS.md). Ngày 6 đã hoàn thành **PASS WITH WARNINGS** sau nghiệm thu thủ công: quản lý khuyến mại, bán hàng POS, đơn theo bàn, gọi món và tính khuyến mại động. Ngày 5 quản lý bàn đã hoàn thành **PASS WITH WARNINGS**; Ngày 4 quản lý danh mục/món ăn **PASS**; Ngày 3 đăng nhập, tài khoản và phân quyền đã hoàn thành. Cảnh báo kỹ thuật và UI/UX hoãn đến Ngày 10 được ghi trong [docs/ui-backlog.md](docs/ui-backlog.md).

Người dùng đã xác nhận nghiệm thu thủ công: Prompt 2.3 **10/10**, Prompt 2.4 **12/12**, Prompt 2.5 **14/14**. Đây là kết quả do người dùng thực hiện; kiểm thử tự động dùng fake AI và không gọi Gemini thật.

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
- Ngày 7 chưa có lịch sử đầy đủ và Dashboard/thống kê. Các chức năng này đã được hoàn thành trong Ngày 8. Ứng dụng chưa tích hợp thanh toán thật hoặc hóa đơn điện tử thuế.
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

Đóng gói Windows bằng `jpackage` đã được khảo sát ở Prompt 3.3. `mvn package` thành công và JDK 21 có `jpackage`, nhưng workspace hiện chặn lưu/copy application image EXE/runtime do lỗi mã hóa file Windows. Chưa có bản cài EXE được nghiệm thu; cần tạo lại trên thư mục không bị chính sách đó chặn. Không đóng gói secrets.

Hoặc dùng IntelliJ IDEA: mở thư mục chứa `pom.xml` dưới dạng Maven project, chọn JDK 21, sau đó chạy goal `javafx:run`.

Để chạy ứng dụng JavaFX với database kiểm thử riêng, dùng profile Maven sau:

```powershell
mvn -o -Ptest-database javafx:run
```

Profile dùng cấu hình/tài khoản MySQL riêng, truyền `foodmanagement.integrationTest=true` và `foodmanagement.testConfig=database-test.properties` trực tiếp vào JVM JavaFX. `DatabaseConnection` fail-closed: URL và `SELECT DATABASE()` phải khớp `food_management_test`, tài khoản root bị từ chối. Ứng dụng mặc định vẫn dùng database chính; không dùng database main thay thế test.

## Trợ lý AI gợi ý món ăn — Ngày 9

- ADMIN và STAFF có thể hỏi gợi ý món hoặc combo theo ngân sách. Ứng dụng lấy menu hiện hành từ MySQL, giới hạn gợi ý vào món hợp lệ và để Java xác minh ID, số lượng, giá, khuyến mại và tổng tiền.
- Gemini dùng Interactions API, model mặc định `gemini-3.1-flash-lite`; `GEMINI_MODEL` có thể ghi đè. Ứng dụng không tự retry hoặc tự đổi model.
- API key chỉ đọc từ `GEMINI_API_KEY`, gửi bằng header xác thực API và không lưu trong database. Không ghi key vào Git hoặc gửi key qua chat.
- Structured output được kiểm tra trong Java. Giá do model trả về không được dùng làm giá giao dịch.
- Khi provider thiếu cấu hình hoặc gặp lỗi phù hợp, ứng dụng dùng thuật toán Java xác định và hiển thị nhãn local. Đây không phải mô hình AI offline và vẫn cần MySQL để đọc menu.
- Không tự thêm món hoặc thanh toán. Người dùng chọn bàn, xem preview và xác nhận trước khi transaction POS ghi dữ liệu. Hội thoại chỉ ở RAM theo phiên đăng nhập.
- Menu chưa có metadata thành phần/dị ứng đáng tin cậy. Chatbot không thể xác nhận món an toàn cho dị ứng, gluten, đường, chay hoặc halal; cần hỏi nhân viên/bếp.

### Cấu hình Gemini trên Windows

Trong PowerShell, nhập key ẩn và lưu ở phạm vi User mà không đưa key vào lệnh:

```powershell
$secureKey = Read-Host "Nhap Gemini API key" -AsSecureString
$key = [System.Net.NetworkCredential]::new("", $secureKey).Password

[Environment]::SetEnvironmentVariable(
    "GEMINI_API_KEY",
    $key,
    "User"
)

Remove-Variable key, secureKey
```

Mở PowerShell mới để nhận biến môi trường. Kiểm tra trạng thái mà không in giá trị:

```powershell
if ([string]::IsNullOrWhiteSpace($env:GEMINI_API_KEY)) {
    Write-Host "GEMINI_API_KEY: NOT AVAILABLE"
} else {
    Write-Host "GEMINI_API_KEY: AVAILABLE"
}
```

Model mặc định là `gemini-3.1-flash-lite`. Có thể đặt override cho PowerShell hiện tại và tiến trình con:

```powershell
$env:GEMINI_MODEL = "gemini-3.1-flash-lite"
```

Quota, khả năng cung cấp model và chính sách sử dụng phụ thuộc nhà cung cấp; dự án không cam kết API luôn miễn phí hoặc có quota cố định.

### Chạy chế độ local fallback

Để bỏ key chỉ khỏi PowerShell hiện tại và tiến trình Maven con, mở PowerShell riêng rồi chạy:

```powershell
Remove-Item Env:GEMINI_API_KEY -ErrorAction SilentlyContinue
mvn -o -Ptest-database javafx:run
```

Lệnh không xóa biến môi trường User đã lưu. Mở PowerShell mới để sử dụng lại cấu hình Gemini. Local fallback cần MySQL hoạt động và menu hợp lệ.

### Demo chatbot và POS

1. Đăng nhập bằng ADMIN hoặc STAFF, mở **Trợ lý AI**.
2. Nhập: `Gợi ý combo cho 2 người, ngân sách 150.000 đồng`.
3. Kiểm tra món, số lượng, giá và khuyến mại hiển thị; xem nhãn Gemini hoặc local fallback.
4. Nếu muốn thử POS, chọn **Thêm vào đơn**, tự chọn bàn, kiểm tra preview và chỉ xác nhận khi đã sẵn sàng.
5. Mở POS để kiểm tra đơn. Dùng database test cho demo có ghi dữ liệu; không tạo giao dịch mới khi chỉ xem chatbot.

Để demo local fallback, dùng PowerShell riêng theo hướng dẫn trên rồi nhập yêu cầu tương tự. Bỏ key khỏi process hiện tại không ảnh hưởng key đã lưu ở phạm vi User.

### Giới hạn hiện hành

- Nội dung người dùng tối đa 500 Unicode code points; hội thoại giữ tối đa 6 lượt hoàn tất trong RAM theo session.
- Mỗi lượt tối đa một lời gọi Gemini; một yêu cầu đồng thời toàn service và cooldown 3 giây.
- Gemini client dùng connect timeout 5 giây, request timeout 15 giây, response tối đa 64 KiB và giới hạn output 2.048 token.
- Local fallback xử lý tối đa 30 món ứng viên, 3 gợi ý và tối đa 8 khách; phân nhóm món dựa trên heuristic tên danh mục tiếng Việt.
- Yêu cầu dị ứng/chế độ ăn được xét cả ngữ cảnh nối tiếp, nhưng thiếu metadata thành phần đã xác minh nên ứng dụng hướng người dùng hỏi nhân viên.
- Request hủy, session không hợp lệ hoặc database/menu không xác minh được không được coi là lượt hoàn thành hay dùng menu cũ.

## Cấu hình và khởi tạo MySQL

1. Cài và khởi chạy MySQL Server 8.0 trên máy Windows. Tạo một tài khoản MySQL cục bộ có quyền tạo/sử dụng database `food_management`; không dùng tài khoản/mật khẩu production.
2. Trong PowerShell tại thư mục dự án, sao chép file mẫu:

   ```powershell
   Copy-Item src/main/resources/database.properties.example database.properties
   ```

3. Mở `database.properties` bằng editor cục bộ và điền `db.url`, `db.username`, `db.password`. File này bị `.gitignore` loại khỏi Git. Không gửi mật khẩu trong chat hoặc commit file này.
4. Chỉ khi cài đặt mới, mở MySQL Workbench hoặc MySQL Command Line Client và chạy `database/schema.sql`, sau đó chạy `database/seed.sql`. `schema.sql` dùng `CREATE DATABASE IF NOT EXISTS`, không xóa database. Với database đã có dữ liệu, cấu hình kết nối và chạy ứng dụng trực tiếp. Không cần chạy lại schema hoặc seed khi mở ứng dụng.

URL mặc định: `jdbc:mysql://localhost:3306/food_management?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Ho_Chi_Minh`. Có thể thay bằng URL phù hợp với cổng máy của bạn.

Tài khoản trình diễn: `admin`, `nhanvien1`, `nhanvien2`, `nhanvien3`; mật khẩu demo chung là `Demo@123`. Đây là tài khoản giả lập được seed bằng BCrypt, không dùng cho hệ thống thật.

## Kiểm thử JDBC

Chạy kiểm thử mặc định bằng Maven offline:

```powershell
mvn -o test
```

Test JDBC/MySQL và JavaFX integration mặc định bị skip. Sau khi thiết lập database kiểm thử riêng theo mục bên dưới, chạy toàn bộ test tích hợp bằng:

```powershell
mvn -o '-Dfoodmanagement.integrationTest=true' test
```

Unit test kiểm tra cấu hình, BCrypt, session, xác thực và quy tắc service. Integration test dùng MySQL và JavaFX; fixture có tiền tố `testday3_`, `testday4*`, `testday4ui_*`, `testday5*`, `testday6add_`, `testday6order_`, `testday6pos_`, `testday6promo*` và `testpay_`. Test dọn chính xác fixture đã tạo kể cả khi có lỗi, không dùng dữ liệu demo làm mục tiêu xóa/cập nhật. Surefire chạy từng test class trong fork riêng để tôn trọng vòng đời singleton của JavaFX; mỗi fork có timeout 180 giây.

Kết quả lịch sử Ngày 8: bộ tích hợp đạt 204/204 PASS. Kết quả cuối Ngày 9: `mvn -o clean compile` thành công với 153 main sources; bộ mặc định phát hiện 297 test, 206 PASS và 91 SKIPPED; full regression đạt 297/297 PASS, không failure/error/skip. Lượt cuối cần chạy Maven bên ngoài sandbox để truy cập MySQL cục bộ. Tự động test không gọi Gemini thật.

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

## Môi trường kiểm thử tích hợp riêng

Integration test yêu cầu database `food_management_test`. Ứng dụng mặc định vẫn dùng `database.properties`. Khi bật integration test, mọi kết nối qua `DatabaseConnection` yêu cầu `database-test.properties`, URL đúng tên database kiểm thử và kết quả `SELECT DATABASE()` khớp. Thiếu cấu hình hoặc sai database sẽ dừng kết nối. Chạy JavaFX trên database test bằng `mvn -o -Ptest-database javafx:run`; profile đặt JVM flags trực tiếp, không dựa vào Maven `-D` để truyền ngầm sang JVM con.

Nhờ quản trị viên MySQL cấp tài khoản kiểm thử chỉ có quyền cần thiết trên `food_management_test`. Để khởi tạo database mới, tài khoản khởi tạo cần thêm quyền CREATE trên database đó. Không đưa thông tin đăng nhập vào Git.

Sao chép mẫu `src/main/resources/database-test.properties.example` thành `database-test.properties` nếu file chưa tồn tại rồi điền cấu hình cục bộ. Nếu database kiểm thử chưa tồn tại, có thể khởi tạo bằng Java 21 và JDBC driver như sau.

```powershell
$driver = "$env:USERPROFILE\.m2\repository\com\mysql\mysql-connector-j\9.1.0\mysql-connector-j-9.1.0.jar"
java scripts/InitializeTestDatabase.java --validate
java --class-path $driver scripts/InitializeTestDatabase.java
```

Công cụ bỏ qua các lệnh chọn database gốc và xác minh database đích trước mỗi câu lệnh. Lệnh mặc định chỉ tạo database mới. Nếu database đã tồn tại, kiểm tra nguồn gốc và cấu trúc trước khi dùng. Công cụ không xóa hoặc nạp lại database có dữ liệu. Nếu khởi tạo lỗi giữa chừng, kiểm tra database kiểm thử với quản trị viên trước khi tiếp tục.

Nếu quản trị viên đã tạo một database kiểm thử trống và cấp quyền cho `food_test`, dùng lệnh sau để khởi tạo. Công cụ từ chối database có bảng, routine, event hoặc trigger.

```powershell
java --class-path $driver scripts/InitializeTestDatabase.java --initialize-empty
```

Sau khi xác nhận cấu hình và quyền kiểm thử, chạy

```powershell
mvn -o '-Dfoodmanagement.integrationTest=true' test
```

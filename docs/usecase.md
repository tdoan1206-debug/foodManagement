# Use Case

## Tác nhân

- **Admin**: người quản trị, có toàn quyền theo chính sách.
- **Nhân viên**: phục vụ nghiệp vụ bán hàng theo quyền được cấp.

## Danh mục Use Case và trạng thái

| Mã | Use Case | Tác nhân | Điều kiện/đầu ra chính |
|---|---|---|---|
| UC-01 | Đăng nhập / đăng xuất | Admin, Nhân viên | Tài khoản hoạt động; tạo/kết thúc phiên |
| UC-02 | Đổi mật khẩu | Admin, Nhân viên | Xác minh mật khẩu hiện tại, lưu BCrypt mới |
| UC-03 | Quản lý nhân viên | Admin | Tạo/sửa/khóa/mở khóa/đặt lại mật khẩu |
| UC-04 | Quản lý bàn | Admin | Bàn không bị xóa khi có đơn mở hoặc lịch sử |
| UC-05 | Quản lý danh mục | Admin | Thêm/sửa/ngừng sử dụng |
| UC-06 | Quản lý món ăn và khuyến mại | Admin | Món ăn theo trạng thái bán; CRUD khuyến mại — Ngày 4/6 hoàn tất |
| UC-07 | Tạo và cập nhật đơn | Nhân viên, Admin | Một đơn mở mỗi bàn; giá snapshot và khuyến mại động — Ngày 6 hoàn tất |
| UC-08 | Thanh toán | Nhân viên, Admin | Thanh toán mô phỏng trong transaction, tạo hóa đơn và giải phóng bàn — Ngày 7 hoàn tất |
| UC-09 | Xem và xuất hóa đơn | Nhân viên, Admin | Xem chi tiết, tìm kiếm, lọc, phân trang và xuất lại PDF — Ngày 7–8 hoàn tất |
| UC-10 | Xem Dashboard và thống kê | Admin, Nhân viên | Dashboard theo vai trò; thống kê kinh doanh chỉ dành cho Admin — Ngày 8 hoàn tất |
| UC-11.1 | Gợi ý món ăn | Admin, Nhân viên | Menu thật; Gemini hoặc local fallback; giá do Java tính — Ngày 9 hoàn tất |
| UC-11.2 | Gợi ý combo theo ngân sách | Admin, Nhân viên | Kiểm tra ngân sách/số khách và tính giá từ menu — Ngày 9 hoàn tất |
| UC-11.3 | Bắt đầu hội thoại mới | Admin, Nhân viên | Xóa context hiện tại trong RAM và bắt đầu lượt mới — Ngày 9 hoàn tất |
| UC-11.4 | Hủy yêu cầu AI | Admin, Nhân viên | Hủy request đang chạy; không ghi hội thoại như lượt hoàn thành — Ngày 9 hoàn tất |
| UC-11.5 | Dùng local fallback | Admin, Nhân viên | Fallback theo luật khi provider lỗi phù hợp; vẫn cần DB — Ngày 9 hoàn tất |
| UC-11.6 | Thêm combo gợi ý vào POS | Admin, Nhân viên | Tự chọn bàn, preview và xác nhận; ghi bằng transaction — Ngày 9 hoàn tất |

## UC-06/UC-07 — Khuyến mại và bán hàng theo bàn (Ngày 6, hoàn tất)

- `PromotionService` cho ADMIN quản lý khuyến mại; STAFF không được phép qua API service. Có thể gán khuyến mại mới cho món khi đang bật và DB time thuộc khoảng `[starts_at, ends_at)`. Liên kết cũ được giữ khi khuyến mại hết hạn hoặc bị tắt.
- ADMIN và STAFF có thể mở lại đơn OPEN hoặc tạo đơn cho bàn đang hoạt động nếu chưa có đơn OPEN. Một transaction khóa bàn rồi kiểm tra/tạo đơn; UNIQUE trên `orders.active_table_id` là ràng buộc cuối. Trạng thái phục vụ được suy ra từ bàn và đơn OPEN.
- Menu bán hàng chỉ nhận món đang bán thuộc danh mục hoạt động. Gọi món lưu tên và đơn giá snapshot; số lượng, ghi chú và xóa dòng được cập nhật khi đơn OPEN. Xóa dòng cuối không đóng đơn.
- Giá được tính bằng `BigDecimal`. Khuyến mại hiện tại được xác định từ một thời điểm DB cho toàn snapshot đơn; phần trăm làm tròn `HALF_UP` đến hai chữ số cho từng dòng, rồi cộng subtotal/discount/total. Đơn đã PAID/CANCELLED không được định giá lại.
- Các thao tác ghi dùng transaction JDBC, khóa theo thứ tự bàn → đơn → danh mục → món → chi tiết ở các luồng cần các khóa đó, và kiểm tra session/quyền tại Service.

## UC-08 — Thanh toán mô phỏng (Ngày 7, hoàn tất)

- **Tiền điều kiện:** ADMIN hoặc STAFF đăng nhập bằng tài khoản còn hoạt động; đơn OPEN có ít nhất một dòng.
- **Luồng chính:** chọn tiền mặt hoặc chuyển khoản mô phỏng; với tiền mặt nhập tiền khách đưa; service xác thực quote và actor, khóa bàn → đơn → chi tiết, đọc lại pricing snapshot và kiểm tra tiền; cùng transaction tạo invoice và đổi đơn sang PAID; bàn trở thành trống theo trạng thái suy ra; UI hiển thị hóa đơn.
- **Ngoại lệ:** quote đã đổi thì yêu cầu xem và xác nhận báo giá mới; đơn đã đóng/đã có invoice, actor không còn hợp lệ, tiền không hợp lệ hoặc lỗi DB thì từ chối. Lỗi trước commit rollback; kết quả commit chưa xác định được đối soát bằng cách đọc lại đơn/invoice.
- **Hậu điều kiện:** một invoice cho order; trạng thái PAID, số tiền và phương thức nhất quán; không gọi ngân hàng hoặc cổng thanh toán.

`PaymentService` thực hiện phân quyền ADMIN/STAFF; `InvoiceDao` quản lý transaction và khóa; DB giữ ràng buộc UNIQUE theo order và mã invoice. Tổng tiền được tính phía server bằng `BigDecimal`; tiền mặt ghi số nhận/tiền thừa, chuyển khoản lưu `TRANSFER_SIMULATED` với số tiền bằng tổng.

## UC-09 — Xem và xuất hóa đơn vừa thanh toán (Ngày 7, hoàn tất)

### Mở rộng Ngày 8 — Lịch sử hóa đơn

- ADMIN và STAFF xem toàn bộ hóa đơn của đơn PAID. Có thể tìm theo mã, lọc ngày và phương thức, chuyển trang, xem chi tiết và xuất lại PDF. Tên và giá món lấy từ snapshot, tổng lấy từ hóa đơn. Tên bàn và nhân viên lấy theo nhãn hiện hành.

## UC-10 — Dashboard và thống kê (Ngày 8, hoàn tất)

- Dashboard ADMIN hiển thị doanh thu hôm nay/tháng, số hóa đơn, đơn OPEN, biểu đồ 7 ngày, top 5 món tháng, trạng thái bàn và 5 hóa đơn gần nhất. Có thể làm mới và mở nhanh màn hình liên quan.
- Dashboard STAFF hiển thị trạng thái bàn, đơn OPEN, hóa đơn gần nhất và điều hướng bán hàng/lịch sử. STAFF không truy cập báo cáo doanh thu hoặc top món.
- ADMIN xem thống kê theo ngày hoặc tháng trong khoảng tối đa 366 ngày theo giờ Asia/Ho_Chi_Minh. Doanh thu thực là tổng tiền phải trả đã lưu của hóa đơn PAID. Doanh thu món dùng đơn giá snapshot nhân số lượng trước giảm giá cấp hóa đơn.

- Sau khi thanh toán thành công, ADMIN/STAFF xem chi tiết invoice vừa tạo, gồm dòng món với tên/đơn giá snapshot, số lượng, các tổng đã lưu, phương thức và thời điểm.
- Người dùng có thể xuất PDF và mở tệp bằng ứng dụng mặc định. PDFBox 3.0.8 dùng font Noto Sans nhúng để hiển thị tiếng Việt; tên tệp an toàn và đích đã tồn tại không bị ghi đè.
- Xuất/mở PDF chạy ngoài JavaFX thread. Lỗi xuất/mở được thông báo riêng; không thanh toán lại hoặc thay đổi invoice.
- Ngày 7 chưa có chức năng lịch sử đầy đủ, tìm kiếm/lọc hóa đơn, in thuế hoặc hóa đơn điện tử. Tên bàn/nhân viên trong PDF là tên hiện tại vì schema không lưu snapshot lịch sử; discount lưu ở mức tổng invoice, không lưu riêng từng món.

## Luồng Ngày 3 đã triển khai

- **UC-01 Đăng nhập / đăng xuất:** tài khoản đang hoạt động xác thực BCrypt; lỗi sai username/password không tiết lộ username có tồn tại hay không. Đăng xuất xóa session và thay root về màn hình đăng nhập.
- **UC-02 Đổi mật khẩu:** ADMIN/STAFF xác thực mật khẩu hiện tại, nhập và xác nhận mật khẩu mới; mật khẩu mới cần ít nhất 8 Unicode code point, không quá 72 byte UTF-8 và được lưu bằng BCrypt. Session không chứa credential; service xóa session cũ nếu tài khoản bị khóa, không còn tồn tại hoặc vai trò không còn khớp.
- **UC-03 Quản lý tài khoản:** ADMIN tìm kiếm, lọc, tạo, sửa tên/vai trò, đặt lại mật khẩu và kích hoạt/vô hiệu hóa. STAFF bị từ chối tại service. Không xóa cứng; không tự vô hiệu hóa hoặc tự đổi vai trò; không thể loại bỏ ADMIN hoạt động cuối cùng.

## UC-11.1 — Gợi ý món ăn (Ngày 9, hoàn tất)

- **Mục tiêu:** nhận gợi ý món dựa trên menu hiện hành.
- **Actor:** ADMIN, STAFF.
- **Tiền điều kiện:** đã đăng nhập, tài khoản active và role còn hợp lệ; MySQL đọc được menu hợp lệ.
- **Luồng chính:** người dùng nhập yêu cầu; `AIRecommendationService` lấy menu qua `FoodService`/`CategoryService`; Gemini nhận input giới hạn hoặc local fallback tạo gợi ý; validator kiểm tra loại, ID, quantity, số món và trạng thái; `OrderPricingService` tính giá; UI hiển thị món, giá, khuyến mại và nguồn.
- **Luồng thay thế:** câu hỏi mẫu có thể dùng để bắt đầu; người dùng tiếp tục hội thoại trong giới hạn sáu lượt; có thể nhận gợi ý local nếu provider lỗi phù hợp.
- **Ngoại lệ:** input rỗng/quá 500 Unicode code points, session sai, request bận/cooldown, DB/menu lỗi, validation thất bại hoặc không có phương án phù hợp thì hiển thị trạng thái tương ứng; không dùng menu cũ.
- **Hậu điều kiện:** không ghi order, invoice hoặc hội thoại vào database; chỉ context trong RAM theo session.

## UC-11.2 — Gợi ý combo theo ngân sách (Ngày 9, hoàn tất)

- **Mục tiêu:** tạo combo phù hợp ngân sách và yêu cầu số khách trong phạm vi engine hỗ trợ.
- **Actor:** ADMIN, STAFF.
- **Tiền điều kiện:** đã đăng nhập; menu hiện hành đọc được; ngân sách có thể phân tích rõ.
- **Luồng chính:** người dùng nhập ngân sách/số khách; parser phân biệt tiền với các số khác; menu selector giới hạn ứng viên; Gemini đề xuất có cấu trúc hoặc local engine lập tối đa ba phương án; Java xác minh giới hạn, tính giá/khuyến mại và ngân sách từ dữ liệu menu.
- **Luồng thay thế:** yêu cầu tiếp nối dùng ngân sách hội thoại đã xác định; local fallback hỗ trợ tối đa tám khách.
- **Ngoại lệ:** ngân sách mơ hồ yêu cầu làm rõ; local fallback không âm thầm giảm số khách vượt tám; menu không đủ nhóm hoặc vượt ngân sách thì báo không có phương án. Không xác nhận dị ứng khi thiếu metadata.
- **Hậu điều kiện:** gợi ý chỉ hiển thị; chưa có thay đổi POS hoặc hóa đơn.

## UC-11.3 — Bắt đầu hội thoại mới (Ngày 9, hoàn tất)

- **Mục tiêu:** xóa ngữ cảnh hội thoại hiện tại và bắt đầu từ trạng thái trống.
- **Actor:** ADMIN, STAFF.
- **Tiền điều kiện:** đã đăng nhập và đang ở màn hình Trợ lý AI.
- **Luồng chính:** người dùng chọn hội thoại mới; UI/service xóa turns và context backend; hiển thị trạng thái chào ban đầu.
- **Luồng thay thế:** nếu request đang chạy, thao tác mới hủy request hiện tại và vô hiệu callback cũ.
- **Ngoại lệ:** session đã đổi/hết hạn thì dừng thao tác và chuyển về trạng thái đăng nhập.
- **Hậu điều kiện:** context cũ không được gửi trong request mới; không ghi database.

## UC-11.4 — Hủy yêu cầu AI (Ngày 9, hoàn tất)

- **Mục tiêu:** dừng request đang chờ mà không ghi nhận phản hồi chưa hoàn tất.
- **Actor:** ADMIN, STAFF.
- **Tiền điều kiện:** session hợp lệ và có request đang chạy.
- **Luồng chính:** người dùng nhấn **Dừng**; controller hủy future/request; UI tắt loading; callback muộn bị lifecycle/session guard bỏ qua.
- **Luồng thay thế:** nếu provider đã hoàn tất trước khi hủy được xử lý, kết quả hợp lệ được xử lý theo trạng thái hiện tại.
- **Ngoại lệ:** không có request hoặc session đã đổi thì không gửi/hủy nhầm request của phiên mới.
- **Hậu điều kiện:** request bị hủy không thành lượt hội thoại hoàn chỉnh; không ghi DB.

## UC-11.5 — Dùng local fallback (Ngày 9, hoàn tất)

- **Mục tiêu:** cung cấp gợi ý xác định khi thiếu cấu hình hoặc provider gặp lỗi phù hợp.
- **Actor:** ADMIN, STAFF.
- **Tiền điều kiện:** session hợp lệ và database/menu hiện hành đọc được.
- **Luồng chính:** service phân loại lỗi được fallback; `LocalRecommendationEngine` xử lý menu thực tế, ngân sách, nhóm món và giới hạn; kết quả đi qua validator và pricing chung; UI gắn nhãn local.
- **Luồng thay thế:** câu hỏi cần làm rõ/không phù hợp được trả thành trạng thái tương ứng thay vì combo.
- **Ngoại lệ:** input sai/vượt giới hạn, session đổi, cooldown/hủy, DB/menu lỗi thì không fallback; không xác nhận dị ứng/chế độ ăn khi thiếu metadata.
- **Hậu điều kiện:** gợi ý không ghi dữ liệu; đây là thuật toán Java, không phải mô hình AI offline, và phụ thuộc MySQL.

## UC-11.6 — Thêm combo gợi ý vào POS (Ngày 9, hoàn tất)

- **Mục tiêu:** thêm toàn bộ combo đã xem trước vào bàn do người dùng chọn.
- **Actor:** ADMIN, STAFF.
- **Tiền điều kiện:** session hợp lệ; có phương án đã validate; menu, bàn và dịch vụ POS đọc được.
- **Luồng chính:** người dùng nhấn thêm; chọn bàn (không tự chọn); xem preview với giá/khuyến mại hiện hành; xác nhận; `RecommendationOrderService` và `OrderService` xác minh lại session/quyền; transaction ghi order/detail bằng `OrderDao`; UI tải đúng order và điều hướng tới POS.
- **Luồng thay thế:** bàn đã có order OPEN thì dùng đúng order đã preview; dữ liệu giá/khuyến mại đổi thì tạo preview mới và yêu cầu xác nhận lại.
- **Ngoại lệ:** hủy preview không ghi; bàn/món/session không còn hợp lệ, gửi trùng operation ID hoặc transaction lỗi thì từ chối/rollback toàn combo; không tạo hóa đơn và không retry khi kết quả commit chưa rõ.
- **Hậu điều kiện:** combo được thêm nguyên tử vào order OPEN; invoice không được tạo. Idempotency operation ID chỉ tồn tại trong tiến trình hiện tại.

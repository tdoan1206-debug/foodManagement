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
| UC-11 | Trợ lý AI gợi ý món ăn | Admin, Nhân viên | Hội thoại/gợi ý từ menu hợp lệ; chỉ thêm vào đơn sau xác nhận — dự kiến Ngày 9, chưa triển khai |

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

## UC-11 — Trợ lý AI gợi ý món ăn (dự kiến Ngày 9)

**Tác nhân:** ADMIN, STAFF.

**Tiền điều kiện:** người dùng đã đăng nhập bằng tài khoản đang hoạt động; trợ lý có thể đọc thực đơn qua `FoodService`. Để ghi món, phải có đơn đang mở mà người dùng được phép cập nhật. Không có đơn đang mở thì trợ lý chỉ tư vấn và hướng người dùng sang luồng bán hàng để chọn/mở đơn.

**Luồng hội thoại chính:**

1. Người dùng nhập yêu cầu về món ăn hoặc đặt câu hỏi về thực đơn.
2. `AIRecommendationService` lấy dữ liệu thực đơn hiện hành qua service, chỉ gồm món đang bán thuộc danh mục hoạt động và dữ liệu khuyến mại có thể sử dụng.
3. AI tạo đề xuất có cấu trúc dựa trên các món được cung cấp; đầu ra được kiểm tra để mọi mã món đều thuộc tập kết quả hợp lệ.
4. Ứng dụng hiển thị tên món, số lượng, đơn giá hiện hành, tổng tiền bằng `BigDecimal` và lời giải thích ngắn. Mọi thay đổi giá/trạng thái được kiểm tra lại trước khi thêm.
5. Người dùng tiếp tục trao đổi, sửa điều kiện hoặc bắt đầu cuộc hội thoại mới.

**Luồng gợi ý theo ngân sách:** người dùng cung cấp ngân sách và số khách; trợ lý tìm tổ hợp phù hợp, tính lại tổng tiền từ giá MySQL hiện hành và nêu rõ nếu không thể đáp ứng đầy đủ ngân sách/số lượng. Không tự điều chỉnh giá.

**Luồng gợi ý combo:** người dùng nêu sở thích; trợ lý có thể kết hợp món chính, đồ uống và món phù hợp khác từ thực đơn hợp lệ. Lý do gợi ý ngắn gọn; không tự khẳng định an toàn dị ứng nếu database không có thành phần đã xác minh.

**Luồng xác nhận thêm món vào đơn:**

1. Người dùng chọn đề xuất và nhấn xác nhận thêm vào đơn đang mở.
2. Ứng dụng kiểm tra lại session/quyền, trạng thái đơn, trạng thái bán, danh mục, giá và khuyến mại bằng nghiệp vụ hiện hành.
3. Nếu mọi điều kiện còn hợp lệ, service bán hàng thêm các dòng đã xác nhận trong transaction phù hợp và tính tiền lại.
4. Nếu không có đơn đang mở hoặc một điều kiện không còn hợp lệ, không ghi dữ liệu; hiển thị lý do để người dùng xem lại.

**Luồng món/ngân sách thay đổi:** nếu món ngừng bán, danh mục ngừng hoạt động, khuyến mại hết hạn, giá thay đổi hoặc đơn đã đóng trong lúc trao đổi, từ chối áp dụng đề xuất cũ, làm mới dữ liệu cần thiết và yêu cầu người dùng xác nhận đề xuất mới. Không dùng giá do AI trả về làm giá giao dịch.

**Luồng mất kết nối AI:** timeout, mất mạng, thiếu API key hoặc lỗi API được thông báo rõ. Ứng dụng chuyển sang gợi ý theo quy tắc và gắn nhãn chế độ dự phòng; nếu quy tắc cũng không tạo được đề xuất thì giữ nguyên dữ liệu, cho phép thử lại hoặc bắt đầu hội thoại mới. Không giả lập câu trả lời rồi gắn nhãn AI.

**Hậu điều kiện:** tư vấn không làm thay đổi dữ liệu. Chỉ sau xác nhận rõ ràng và kiểm tra nghiệp vụ thành công thì các dòng món mới được ghi vào đơn đang mở. Không tự tạo đơn hoặc thanh toán; lịch sử hội thoại không bắt buộc lưu vào MySQL.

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
| UC-08 | Thanh toán | Nhân viên, Admin | Transaction tạo hóa đơn và giải phóng bàn — dự kiến Ngày 7, chưa triển khai |
| UC-09 | Tra cứu/xuất hóa đơn | Nhân viên, Admin | Tìm/lọc/xem chi tiết, PDF và in — dự kiến Ngày 7, chưa triển khai |
| UC-10 | Xem dashboard/thống kê | Admin, Nhân viên | Số liệu từ DB, doanh thu hóa đơn đã trả — dự kiến Ngày 8, chưa triển khai |
| UC-11 | Trợ lý AI gợi ý món ăn | Admin, Nhân viên | Hội thoại/gợi ý từ menu hợp lệ; chỉ thêm vào đơn sau xác nhận — dự kiến Ngày 9, chưa triển khai |

## UC-06/UC-07 — Khuyến mại và bán hàng theo bàn (Ngày 6, hoàn tất)

- `PromotionService` cho ADMIN quản lý khuyến mại; STAFF không được phép qua API service. Có thể gán khuyến mại mới cho món khi đang bật và DB time thuộc khoảng `[starts_at, ends_at)`. Liên kết cũ được giữ khi khuyến mại hết hạn hoặc bị tắt.
- ADMIN và STAFF có thể mở lại đơn OPEN hoặc tạo đơn cho bàn đang hoạt động nếu chưa có đơn OPEN. Một transaction khóa bàn rồi kiểm tra/tạo đơn; UNIQUE trên `orders.active_table_id` là ràng buộc cuối. Trạng thái phục vụ được suy ra từ bàn và đơn OPEN.
- Menu bán hàng chỉ nhận món đang bán thuộc danh mục hoạt động. Gọi món lưu tên và đơn giá snapshot; số lượng, ghi chú và xóa dòng được cập nhật khi đơn OPEN. Xóa dòng cuối không đóng đơn.
- Giá được tính bằng `BigDecimal`. Khuyến mại hiện tại được xác định từ một thời điểm DB cho toàn snapshot đơn; phần trăm làm tròn `HALF_UP` đến hai chữ số cho từng dòng, rồi cộng subtotal/discount/total. Đơn đã PAID/CANCELLED không được định giá lại.
- Các thao tác ghi dùng transaction JDBC, khóa theo thứ tự bàn → đơn → danh mục → món → chi tiết ở các luồng cần các khóa đó, và kiểm tra session/quyền tại Service.

## UC-08 — Thanh toán (dự kiến Ngày 7, chưa triển khai)

- **Tiền điều kiện:** người dùng đã đăng nhập và có quyền; đơn đang mở có ít nhất một dòng hợp lệ.
- **Luồng chính:** chọn phương thức; xác thực giảm giá và tiền nhận; service khóa/kiểm tra đơn; tính tổng từ dữ liệu server; tạo invoice; đóng order; đặt bàn trống; commit; hiển thị kết quả.
- **Ngoại lệ:** đơn đã đóng hoặc đã có invoice thì từ chối; dữ liệu không hợp lệ hoặc DB lỗi thì rollback và thông báo lỗi.
- **Hậu điều kiện:** duy nhất một hóa đơn cho đơn, trạng thái và lịch sử nhất quán.

Đây là hợp đồng dự kiến, chưa phải chức năng đang có. Khi triển khai Ngày 7, service phải tính lại số tiền từ dữ liệu phía server trong transaction giữ khóa đơn; không tin tổng tiền từ UI. Xem `docs/architecture.md` và phần bàn giao Ngày 7 trong `PROGRESS.md`.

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

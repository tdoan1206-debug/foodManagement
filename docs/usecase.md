# Use Case

## Tác nhân

- **Admin**: người quản trị, có toàn quyền theo chính sách.
- **Nhân viên**: phục vụ nghiệp vụ bán hàng theo quyền được cấp.

## Danh mục Use Case dự kiến

| Mã | Use Case | Tác nhân | Điều kiện/đầu ra chính |
|---|---|---|---|
| UC-01 | Đăng nhập / đăng xuất | Admin, Nhân viên | Tài khoản hoạt động; tạo/kết thúc phiên |
| UC-02 | Đổi mật khẩu | Admin, Nhân viên | Xác minh mật khẩu hiện tại, lưu BCrypt mới |
| UC-03 | Quản lý nhân viên | Admin | Tạo/sửa/khóa/mở khóa/đặt lại mật khẩu |
| UC-04 | Quản lý bàn | Admin | Bàn không bị xóa khi có đơn mở hoặc lịch sử |
| UC-05 | Quản lý danh mục | Admin | Thêm/sửa/ngừng sử dụng |
| UC-06 | Quản lý món ăn và khuyến mại | Admin | CRUD/ngừng bán, giá, ảnh, mô tả, thời gian |
| UC-07 | Tạo và cập nhật đơn | Nhân viên, Admin | Một đơn mở mỗi bàn; lưu giá tại thời điểm gọi |
| UC-08 | Thanh toán | Nhân viên, Admin | Transaction tạo hóa đơn và giải phóng bàn |
| UC-09 | Tra cứu/xuất hóa đơn | Nhân viên, Admin | Tìm/lọc/xem chi tiết, PDF và in |
| UC-10 | Xem dashboard/thống kê | Admin, Nhân viên | Số liệu từ DB, doanh thu hóa đơn đã trả |

## Đặc tả cốt lõi: Thanh toán

- **Tiền điều kiện:** người dùng đã đăng nhập và có quyền; đơn đang mở có ít nhất một dòng hợp lệ.
- **Luồng chính:** chọn phương thức; xác thực giảm giá và tiền nhận; service khóa/kiểm tra đơn; tính tổng từ dữ liệu server; tạo invoice; đóng order; đặt bàn trống; commit; hiển thị kết quả.
- **Ngoại lệ:** đơn đã đóng hoặc đã có invoice thì từ chối; dữ liệu không hợp lệ hoặc DB lỗi thì rollback và thông báo lỗi.
- **Hậu điều kiện:** duy nhất một hóa đơn cho đơn, trạng thái và lịch sử nhất quán.

Các Use Case sẽ được tinh chỉnh cùng triển khai nghiệp vụ ở những ngày tương ứng.

## Luồng Ngày 3 đã triển khai

- **UC-01 Đăng nhập / đăng xuất:** tài khoản đang hoạt động xác thực BCrypt; lỗi sai username/password không tiết lộ username có tồn tại hay không. Đăng xuất xóa session và thay root về màn hình đăng nhập.
- **UC-02 Đổi mật khẩu:** ADMIN/STAFF xác thực mật khẩu hiện tại, nhập và xác nhận mật khẩu mới; mật khẩu mới cần ít nhất 8 Unicode code point, không quá 72 byte UTF-8 và được lưu bằng BCrypt. Session không chứa credential; service xóa session cũ nếu tài khoản bị khóa, không còn tồn tại hoặc vai trò không còn khớp.
- **UC-03 Quản lý tài khoản:** ADMIN tìm kiếm, lọc, tạo, sửa tên/vai trò, đặt lại mật khẩu và kích hoạt/vô hiệu hóa. STAFF bị từ chối tại service. Không xóa cứng; không tự vô hiệu hóa hoặc tự đổi vai trò; không thể loại bỏ ADMIN hoạt động cuối cùng.

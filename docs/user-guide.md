# Hướng dẫn sử dụng FoodManagement

## Đăng nhập

Tài khoản seed dùng cho demo:

| Vai trò | Tài khoản | Mật khẩu |
|---|---|---|
| ADMIN | `admin` | `Demo@123` |
| STAFF | `nhanvien1` | `Demo@123` |

Các tài khoản `nhanvien2` và `nhanvien3` cũng có mật khẩu `Demo@123`. Đây là tài khoản demo, không dùng trong môi trường thật.

## ADMIN

ADMIN có quyền dùng toàn bộ màn hình:

- Dashboard: KPI, doanh thu, biểu đồ, top món, bàn và hóa đơn gần nhất.
- Quản lý tài khoản: tạo, sửa, phân quyền ADMIN/STAFF, kích hoạt/vô hiệu hóa và đặt lại mật khẩu.
- Quản lý danh mục và món ăn: tìm kiếm, lọc, CRUD, trạng thái, giá và ảnh local. File ảnh được chọn bằng FileChooser; ảnh không hợp lệ dùng fallback.
- Quản lý khuyến mại: tạo, sửa, bật/tắt và xóa khuyến mại không còn được tham chiếu.
- Quản lý bàn: thêm, sửa, kích hoạt/ngừng hoạt động và xóa bàn đủ điều kiện.
- Bán hàng: chọn bàn, gọi món, tìm kiếm/lọc món, số lượng, ghi chú và khuyến mại.
- Thanh toán: tiền mặt hoặc chuyển khoản mô phỏng; sau đó xem hoặc xuất PDF.
- Lịch sử hóa đơn và Thống kê.
- Trợ lý AI: hỏi gợi ý món/combo, xem kết quả và tự xác nhận trước khi thêm vào đơn.

## STAFF

STAFF có thể xem Dashboard phục vụ, xem trạng thái bàn, sử dụng POS, mở lại đơn đang phục vụ, chỉnh sửa đơn OPEN, thanh toán, xem lịch sử hóa đơn và dùng Trợ lý AI. STAFF không được truy cập nghiệp vụ quản lý tài khoản, danh mục, món ăn, khuyến mại hoặc CRUD bàn.

## Quy trình bán hàng

1. Mở **Bán hàng**, chọn bàn còn trống hoặc bàn đang phục vụ.
2. Tìm món hoặc lọc theo danh mục; nhấn món để thêm vào đơn.
3. Điều chỉnh số lượng, ghi chú và kiểm tra khuyến mại/tổng tiền.
4. Nhấn **Thanh toán**, chọn tiền mặt hoặc chuyển khoản mô phỏng.
5. Với tiền mặt nhập số tiền khách đưa; kiểm tra tiền thừa.
6. Sau khi thành công, xem chi tiết hóa đơn hoặc xuất PDF.

## Hình ảnh

Ảnh người dùng chọn được lưu ngoài thư mục làm việc theo `foodmanagement.imageRoot` và database chỉ lưu đường dẫn tương đối. Khi bản ghi chưa có ảnh hoặc file lỗi, ứng dụng dùng ảnh resource fallback theo ID nếu đã có. Ảnh nguồn và license được ghi tại [image-sources.md](image-sources.md); không mặc nhiên coi ảnh `UNVERIFIED` là được phép phát hành công khai.

## Giới hạn cần biết

Chuyển khoản chỉ là mô phỏng, không kết nối ngân hàng/POS thật. PDF là bản trình diễn, không phải hóa đơn điện tử có giá trị pháp lý. Không có đồng bộ đa chi nhánh. Gemini cần API key và Internet; local fallback chỉ là thuật toán Java dựa trên menu, không phải AI offline. Dữ liệu dị ứng/thành phần chưa đủ tin cậy để tư vấn y tế hoặc chế độ ăn.

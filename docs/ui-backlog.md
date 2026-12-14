# UI/UX backlog — Food Management

## Chiến lược

- Ưu tiên hoàn thiện toàn bộ chức năng demo trước; Warm Bistro Desktop hiện tại được tạm chấp nhận.
- Tiếp tục dùng skill `$unslop` khi thiết kế giao diện mới. Chuyển nguyên tắc phù hợp sang JavaFX 21, FXML và JavaFX CSS; không áp dụng máy móc hướng dẫn dành riêng cho React, Tailwind hoặc công nghệ web.
- Trong các ngày phát triển chức năng, chỉ sửa lỗi UI ảnh hưởng đến chức năng, dữ liệu hiển thị hoặc khả năng thao tác.
- Không redesign và không lặp lại các đợt tinh chỉnh thẩm mỹ trong quá trình hoàn thiện demo.
- Xác minh lại các mục bên dưới và thực hiện một đợt Final UI/UX Polish sau khi hoàn thành toàn bộ demo.

## Hạng mục thẩm mỹ và trải nghiệm được hoãn

Các mục này được ghi nhận từ ảnh QA. Chưa xác minh rằng mọi mục vẫn tồn tại trên bản mới nhất; kiểm tra lại trước khi chỉnh sửa.

- [ ] Căn chỉnh theo chiều dọc nội dung trong `TableCell` chưa đồng nhất.
- [ ] Trạng thái focus và active của sidebar chưa phân biệt rõ.
- [ ] Các hàng trống trong `TableView` có dải màu chưa nhất quán.
- [ ] Nút ba chấm thao tác tài khoản có độ tương phản thấp.
- [ ] Thanh tìm kiếm quá dài trên màn hình lớn.
- [ ] Form đăng nhập còn nhiều khoảng trắng ở độ phân giải lớn.
- [ ] Khoảng cách giữa nội dung dialog và cụm nút chưa tối ưu.
- [ ] Hướng dẫn mật khẩu còn mang tính kỹ thuật.
- [ ] Kiểm tra bố cục và khả năng đọc ở Windows DPI 125%.
- [ ] Kiểm thử thao tác chuột và bàn phím xuyên suốt ứng dụng.

## Màn hình Bàn phục vụ — ghi nhận review Ngày 5

Các mục dưới đây được thấy khi review giao diện JavaFX thực tế ở 1000×600 và 1280×800. Chưa sửa trong ngày chức năng; đánh giá lại và xử lý tập trung trong Ngày 10.

### Mức trung bình — mật độ và thao tác

- [ ] Lưới đôi khi chỉ hiện hai cột ở cửa sổ rộng; nghiên cứu bố cục thích ứng 2–4 cột theo chiều rộng khả dụng.
- [ ] Thẻ bàn chiếm nhiều diện tích so với nội dung; tăng mật độ để giảm cuộn dọc.
- [ ] Cân chỉnh khoảng đệm trong form thêm/sửa; giảm khoảng trống phía dưới.
- [ ] Tăng diện tích nhận biết menu thao tác trên thẻ bàn để dễ bấm và thao tác bằng bàn phím.

### Mức thấp — kiểm tra hình thức và khả năng đọc

- [ ] Đo lại tương phản chữ phụ và trạng thái trên các màn hình thực tế; chỉnh theo thiết kế hiện hành nếu chưa đạt.

### Chưa kiểm tra thủ công

- [ ] Thử Tab/Shift+Tab, Enter và Escape bằng bàn phím vật lý trên màn hình bàn, form và hộp thoại xác nhận.
- [ ] Kiểm tra Windows DPI 125% cùng các kích thước cửa sổ khác; bảo đảm thẻ, menu và hộp thoại không bị cắt.

## Cảnh báo kỹ thuật và giới hạn kiểm thử

- JavaFX 21 phát cảnh báo runtime khi lớp JavaFX được nạp từ unnamed module; ứng dụng hiện chưa khai báo `module-info.java`. Build và FXML integration test vẫn thành công.
- `AccountsController` đang dùng `TableView.CONSTRAINED_RESIZE_POLICY`, API bị đánh dấu deprecated. Chưa ảnh hưởng chức năng; đánh giá khi có thay đổi liên quan đến bảng.
- Chưa chạy tranh chấp transaction thực tế trong tình huống chỉ còn một ADMIN hoạt động, vì việc dựng tình huống đó sẽ yêu cầu sửa trạng thái/vai trò tài khoản demo. DAO đã được review về khóa dòng ADMIN và transaction; unit test kiểm tra chính sách ngăn bỏ ADMIN cuối cùng.
- Người dùng đã xác nhận hoàn tất checklist thao tác thủ công Ngày 7: đăng nhập, POS, gọi món, tiền mặt/tiền thừa, chuyển khoản mô phỏng, xem/lưu/mở PDF và trạng thái bàn. Codex không trực tiếp điều khiển cửa sổ hệ điều hành. Kiểm thử bàn phím vật lý xuyên toàn bộ ứng dụng và DPI 125% vẫn chưa được xác nhận.
- Một log của tiến trình JavaFX cũ nhắc đến `PasswordInput.passwordField` bị null. Trường đó không tồn tại trong source hiện tại; FXML integration test của bản mới xác nhận các `PasswordInput` được khởi tạo. Đối chiếu lại nếu lỗi xuất hiện trong đợt kiểm tra thủ công.

## Backlog kỹ thuật Ngày 10

- [ ] Đánh giá trách nhiệm và trạng thái bất đồng bộ của `PaymentDialogController`; chỉ tách lớp nếu giảm được độ phức tạp mà vẫn giữ nguyên luồng nghiệp vụ.
- [ ] Theo dõi độ ổn định JavaFX integration test, nhất là việc materialize `ListCell` và selector theo ID dòng; tiếp tục dùng đồng bộ theo JavaFX pulse, không dựa vào sleep cố định.
- [ ] Đánh giá cấu hình JavaFX module để xử lý cảnh báo unnamed module khi chạy/test/đóng gói.
- [ ] Thay API deprecated `TableView.CONSTRAINED_RESIZE_POLICY` trong `AccountsController` khi chỉnh sửa màn hình bảng.
- [ ] Xác minh lại các mục UI/UX đã hoãn ở DPI 125%, kích thước cửa sổ khác nhau và thao tác bàn phím trước khi sửa.

## Tham chiếu

Hệ thống thiết kế hiện hành: [docs/ui-guidelines.md](ui-guidelines.md). Nguyên tắc thiết kế được chuyển thể từ skill `$unslop` của Damir Sokolovsky, giấy phép CC BY 4.0; xem hướng dẫn và ghi công trong `docs/ui-guidelines.md`.

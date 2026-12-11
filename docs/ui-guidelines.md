# Food Management — Warm Bistro Desktop

Quy chuẩn giao diện JavaFX cho ứng dụng quản lý cửa hàng đồ ăn. Thiết kế hướng đến môi trường desktop nghiệp vụ: thao tác rõ, thông tin dễ quét và màu ấm vừa phải. Hình ảnh gợi từ giấy phiếu và vật liệu quầy phục vụ; không dùng ảnh stock hoặc trang trí để lấp chỗ trống.

Các nguyên tắc từ $unslop được chuyển sang JavaFX 21, FXML và JavaFX CSS. Không dùng cú pháp React, Tailwind, CSS biến của trình duyệt, flexbox web hay hiệu ứng không được JavaFX hỗ trợ.

## Bảng màu

| Vai trò | Mã màu | Cách dùng |
|---|---|---|
| Nhấn chính | #783F16 | Nút chính, focus, vạch mục đang chọn |
| Nền ứng dụng | #F4F1EB | Canvas và nền điều hướng |
| Bề mặt | #FFFFFF | Form, bảng, thanh trên và hộp thoại |
| Chữ chính | #292524 | Tiêu đề và nội dung |
| Chữ phụ | #78716C | Mô tả, nhãn phụ và trạng thái trung tính |
| Viền | #DED8CE | Phân tách thành phần |
| Đang chọn | #EDE3D4 | Hàng bảng và mục điều hướng được chọn |
| Thành công | #28754D | Trạng thái thành công |
| Lỗi/nguy hiểm | #B33D36 | Lỗi xác thực và thao tác nguy hiểm |

Các màu là JavaFX looked-up colors khai báo trên .root trong src/main/resources/css/app.css với tiền tố -app-. Nếu cần điều chỉnh vì độ tương phản, cập nhật bảng này và stylesheet cùng lúc.

## Chữ và khoảng cách

- Ưu tiên Segoe UI trên Windows; dùng font mặc định của JavaFX nếu hệ điều hành không có font này. Toàn bộ nội dung phải giữ tiếng Việt có dấu.
- Tiêu đề trang 24–26px, tiêu đề khu vực 16–18px, nội dung 13–14px và chú thích 12px. Chỉ dùng weight thường và đậm để giữ phân cấp gọn.
- Dùng nhịp 4, 8, 12, 16, 24 và 32px. Lề nội dung desktop thường là 24px; form dialog có padding 20px.
- Bo góc 4–8px. Không bo tròn dạng viên thuốc, không lồng nhiều card và không thêm đổ bóng nặng.

## Nhận diện và icon

- Logo Food Management là đĩa cùng dụng cụ ăn, vẽ bằng SVGPath để dùng trong JavaFX và một PNG 96×96 tự tạo cho biểu tượng cửa sổ. Các tài nguyên này không lấy từ bên ngoài.
- Icon chức năng là một bộ outline dùng nét bo tròn: tổng quan, tài khoản, tìm kiếm, thêm, sửa, làm mới, hiện/ẩn mật khẩu, đặt mật khẩu, đăng xuất, trạng thái và menu thao tác.
- Dùng icon cho mục đích nhận biết thao tác; không dùng emoji. Nút chỉ có icon cần Tooltip và accessibleText.
- IconFactory quản lý các vector path dùng chung; thay đổi icon cần giữ cùng hệ nét và tỷ lệ.

## Bố cục ứng dụng

### Đăng nhập

- Hai cột theo tỷ lệ 38/62: nhận diện sản phẩm bên trái, form gọn bên phải.
- Form rộng tối đa khoảng 360px và nằm giữa vùng đăng nhập. Có label rõ, placeholder ngắn, nút hiện/ẩn nằm trong trường mật khẩu, thông báo sát thao tác và trạng thái đang xác thực.
- Thứ tự bàn phím: tên đăng nhập → mật khẩu → hiện/ẩn → đăng nhập. Hiện/ẩn giữ nội dung, focus và vị trí caret.
- Không tự điền thông tin demo.

### Khung chính

- Sidebar rộng khoảng 232px, giữ nhận diện và các chức năng đã hoạt động. Không đưa module tương lai vào điều hướng.
- Thanh trên cao 62px: tên màn hình bên trái; menu người dùng gồm chữ cái đại diện, tên, vai trò, đổi mật khẩu và đăng xuất ở bên phải. Dùng HBox với vùng co giãn thay vì spacer cố định.
- STAFF không thấy điều hướng quản lý tài khoản. Mọi kiểm tra quyền vẫn ở Service, không phụ thuộc ẩn nút.
- Màn hình tổng quan chỉ có lời chào theo tên và thao tác thật theo vai trò. Không có thống kê giả, biểu đồ hoặc dòng tiến độ phát triển.

## Quy chuẩn component

### Button và trường nhập

- Button cao 38px, input và ComboBox cao 38px. Radius 6px.
- Nút chính chỉ dùng cho hành động quan trọng nhất của vùng. Nút phụ nền trắng, viền trung tính.
- Trạng thái hover thay đổi bề mặt nhẹ; focus có viền màu nhấn đủ rõ; disabled giảm độ nổi và không mất nhãn.
- Trường mật khẩu dùng PasswordInput dùng chung, có icon con mắt, tooltip và nhãn trợ năng. Hướng dẫn mật khẩu hiển thị bên dưới, không chỉ nằm trong placeholder.

### Bảng và màn hình CRUD

- Dùng TableView cho danh sách tài khoản. Chiều cao hàng 40px, header trung tính, đường chia mảnh, hàng hover và selected phân biệt được.
- Cột co giãn theo chiều rộng TableView. Ngày tạo là thông tin phụ và có thể ẩn ở vùng bảng hẹp; không ẩn thanh cuộn để che lỗi.
- Trạng thái dùng chấm nhỏ cùng chữ “Đang hoạt động” hoặc “Đã vô hiệu hóa”.
- Thao tác sửa, đặt lại mật khẩu và đổi trạng thái nằm trong menu theo hàng; tài khoản đang đăng nhập không có hành động đặt lại mật khẩu hoặc vô hiệu hóa.
- Thanh công cụ gồm tìm kiếm co giãn, hai bộ lọc và làm mới. Nút thêm nằm cạnh tiêu đề. Footer chỉ báo số kết quả thực.
- Trạng thái tải, danh sách trống, không có kết quả và lỗi kết nối phải có câu chữ dễ hiểu. Truy vấn chạy ngoài JavaFX Application Thread.

### Form và hộp thoại

- Dialog lấy chiều cao theo nội dung, rộng khoảng 460–500px, padding 20px và khoảng cách nhóm 12px.
- Hành động chính nằm bên phải; hủy nằm bên trái. Có owner và modality đúng với cửa sổ chính.
- Enter kích hoạt hành động chính khi phù hợp; Escape hủy khi không có yêu cầu đang chạy.
- Khi lưu, khóa nút gửi và hủy. Validation lỗi không xóa nội dung; form chỉ đóng sau khi database xác nhận thành công.
- Hộp thoại xác nhận phải nêu rõ ảnh hưởng của kích hoạt hoặc vô hiệu hóa.

## Co giãn và khả năng truy cập

- Kích thước khởi tạo dựa trên vùng làm việc của màn hình; không khắc phục tràn bằng cách chỉ tăng mặc định cửa sổ.
- Duy trì vùng nội dung sử dụng được ở 1280×800 trở lên. Ở chiều ngang hẹp, cột phụ có thể ẩn theo ngưỡng; các thao tác chính và cột định danh phải còn hiển thị.
- Không dùng vị trí tuyệt đối cho bố cục nghiệp vụ. Ưu tiên BorderPane, VBox, HBox, GridPane, grow constraints và giới hạn min/pref/max hợp lý.
- Focus bàn phím luôn nhìn thấy. Thành phần chỉ có icon cần nhãn truy cập; label phải gắn với trường tương ứng; không phụ thuộc riêng vào màu để truyền trạng thái.

## Tái sử dụng cho các ngày tiếp theo

Mọi module bổ sung sau Ngày 3 phải dùng lại bảng màu, kiểu chữ, nhịp khoảng cách, icon, component và mẫu CRUD này. Không tự tạo phong cách riêng cho từng màn hình. Nếu quy chuẩn cần thay đổi, cập nhật docs/ui-guidelines.md và stylesheet dùng chung trong cùng một thay đổi.

Tránh gradient, glassmorphism, neon, hình stock, badge dư thừa, số liệu giả, tiêu đề chiếm diện tích, card lồng card, bóng nặng và copy kiểu quảng cáo.

Tham khảo nguyên tắc chrome yên tĩnh, khoảng cách và dấu hiệu sản phẩm của unslop by Damir Sokolovsky (CC BY 4.0); thiết kế Food Management, logo và icon tại repository được vẽ riêng theo ngữ cảnh JavaFX.

## Quy trình UI cho các ngày tiếp theo

- Ưu tiên hoàn thiện chức năng demo; tạm chấp nhận Warm Bistro Desktop hiện tại.
- Tiếp tục dùng skill `$unslop` làm hướng dẫn khi thiết kế giao diện mới, chuyển nguyên tắc sang JavaFX/FXML/CSS thay vì áp dụng hướng dẫn riêng cho React, Tailwind hoặc web.
- Trong các ngày triển khai, chỉ sửa lỗi UI ảnh hưởng chức năng hoặc khả năng thao tác. Không redesign hay lặp lại các đợt tinh chỉnh thẩm mỹ.
- Xác minh các hạng mục đã hoãn trong [docs/ui-backlog.md](ui-backlog.md), rồi thực hiện một đợt Final UI/UX Polish sau khi hoàn thành demo.

## Chatbot gợi ý món — định hướng dự kiến Ngày 9

Trợ lý chưa được triển khai. Khi thiết kế giao diện thật, áp dụng skill `$unslop` và giữ hướng Warm Bistro Desktop: chrome yên, màu trung tính ấm, nhấn màu hiện có, icon outline nhất quán và câu chữ ngắn, không dùng emoji, glow, gradient hoặc nhãn trang trí.

- Ưu tiên mở chatbot như panel co giãn trong màn hình bán hàng. Giữ giỏ hàng, tổng tiền, trạng thái bàn/đơn và nút thanh toán luôn nhìn thấy; panel không được che khuất thông tin đơn quan trọng.
- Bố cục cần có vùng hội thoại, ô nhập, nút gửi, trạng thái đang xử lý, báo lỗi/thử lại và các gợi ý thao tác nhanh như “Gợi ý trong ngân sách”, “Cho 4 khách” hoặc “Tạo combo”.
- Thẻ đề xuất hiển thị tên món, số lượng, đơn giá, tổng tiền và lý do ngắn. Nút “Thêm vào đơn” phải thể hiện rõ đây là bước xác nhận, không tự ghi món chỉ vì AI đã trả kết quả.
- Phân biệt rõ trạng thái đang dùng AI với chế độ gợi ý theo quy tắc dự phòng. Không trình bày nội dung dự phòng như phản hồi AI.
- Khi cửa sổ hẹp, panel có thể thu gọn hoặc chuyển thành vùng riêng có thể đóng; không chồng lên hoặc làm mất điều khiển bán hàng. Bố cục phải co giãn và hỗ trợ focus bàn phím, nhãn trợ năng.
- Chỉ tinh chỉnh giao diện chatbot trong phạm vi màn hình bán hàng; không redesign các module hiện có. Thực hiện đánh giá UI và áp dụng `$unslop` trong prompt triển khai/review Ngày 9.

# Food Management — Warm Bistro Desktop

Quy chuẩn giao diện JavaFX cho ứng dụng quản lý cửa hàng đồ ăn. Thiết kế hướng đến môi trường desktop nghiệp vụ: thao tác rõ, thông tin dễ quét và màu ấm vừa phải. Hình ảnh gợi từ giấy phiếu và vật liệu quầy phục vụ; không dùng ảnh stock hoặc trang trí để lấp chỗ trống.

Các nguyên tắc từ $unslop được chuyển sang JavaFX 21, FXML và JavaFX CSS. Không dùng cú pháp React, Tailwind, CSS biến của trình duyệt, flexbox web hay hiệu ứng không được JavaFX hỗ trợ.

## Bảng màu

| Vai trò | Mã màu | Cách dùng |
|---|---|---|
| Nhấn chính | #783F16 | Nút chính, focus, vạch mục đang chọn |
| Nền ứng dụng | #F4F1EB | Canvas ứng dụng |
| Nền điều hướng | #F0ECE4 | Sidebar |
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

- Hai cột theo tỷ lệ 42/58: vùng nhận diện nâu than bên trái và form sáng bên phải; sử dụng typography thay cho ảnh khi chưa có tài nguyên bistro phù hợp.
- Form rộng tối đa khoảng 380px và nằm giữa vùng đăng nhập. Input và nút cao 44px; có label rõ, placeholder ngắn, nút hiện/ẩn nằm trong trường mật khẩu, vùng thông báo dự trữ và trạng thái đang xác thực.
- Thứ tự bàn phím: tên đăng nhập → mật khẩu → hiện/ẩn → đăng nhập. Hiện/ẩn giữ nội dung, focus và vị trí caret.
- Không tự điền thông tin demo.

### Khung chính

- Sidebar ưu tiên rộng 232px (giới hạn 220–240px), nhận diện sản phẩm ở đầu và điều hướng cuộn được bên dưới. Nhóm menu theo Vận hành, Quản lý và Quản trị; không đưa module tương lai vào điều hướng.
- Hàng điều hướng cao 36px, icon cùng cột, khoảng cách nhãn 10px. Active dùng nền caramel và vạch espresso; hover nhẹ hơn active; focus có viền nhìn thấy riêng.
- Thanh trên cao 60px: tiêu đề màn hình bên trái; menu người dùng gồm chữ cái đại diện, tên, vai trò, đổi mật khẩu và đăng xuất ở bên phải. Dùng HBox với vùng co giãn thay vì spacer cố định.
- STAFF chỉ thấy nhóm chức năng được cấp trong UI. Kiểm tra quyền vẫn ở Service, không phụ thuộc ẩn nút.
- Màn hình tổng quan chỉ có lời chào theo tên và thao tác thật theo vai trò. Không có thống kê giả, biểu đồ hoặc dòng tiến độ phát triển.

### Dashboard ADMIN

- KPI giữ bốn chỉ số thực; doanh thu tháng được nhấn bằng nền nâu than. Grid KPI giữ ngưỡng bốn/hai cột hiện có.
- Khi vùng nội dung rộng từ 920px, biểu đồ và tình trạng phục vụ nằm cạnh nhau theo tỷ lệ 67/33; món bán chạy và hóa đơn theo tỷ lệ 38/62. Vùng hẹp xếp dọc.
- Trạng thái bàn ADMIN dùng thanh tỷ lệ phân đoạn và danh sách dọc có nhãn, số căn phải; không có bàn thì thanh dùng nền trung tính. Đơn hàng đang mở đặt sau đường phân cách. Top món dùng thanh theo số lượng thực. Nội dung dài, số tiền lớn, focus bảng và DPI cao cần nghiệm thu trực tiếp.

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

## Dashboard STAFF — Prompt 2.2.3

Dashboard STAFF ưu tiên nhịp thao tác trong ca: ba action tile (Bán hàng, Bàn phục vụ, Lịch sử hóa đơn) dùng icon outline, mô tả ngắn và focus/tooltip rõ ràng. Bốn KPI vận hành giữ breakpoint bốn/hai cột. Tình trạng bàn dùng thanh phân đoạn dữ liệu thực cùng danh sách dọc căn phải, có trạng thái tổng bằng 0; không dùng biểu đồ doanh thu hoặc dữ liệu thống kê ADMIN. Bảng hóa đơn gần nhất giữ đầy đủ trường và căn phải số tiền. Các thành phần sử dụng Warm Bistro Desktop và không tạo route/nghiệp vụ mới.

Ở viewport desktop đủ rộng, Tình trạng phục vụ chiếm khoảng 33% và Hóa đơn gần nhất khoảng 67%; dưới breakpoint 860px hai panel xếp dọc tự nhiên. Ba action tile giữ cùng kích thước 176×64px, chỉ hành động chính Bán hàng dùng nền nâu than. Lối tắt Bàn phục vụ chỉ tái sử dụng route STAFF vốn đã được phân quyền, không cấp thêm quyền.

## Chọn bàn và quản lý bàn — Prompt 2.3.1

Hai màn hình dùng chung ngôn ngữ card: icon bàn outline, tên bàn nổi bật, trạng thái bằng chấm kèm chữ, sức chứa và nhịp padding/chiều cao ổn định. Màn hình chọn bàn có dải tổng quan trạng thái lấy từ dữ liệu thực, còn quản lý bàn giữ bộ lọc, menu CRUD và phân quyền hiện có. Card dùng nền trắng cho bàn trống, viền caramel nhẹ cho bàn đang phục vụ và trung tính cho bàn ngừng hoạt động; không dùng màu làm tín hiệu duy nhất. TilePane/ScrollPane giữ `hbarPolicy=NEVER`, cho phép số cột thích ứng theo chiều rộng và cuộn dọc tự nhiên.

Dialog thêm/sửa bàn dùng style riêng `.restaurant-table-dialog`: padding 24px, surface sáng, nhóm trường cách nhau 12px, ghi chú có chiều cao ổn định và vùng thông báo validation cho phép wrap. Cụm Hủy/Lưu căn phải với khoảng đệm mép dialog; Lưu là primary, Hủy là secondary. Các quy tắc focus, validation và trạng thái bận giữ nguyên.

## CRUD danh mục và món ăn — Prompt 2.4.1

Quy chuẩn CRUD dùng toolbar thấp và rõ: tìm kiếm có icon, bộ lọc đồng nhất, Thêm là primary, Làm mới là secondary. TableView dùng header trung tính, hàng 40px, hover/selected/focus nhẹ, trạng thái luôn có chấm và chữ; giá tiền căn phải, nội dung dài có tooltip. Dialog `.category-dialog`/`.food-dialog` tái sử dụng chuẩn quản lý bàn với padding 24px, surface sáng, nhóm trường 12px, TextArea 84px, ComboBox 38px, validation wrap và footer căn phải. Menu icon có tooltip, thao tác nguy hiểm dùng đỏ trầm có kiểm soát và không thay đổi guard nghiệp vụ.

Màn hình khuyến mại tái sử dụng quy chuẩn này. Trạng thái kích hoạt và hiệu lực thời gian phải là hai thông tin riêng: dùng chữ rõ ràng cho chưa bắt đầu, đang hiệu lực, hết hạn và vô hiệu hóa, không dựa riêng vào màu. Dialog `.promotion-dialog` dùng padding 24px, nhóm trường 12px, controls 38px, nhóm ngày/giờ có nhịp thống nhất, validation wrap và footer căn phải. Không thay đổi công thức giảm giá, mốc thời gian hoặc liên kết món ăn.

## POS — Prompt 2.3.2

POS giữ bố cục desktop hai vùng: thực đơn bên trái và đơn hàng bên phải. Header đơn ưu tiên tên bàn; mã đơn/trạng thái là thông tin phụ. Danh sách món và dòng món đã gọi dùng hàng có nhịp cố định, tên dài được wrap/giới hạn hợp lý, nút icon có tooltip và focus rõ. Tổng tiền căn nhãn trái/số tiền phải, tổng dự kiến nổi bật vừa đủ và Thanh toán là primary toàn chiều rộng. Không dùng ảnh món giả, gradient, card lồng hoặc animation trang trí; vùng nội dung được phép cuộn tự nhiên ở cửa sổ hẹp.

## Thanh toán — Prompt 2.3.3

Dialog thanh toán dùng vùng tổng tiền nền nâu than để tạo điểm neo đáng tin cậy, với tạm tính/khuyến mại/tổng căn phải và số tổng lớn hơn. RadioButton tiền mặt/chuyển khoản được đặt trong tile có border và selected state, nhưng vẫn giữ focus bàn phím và ToggleGroup gốc. Footer dùng padding 16/24/20, Hủy là secondary và Xác nhận thanh toán là primary. Các trạng thái loading, lỗi, thiếu tiền, thành công và PDF không thay đổi logic; không thêm ngân hàng/QR/API giả.

## Tài khoản và đổi mật khẩu — Prompt 2.4.3

Màn hình quản lý tài khoản dùng cùng toolbar, bảng, trạng thái chữ + chỉ báo và focus nhẹ với các màn hình CRUD. Dialog thêm/sửa tài khoản và đổi mật khẩu dùng style riêng `.account-dialog`/`.password-dialog`: padding 24px, spacing 12px, surface sáng, controls cao 38px, thông báo validation có thể wrap và footer căn phải. PasswordInput giữ mặc định che mật khẩu, nút hiện/ẩn có tooltip và focus; không thêm đánh giá độ mạnh hoặc thay đổi chính sách mật khẩu. Toàn bộ guard bảo mật, session và phân quyền giữ nguyên.

## Lịch sử hóa đơn và thống kê — Prompt 2.5

Lịch sử hóa đơn giữ toolbar, bộ lọc ngày/phương thức, bảng, phân trang và empty state hiện có; control lọc dùng cao 38px, số tiền căn phải và thao tác chi tiết/PDF giữ focus, tooltip. Dialog `.history-detail-dialog` dùng padding 24px, spacing 12px, surface sáng; tổng thanh toán được phân cấp rõ và không thay đổi snapshot/PDF. Thống kê giữ bộ lọc preset/tùy chỉnh, biểu đồ doanh thu/phương thức và Top 5; KPI doanh thu là điểm nhấn nền nâu than, các KPI khác trung tính. Không thay đổi công thức, giới hạn ngày, múi giờ, phân quyền hoặc dữ liệu.

## Trợ lý AI — Prompt 2.6

Trợ lý AI dùng chrome yên và nội dung hội thoại làm trọng tâm: bubble người dùng màu kem ấm, phản hồi trợ lý có vạch espresso, nội dung dài tự xuống dòng và vùng hội thoại cuộn độc lập. Empty state giữ câu hỏi gợi ý hiện có; trạng thái loading/lỗi không lộ API key hay stack trace. Composer giữ TextArea, bộ đếm 500 ký tự, Enter/Shift+Enter, disabled state và focus rõ; nút Gửi dùng icon outline, không thêm avatar, ảnh trang trí hoặc animation. Không thay đổi Gemini, fallback, session, phân quyền hay logic thêm món.

## Rà soát UX toàn ứng dụng — Prompt 2.7

Rà soát cuối ưu tiên bảo toàn các màn hình đã nghiệm thu: Warm Bistro Desktop, typography Segoe UI, spacing/radius theo design system, icon outline, focus rõ, trạng thái loading/empty/error và responsive có chủ đích. Không phát hiện điểm không nhất quán đủ lớn để sửa thêm; không refactor `app.css` diện rộng. Việc xác nhận clipping/overlap thực tế ở các viewport và DPI vẫn cần người dùng kiểm tra trên JavaFX thật.

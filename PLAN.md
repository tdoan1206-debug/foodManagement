# Kế hoạch triển khai trong 11 ngày

Kế hoạch phân kỳ để mỗi giai đoạn có đầu ra rõ ràng. Chỉ thực hiện ngày được người dùng yêu cầu; các ngày sau chưa triển khai.

| Ngày | Phạm vi | Đầu ra dự kiến |
|---|---|---|
| 1 | Khởi tạo dự án và phân tích thiết kế | Maven/JavaFX khởi động, Git, tài liệu nền |
| 2 | MySQL, schema, JDBC và Model | CSDL có ràng buộc, kiểm thử kết nối |
| 3 | Đăng nhập, phân quyền và quản lý tài khoản | Luồng xác thực và quản trị tài khoản |
| 4 | Quản lý danh mục và món ăn | CRUD có kiểm tra dữ liệu, trạng thái, ảnh/khuyến mại |
| 5 | Quản lý bàn và trạng thái phục vụ | CRUD bàn và ràng buộc đơn đang mở — đã nghiệm thu PASS WITH WARNINGS |
| 6 | Quản lý khuyến mại trước; bán hàng, gọi món và chi tiết đơn | **Đã hoàn thành, nghiệm thu PASS WITH WARNINGS.** CRUD khuyến mại, tạo/mở đơn theo bàn, POS, gọi/cập nhật món và khuyến mại động; xem kết quả trong `PROGRESS.md` |
| 7 | Thanh toán mô phỏng và hóa đơn PDF | **Đã hoàn thành và nghiệm thu PASS WITH WARNINGS.** Thanh toán transaction, chống trùng, xem hóa đơn vừa trả và PDF tiếng Việt; kết quả chi tiết trong `PROGRESS.md` |
| 8 | Dashboard, lịch sử hóa đơn và thống kê | **Hoàn thành, nghiệm thu PASS WITH WARNINGS.** Lịch sử/PDF, thống kê và Dashboard theo vai trò; 204/204 test PASS |
| 9 | Tích hợp trợ lý AI gợi ý món ăn | Chat tiếng Việt, kiểm tra đề xuất, xác nhận thêm món và chế độ dự phòng |
| 10 | Hoàn thiện UI/UX, kiểm thử tích hợp và xử lý lỗi | Ứng dụng ổn định, báo cáo kiểm thử |
| 11 | Tài liệu, hướng dẫn demo, đóng gói Windows tùy chọn và bàn giao | README, hướng dẫn trình diễn, nghiệm thu; jpackage nếu phù hợp |

## Nguyên tắc

- Giữ Java 21, JavaFX, Maven, JDBC và MySQL 8; MVC kết hợp Service/DAO.
- Không dùng Swing, SQL Server, Spring Boot hay giao diện web.
- Không đưa bí mật hoặc tài liệu gốc có thông tin cá nhân lên Git.
- Cập nhật `PROGRESS.md` sau mỗi ngày; chỉ đánh dấu đã kiểm thử khi có kết quả thực tế.
- AI dự kiến dùng API nhưng nhà cung cấp/model chưa được chọn. Unit/integration test mặc định không gọi API thật hoặc phát sinh chi phí; kiểm thử API thật cần cấu hình và cho phép riêng.
- Đóng gói EXE/MSI bằng `jpackage` là tùy chọn, không phải điều kiện bắt buộc bàn giao.

## Hạng mục đã chốt lịch

- **Ngày 8 hoàn tất.** Lịch sử hóa đơn, thống kê và Dashboard đã được nghiệm thu. Review và xác minh dữ liệu hoàn tất, kết quả trong `PROGRESS.md`. Ngày 9–11 giữ nguyên kế hoạch và chưa triển khai.

- **Ngày 6 hoàn tất.** Tất cả Prompt 2.1–2.6 đã được triển khai và nghiệm thu; Prompt 3 review/tổng kiểm thử đạt PASS WITH WARNINGS; Prompt 4 hoàn thiện tài liệu và kết thúc Ngày 6. Không bắt đầu nghiệp vụ Ngày 7 trong đợt này.
- **Ngày 7 hoàn tất.** Prompt 1 xác minh hiện trạng; Prompt 2.1–2.4 triển khai backend/UI thanh toán mô phỏng và xuất/xem PDF; Prompt 3 review, sửa callback muộn và tổng kiểm thử; Prompt 4 xác nhận nghiệm thu thủ công, cập nhật tài liệu, commit và push. Không thay đổi schema/seed. Ngày 8–11 giữ nguyên kế hoạch và chưa bắt đầu.

## Quy trình Ngày 6 đã nghiệm thu

Ngày 6 được chia thành backend/UI khuyến mại (Prompt 2.1–2.2), backend mở đơn (2.3), POS/gọi món (2.4), cập nhật dòng và tính tiền (2.5), tích hợp khuyến mại động (2.6), review/tổng kiểm thử (Prompt 3) và hoàn thiện tài liệu/Git (Prompt 4). Kết quả, cảnh báo và ranh giới bàn giao Ngày 6–7 nằm trong `PROGRESS.md`.

### Hợp đồng đã triển khai với nền tảng bàn Ngày 5

Mở đơn khóa bàn bằng `SELECT ... FOR UPDATE`, xác nhận bàn đang hoạt động, kiểm tra đơn OPEN hiện có rồi tái sử dụng hoặc tạo đơn trong cùng transaction. UNIQUE trên `active_table_id` giữ tối đa một đơn OPEN mỗi bàn. Mutations của order khóa theo bàn → đơn → danh mục → món → chi tiết. Không có cột trạng thái bàn riêng.

## Quy trình triển khai Ngày 9

Thực hiện tuần tự và dừng chờ người dùng review sau từng prompt phụ:

1. **Prompt 1 — Chuẩn bị và thiết kế.** Chọn nhà cung cấp/model, rà soát service bán hàng thực tế, dữ liệu tối thiểu gửi đi, giới hạn và tiêu chí kiểm thử.
2. **Prompt 2.1 — AI Client và cấu hình.** Tạo client API có timeout/giới hạn; cấu hình bí mật bên ngoài repository.
3. **Prompt 2.2 — Nghiệp vụ gợi ý.** Lấy ứng viên qua `FoodService`, kiểm tra cấu trúc đầu ra, món, giá, ngân sách và khuyến mại.
4. **Prompt 2.3 — Chế độ dự phòng.** Thêm gợi ý theo quy tắc và nhãn phân biệt rõ khi AI không khả dụng.
5. **Prompt 2.4 — Giao diện chatbot.** Tích hợp JavaFX/FXML/CSS theo Warm Bistro Desktop và áp dụng `$unslop` khi triển khai/review.
6. **Prompt 2.5 — Tích hợp bán hàng.** Sau xác nhận, gọi service thực tế để thêm vào đơn đang mở và kiểm tra lại trạng thái/giá/quyền.
7. **Prompt 3 — Review và kiểm thử tích hợp.** Chạy test mặc định không cần API thật, review bảo mật, UI và hồi quy bán hàng/thanh toán.
8. **Prompt 4 — Nghiệm thu, commit và push.** Chỉ thực hiện sau review cuối và xác nhận người dùng.

Mỗi prompt phụ phải kiểm thử phần vừa triển khai, báo cáo kết quả và dừng để người dùng review. API thật chỉ được gọi khi đã có cấu hình và sự cho phép rõ ràng.

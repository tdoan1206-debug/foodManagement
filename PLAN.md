# Kế hoạch triển khai trong 11 ngày

Kế hoạch phân kỳ để mỗi giai đoạn có đầu ra rõ ràng. Chỉ thực hiện ngày được người dùng yêu cầu; các ngày sau chưa triển khai.

| Ngày | Phạm vi | Đầu ra dự kiến |
|---|---|---|
| 1 | Khởi tạo dự án và phân tích thiết kế | Maven/JavaFX khởi động, Git, tài liệu nền |
| 2 | MySQL, schema, JDBC và Model | CSDL có ràng buộc, kiểm thử kết nối |
| 3 | Đăng nhập, phân quyền và quản lý tài khoản | Luồng xác thực và quản trị tài khoản |
| 4 | Quản lý danh mục và món ăn | CRUD có kiểm tra dữ liệu, trạng thái, ảnh/khuyến mại |
| 5 | Quản lý bàn và trạng thái phục vụ | CRUD bàn và ràng buộc đơn đang mở — đã nghiệm thu PASS WITH WARNINGS |
| 6 | Quản lý khuyến mại trước; bán hàng, gọi món và chi tiết đơn | CRUD khuyến mại, tạo/mở đơn, thêm món, sửa số lượng/ghi chú và áp dụng khuyến mại |
| 7 | Thanh toán mô phỏng và hóa đơn PDF | Transaction thanh toán, chống trùng, PDF/in |
| 8 | Dashboard, lịch sử hóa đơn và thống kê | Truy vấn doanh thu và biểu đồ |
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

## Hạng mục chưa triển khai và đã chốt lịch

- **CRUD khuyến mại: CHƯA TRIỂN KHAI.** Hiện có truy vấn khuyến mại và kiểm tra điều kiện gán cho món, nhưng chưa có nghiệp vụ quản lý đầy đủ. Theo quyết định của người dùng, triển khai phần này ở đầu Ngày 6, trước nghiệp vụ bán hàng/gọi món.

## Quy trình triển khai Ngày 6

Chia theo nhóm nghiệp vụ, kiểm thử sau mỗi nhóm và dừng chờ người dùng review:

1. **Prompt 1 — Backend CRUD khuyến mại.** Service/DAO, quyền, validation, thời gian hiệu lực và kiểm thử.
2. **Prompt 2 — Giao diện quản lý khuyến mại.** Luồng tạo/xem/sửa/xóa hoặc ngừng sử dụng theo quy tắc đã thống nhất; kiểm thử FXML và tích hợp.
3. **Prompt 3 — Backend bàn và đơn đang mở.** Tạo/mở đơn, ràng buộc một đơn mở mỗi bàn và transaction cần thiết.
4. **Prompt 4 — Gọi món và chi tiết đơn.** Thêm món, cập nhật số lượng/ghi chú, snapshot giá và kiểm tra trạng thái món.
5. **Prompt 5 — Tích hợp khuyến mại và bán hàng.** Áp dụng quy tắc khuyến mại, tính tiền bằng `BigDecimal`, kiểm tra quyền/đơn và chạy hồi quy.

### Hợp đồng tạo đơn với nền tảng bàn Ngày 5

Prompt 3 Ngày 6 phải khóa dòng bàn bằng `SELECT ... FOR UPDATE`, kiểm tra bàn đang hoạt động và chưa có đơn OPEN, rồi tạo đơn OPEN trong cùng transaction. Giữ khóa đến khi commit/rollback; dùng UNIQUE trên `active_table_id` để bảo đảm mỗi bàn tối đa một đơn OPEN. Không tách bước kiểm tra bàn và tạo đơn thành các transaction độc lập, không thêm cột trạng thái phục vụ. Tái sử dụng `RestaurantTableService` và repository Ngày 5 khi phù hợp.

Mỗi prompt phải kiểm thử phần vừa triển khai, báo cáo kết quả và dừng để người dùng review trước khi chuyển sang prompt tiếp theo.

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

# Kịch bản demo 10–15 phút

## 1. Mở đầu — 1 phút

“FoodManagement là ứng dụng desktop JavaFX quản lý cửa hàng đồ ăn, tập trung vào phân quyền, bàn, gọi món, thanh toán mô phỏng, hóa đơn PDF và báo cáo.”

## 2. ADMIN — 5–6 phút

1. Đăng nhập `admin` / `Demo@123`.
2. Giới thiệu Dashboard: KPI, doanh thu, top món, trạng thái bàn.
3. Mở **Quản lý danh mục** và **Quản lý món ăn**; minh họa tìm kiếm, trạng thái và ảnh.
4. Mở **Quản lý bàn**; chỉ ra trạng thái còn trống/đang phục vụ.
5. Mở **Khuyến mại**; bật ưu đãi món chính.
6. Mở **Bán hàng**, chọn bàn, thêm món, sửa số lượng/ghi chú và chỉ ra giảm giá.
7. Thanh toán tiền mặt hoặc chuyển khoản mô phỏng; xem chi tiết và xuất PDF.
8. Mở **Lịch sử hóa đơn** và **Thống kê**.

Lời dẫn: “Giá và tổng tiền được tính ở Java/backend; chuyển khoản ở đây chỉ ghi nhận mô phỏng, không gọi ngân hàng.”

## 3. AI — 1–2 phút

Mở **Trợ lý AI**, nhập “Gợi ý combo cho 2 người, ngân sách 150.000 đồng”. Chỉ ra nhãn Gemini hoặc local fallback, kiểm tra món và giá, sau đó tự xác nhận nếu muốn thêm vào POS.

Lời dẫn: “AI chỉ đề xuất; Java xác minh ID, giá, số lượng và người dùng vẫn phải xác nhận.”

## 4. STAFF và phân quyền — 3–4 phút

1. Đăng xuất.
2. Đăng nhập `nhanvien1` / `Demo@123`.
3. Mở Dashboard, Bàn, Bán hàng, thanh toán, lịch sử và AI.
4. Chỉ ra các mục quản lý tài khoản, món, danh mục, khuyến mại và CRUD bàn bị ẩn/từ chối.

Lời dẫn: “STAFF phục vụ và thanh toán, còn dữ liệu cấu hình và quản trị chỉ dành cho ADMIN; service vẫn kiểm tra quyền dù giao diện đã ẩn nút.”

## 5. Kết thúc — 1 phút

Nêu rõ PDF là bản demo, thanh toán chuyển khoản là mô phỏng, chưa có đa chi nhánh và Gemini cần API key/Internet. Ảnh `UNVERIFIED` chỉ dùng cho demo cá nhân; xem nguồn tại [image-sources.md](image-sources.md).

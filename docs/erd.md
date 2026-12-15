# ERD sơ bộ

## Đối chiếu Ngày 8

Lịch sử, thống kê và Dashboard đọc các bảng hiện có, không thêm bảng hoặc quan hệ. `order_details` lưu tên và đơn giá món tại thời điểm gọi món, còn `invoices` lưu tổng, giảm giá và phương thức tại thanh toán. Schema chưa lưu snapshot tên bàn và tên nhân viên nên lịch sử hiển thị nhãn hiện hành. Không phân bổ giảm giá hóa đơn xuống từng món trong báo cáo.

Mô hình logic được hiện thực trong `database/schema.sql` cho MySQL 8.0.16 trở lên.

```mermaid
erDiagram
  ROLES ||--o{ USERS : grants
  USERS ||--o{ ORDERS : opens
  USERS ||--o{ INVOICES : settles
  RESTAURANT_TABLES ||--o{ ORDERS : serves
  CATEGORIES ||--o{ FOODS : groups
  PROMOTIONS o|--o{ FOODS : discounts
  ORDERS ||--o{ ORDER_DETAILS : contains
  FOODS ||--o{ ORDER_DETAILS : selected
  ORDERS ||--o| INVOICES : paid_as
```

## Thực thể và ràng buộc định hướng

- `roles`: mã vai trò duy nhất (`ADMIN`, `STAFF`) và tên.
- `users`: role FK, username UNIQUE, BCrypt hash, tên hiển thị và trạng thái.
- `restaurant_tables`: tên bàn UNIQUE, sức chứa, ghi chú và trạng thái hoạt động. Trạng thái đang phục vụ suy ra từ đơn `OPEN` để tránh hai nguồn dữ liệu trạng thái.
- `categories`: tên, mô tả và trạng thái hoạt động.
- `promotions`: `discount_percent DECIMAL(5,2)`, `starts_at`/`ends_at DATETIME` và trạng thái kích hoạt; món có FK promotion tùy chọn.
- `foods`: category/promotion FK, tên, giá `DECIMAL(12,2)`, mô tả, đường dẫn ảnh và trạng thái kinh doanh.
- `orders`: bàn, nhân viên tạo, trạng thái, thời điểm mở/đóng. Cột generated cùng UNIQUE đảm bảo tối đa một đơn `OPEN` mỗi bàn. Đơn OPEN có thể tạm thời không có chi tiết.
- `order_details`: order/food FK, số lượng từ 1–1000, snapshot tên món và `unit_price DECIMAL(12,2)`, ghi chú để giữ lịch sử. Không có snapshot promotion theo dòng.
- `invoices`: order UNIQUE chặn hóa đơn trùng; invoice number UNIQUE; subtotal, discount, total, tiền nhận và tiền thừa dùng `DECIMAL(14,2)`, cùng nhân viên thanh toán, phương thức (`CASH` hoặc `TRANSFER_SIMULATED`) và thời điểm. Schema lưu tổng discount của invoice, không lưu promotion/discount snapshot từng dòng.

Tất cả bảng dùng InnoDB và utf8mb4; FK dùng RESTRICT để bảo toàn lịch sử, index hỗ trợ khóa ngoại và trường tra cứu. CHECK được dùng cho sức chứa, trạng thái, số lượng, giá, thời gian khuyến mại và tính nhất quán phép tính hóa đơn. Tiền dùng DECIMAL, không dùng số thực dấu phẩy động. Schema không dùng DROP; seed không cập nhật các dòng đã tồn tại.

ERD này được đối chiếu lại với `database/schema.sql` khi hoàn tất Ngày 7; không thay đổi schema hoặc seed trong ngày này. Chính sách khuyến mại động cho order OPEN là nghiệp vụ đọc/tính giá ở tầng Service; schema không thêm cột trạng thái bàn hoặc cột tổng tiền order. Hóa đơn PDF lấy snapshot tên món/đơn giá và các tổng đã lưu; do schema không lưu tên bàn/nhân viên lịch sử, PDF hiển thị nhãn hiện tại. PDF là biên nhận demo, không phải hóa đơn điện tử thuế.

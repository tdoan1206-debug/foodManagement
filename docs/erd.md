# ERD sơ bộ

Mô hình logic được hiện thực trong `database/schema.sql` cho MySQL 8.0.16 trở lên.

```mermaid
erDiagram
  ROLES ||--o{ USERS : grants
  USERS ||--o{ ORDERS : opens
  USERS ||--o{ INVOICES : settles
  RESTAURANT_TABLES ||--o{ ORDERS : serves
  CATEGORIES ||--o{ FOODS : groups
  PROMOTIONS o|--o{ FOODS : discounts
  ORDERS ||--|{ ORDER_DETAILS : contains
  FOODS ||--o{ ORDER_DETAILS : selected
  ORDERS ||--o| INVOICES : paid_as
```

## Thực thể và ràng buộc định hướng

- `roles`: mã vai trò duy nhất (`ADMIN`, `STAFF`) và tên.
- `users`: role FK, username UNIQUE, BCrypt hash, tên hiển thị và trạng thái.
- `restaurant_tables`: tên bàn UNIQUE, sức chứa, ghi chú và trạng thái hoạt động. Trạng thái đang phục vụ suy ra từ đơn `OPEN` để tránh hai nguồn dữ liệu trạng thái.
- `categories`: tên, mô tả và trạng thái hoạt động.
- `promotions`: phần trăm giảm và khoảng thời gian có hiệu lực; món có FK promotion tùy chọn.
- `foods`: category/promotion FK, tên, giá DECIMAL, mô tả, đường dẫn ảnh và trạng thái kinh doanh.
- `orders`: bàn, nhân viên tạo, trạng thái, thời điểm mở/đóng. Cột generated cùng UNIQUE đảm bảo tối đa một đơn `OPEN` mỗi bàn.
- `order_details`: order/food FK, số lượng dương, snapshot tên/giá DECIMAL và ghi chú để giữ lịch sử.
- `invoices`: order UNIQUE chặn hóa đơn trùng, nhân viên thanh toán, tổng/giảm giá/đã nhận/tiền thừa DECIMAL, phương thức mô phỏng và thời điểm.

Tất cả bảng dùng InnoDB và utf8mb4; FK dùng RESTRICT để bảo toàn lịch sử, index hỗ trợ khóa ngoại và trường tra cứu. CHECK được dùng cho sức chứa, trạng thái, số lượng, giá, thời gian khuyến mại và tính nhất quán phép tính hóa đơn. Tiền dùng DECIMAL, không dùng số thực dấu phẩy động. Schema không dùng DROP; seed không cập nhật các dòng đã tồn tại.

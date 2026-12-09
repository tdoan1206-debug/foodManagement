# ERD sơ bộ

Mô hình logic định hướng cho MySQL 8; schema SQL và chi tiết kiểu/ràng buộc sẽ được tạo trong giai đoạn DB.

```mermaid
erDiagram
  ROLES ||--o{ USERS : grants
  USERS ||--o{ ORDERS : opens
  USERS ||--o{ INVOICES : settles
  RESTAURANT_TABLES ||--o{ ORDERS : serves
  CATEGORIES ||--o{ FOODS : groups
  ORDERS ||--|{ ORDER_DETAILS : contains
  FOODS ||--o{ ORDER_DETAILS : selected
  ORDERS ||--o| INVOICES : paid_as
  PROMOTIONS }o--o{ FOODS : applies_to
```

## Thực thể và ràng buộc định hướng

- `roles`: mã vai trò duy nhất (ADMIN, STAFF), tên.
- `users`: role FK, username UNIQUE, BCrypt hash, tên hiển thị, trạng thái.
- `restaurant_tables`: tên bàn UNIQUE, sức chứa, ghi chú, trạng thái hoạt động; tình trạng phục vụ suy ra hoặc đồng bộ theo order mở.
- `categories`: tên, trạng thái hoạt động.
- `foods`: category FK, tên, giá DECIMAL, mô tả, ảnh, trạng thái kinh doanh.
- `orders`: bàn, nhân viên tạo, trạng thái, thời điểm tạo; ràng buộc nghiệp vụ tối đa một đơn mở/bàn.
- `order_details`: order/food FK, số lượng dương, snapshot tên/giá DECIMAL và ghi chú để giữ lịch sử.
- `invoices`: order UNIQUE để chặn thanh toán trùng, nhân viên thanh toán, tổng/giảm giá/đã nhận/tiền thừa DECIMAL, phương thức và thời điểm.
- `promotions`: thời gian hiệu lực, loại/giá trị giảm, trạng thái; liên kết món sẽ dùng bảng nối nếu áp dụng ở cấp món.

Tất cả bảng dùng InnoDB và utf8mb4, FK có chiến lược xóa hạn chế để bảo toàn lịch sử, index trên khóa ngoại và trường tra cứu. Tiền dùng DECIMAL, không dùng số thực dấu phẩy động.

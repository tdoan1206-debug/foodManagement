-- Demo data only. Demo accounts all use password: Demo@123 (BCrypt, cost 10).
-- Deterministic primary IDs and no-op duplicate handling make this seed repeatable:
-- rerunning it does not duplicate rows or overwrite edits to existing rows.
USE food_management;

INSERT INTO roles (id, code, name) VALUES
    (1, 'ADMIN', 'Quản trị viên'),
    (2, 'STAFF', 'Nhân viên')
ON DUPLICATE KEY UPDATE id = id;

INSERT INTO users (id, role_id, username, password_hash, full_name, is_active) VALUES
    (1, 1, 'admin', '$2a$10$cv/rwJpH79iWNZsZlMBjPOATTnRF3715pNTwXAVxANr1z0aSgP2O2', 'Quản trị demo', TRUE),
    (2, 2, 'nhanvien1', '$2a$10$cv/rwJpH79iWNZsZlMBjPOATTnRF3715pNTwXAVxANr1z0aSgP2O2', 'Nhân viên demo 1', TRUE),
    (3, 2, 'nhanvien2', '$2a$10$cv/rwJpH79iWNZsZlMBjPOATTnRF3715pNTwXAVxANr1z0aSgP2O2', 'Nhân viên demo 2', TRUE),
    (4, 2, 'nhanvien3', '$2a$10$cv/rwJpH79iWNZsZlMBjPOATTnRF3715pNTwXAVxANr1z0aSgP2O2', 'Nhân viên demo 3', TRUE)
ON DUPLICATE KEY UPDATE id = id;

INSERT INTO restaurant_tables (id, table_name, capacity, note, is_active) VALUES
    (1, 'Bàn 01', 2, NULL, TRUE), (2, 'Bàn 02', 2, NULL, TRUE),
    (3, 'Bàn 03', 4, NULL, TRUE), (4, 'Bàn 04', 4, NULL, TRUE),
    (5, 'Bàn 05', 4, NULL, TRUE), (6, 'Bàn 06', 4, NULL, TRUE),
    (7, 'Bàn 07', 4, NULL, TRUE), (8, 'Bàn 08', 6, NULL, TRUE),
    (9, 'Bàn 09', 6, NULL, TRUE), (10, 'Bàn 10', 6, NULL, TRUE),
    (11, 'Bàn 11', 8, 'Bàn gần cửa sổ', TRUE), (12, 'Bàn 12', 8, 'Bàn nhóm', TRUE)
ON DUPLICATE KEY UPDATE id = id;

INSERT INTO categories (id, name, description, is_active) VALUES
    (1, 'Món chính', 'Các món ăn no', TRUE),
    (2, 'Món ăn nhẹ', 'Món khai vị và ăn nhẹ', TRUE),
    (3, 'Đồ uống', 'Nước giải khát', TRUE),
    (4, 'Tráng miệng', 'Món ngọt sau bữa ăn', TRUE),
    (5, 'Món chay', 'Món ăn không sử dụng thịt', TRUE)
ON DUPLICATE KEY UPDATE id = id;

INSERT INTO promotions (id, name, discount_percent, starts_at, ends_at, is_active) VALUES
    (1, 'Ưu đãi món chính demo', 10.00, '2020-01-01 00:00:00', '2099-12-31 23:59:59', TRUE),
    (2, 'Ưu đãi đồ uống demo', 5.00, '2020-01-01 00:00:00', '2099-12-31 23:59:59', TRUE)
ON DUPLICATE KEY UPDATE id = id;

INSERT INTO foods (id, category_id, promotion_id, name, description, price, image_path, is_available) VALUES
    (1, 1, 1, 'Cơm gà nướng', 'Cơm nóng ăn kèm gà nướng và rau', 55000, NULL, TRUE),
    (2, 1, 1, 'Cơm sườn bì chả', 'Cơm tấm sườn, bì và chả trứng', 60000, NULL, TRUE),
    (3, 1, 1, 'Phở bò', 'Phở bò truyền thống', 65000, NULL, TRUE),
    (4, 1, 1, 'Bún chả Hà Nội', 'Bún, chả nướng và nước chấm', 60000, NULL, TRUE),
    (5, 1, 1, 'Mì xào hải sản', 'Mì xào với tôm, mực và rau', 72000, NULL, TRUE),
    (6, 1, 1, 'Cơm chiên dương châu', 'Cơm chiên trứng, tôm và rau củ', 58000, NULL, TRUE),
    (7, 1, 1, 'Bò lúc lắc', 'Bò áp chảo ăn kèm khoai tây', 95000, NULL, TRUE),
    (8, 1, 1, 'Bún bò Huế', 'Bún bò vị Huế, nước dùng đậm đà', 65000, NULL, TRUE),
    (9, 2, NULL, 'Gỏi cuốn tôm thịt', 'Gỏi cuốn tươi, dùng kèm nước chấm', 35000, NULL, TRUE),
    (10, 2, NULL, 'Khoai tây chiên', 'Khoai tây chiên giòn', 30000, NULL, TRUE),
    (11, 2, NULL, 'Chả giò', 'Chả giò chiên giòn, phần 4 cuốn', 40000, NULL, TRUE),
    (12, 2, NULL, 'Salad rau trộn', 'Rau xanh và sốt mè rang', 42000, NULL, TRUE),
    (13, 3, 2, 'Trà đào cam sả', 'Trà đào thơm mát', 35000, NULL, TRUE),
    (14, 3, 2, 'Cà phê sữa đá', 'Cà phê phin Việt Nam', 28000, NULL, TRUE),
    (15, 3, 2, 'Nước ép cam', 'Nước cam tươi', 38000, NULL, TRUE),
    (16, 3, 2, 'Trà tắc', 'Trà tắc giải khát', 22000, NULL, TRUE),
    (17, 3, 2, 'Nước suối', 'Chai 500 ml', 15000, NULL, TRUE),
    (18, 3, 2, 'Sinh tố bơ', 'Sinh tố bơ tươi', 42000, NULL, TRUE),
    (19, 4, NULL, 'Bánh flan', 'Bánh flan caramel', 20000, NULL, TRUE),
    (20, 4, NULL, 'Chè khúc bạch', 'Chè khúc bạch trái cây', 32000, NULL, TRUE),
    (21, 4, NULL, 'Rau câu dừa', 'Rau câu vị dừa', 18000, NULL, TRUE),
    (22, 5, NULL, 'Đậu hũ sốt nấm', 'Đậu hũ non sốt nấm', 48000, NULL, TRUE),
    (23, 5, NULL, 'Cơm chiên rau củ', 'Cơm chiên rau củ theo mùa', 45000, NULL, TRUE),
    (24, 5, NULL, 'Bún xào chay', 'Bún xào đậu hũ và rau củ', 47000, NULL, TRUE)
ON DUPLICATE KEY UPDATE id = id;

-- 30 paid demo orders for dashboard/report demonstrations, spread across 30 days.
INSERT INTO orders (id, table_id, created_by, status, opened_at, closed_at) VALUES
    (101,1,2,'PAID',DATE_SUB(NOW(),INTERVAL 1 DAY),DATE_SUB(NOW(),INTERVAL 1 DAY)),
    (102,2,3,'PAID',DATE_SUB(NOW(),INTERVAL 2 DAY),DATE_SUB(NOW(),INTERVAL 2 DAY)),
    (103,3,4,'PAID',DATE_SUB(NOW(),INTERVAL 3 DAY),DATE_SUB(NOW(),INTERVAL 3 DAY)),
    (104,4,2,'PAID',DATE_SUB(NOW(),INTERVAL 4 DAY),DATE_SUB(NOW(),INTERVAL 4 DAY)),
    (105,5,3,'PAID',DATE_SUB(NOW(),INTERVAL 5 DAY),DATE_SUB(NOW(),INTERVAL 5 DAY)),
    (106,6,4,'PAID',DATE_SUB(NOW(),INTERVAL 6 DAY),DATE_SUB(NOW(),INTERVAL 6 DAY)),
    (107,7,2,'PAID',DATE_SUB(NOW(),INTERVAL 7 DAY),DATE_SUB(NOW(),INTERVAL 7 DAY)),
    (108,8,3,'PAID',DATE_SUB(NOW(),INTERVAL 8 DAY),DATE_SUB(NOW(),INTERVAL 8 DAY)),
    (109,9,4,'PAID',DATE_SUB(NOW(),INTERVAL 9 DAY),DATE_SUB(NOW(),INTERVAL 9 DAY)),
    (110,10,2,'PAID',DATE_SUB(NOW(),INTERVAL 10 DAY),DATE_SUB(NOW(),INTERVAL 10 DAY)),
    (111,11,3,'PAID',DATE_SUB(NOW(),INTERVAL 11 DAY),DATE_SUB(NOW(),INTERVAL 11 DAY)),
    (112,12,4,'PAID',DATE_SUB(NOW(),INTERVAL 12 DAY),DATE_SUB(NOW(),INTERVAL 12 DAY)),
    (113,1,2,'PAID',DATE_SUB(NOW(),INTERVAL 13 DAY),DATE_SUB(NOW(),INTERVAL 13 DAY)),
    (114,2,3,'PAID',DATE_SUB(NOW(),INTERVAL 14 DAY),DATE_SUB(NOW(),INTERVAL 14 DAY)),
    (115,3,4,'PAID',DATE_SUB(NOW(),INTERVAL 15 DAY),DATE_SUB(NOW(),INTERVAL 15 DAY)),
    (116,4,2,'PAID',DATE_SUB(NOW(),INTERVAL 16 DAY),DATE_SUB(NOW(),INTERVAL 16 DAY)),
    (117,5,3,'PAID',DATE_SUB(NOW(),INTERVAL 17 DAY),DATE_SUB(NOW(),INTERVAL 17 DAY)),
    (118,6,4,'PAID',DATE_SUB(NOW(),INTERVAL 18 DAY),DATE_SUB(NOW(),INTERVAL 18 DAY)),
    (119,7,2,'PAID',DATE_SUB(NOW(),INTERVAL 19 DAY),DATE_SUB(NOW(),INTERVAL 19 DAY)),
    (120,8,3,'PAID',DATE_SUB(NOW(),INTERVAL 20 DAY),DATE_SUB(NOW(),INTERVAL 20 DAY)),
    (121,9,4,'PAID',DATE_SUB(NOW(),INTERVAL 21 DAY),DATE_SUB(NOW(),INTERVAL 21 DAY)),
    (122,10,2,'PAID',DATE_SUB(NOW(),INTERVAL 22 DAY),DATE_SUB(NOW(),INTERVAL 22 DAY)),
    (123,11,3,'PAID',DATE_SUB(NOW(),INTERVAL 23 DAY),DATE_SUB(NOW(),INTERVAL 23 DAY)),
    (124,12,4,'PAID',DATE_SUB(NOW(),INTERVAL 24 DAY),DATE_SUB(NOW(),INTERVAL 24 DAY)),
    (125,1,2,'PAID',DATE_SUB(NOW(),INTERVAL 25 DAY),DATE_SUB(NOW(),INTERVAL 25 DAY)),
    (126,2,3,'PAID',DATE_SUB(NOW(),INTERVAL 26 DAY),DATE_SUB(NOW(),INTERVAL 26 DAY)),
    (127,3,4,'PAID',DATE_SUB(NOW(),INTERVAL 27 DAY),DATE_SUB(NOW(),INTERVAL 27 DAY)),
    (128,4,2,'PAID',DATE_SUB(NOW(),INTERVAL 28 DAY),DATE_SUB(NOW(),INTERVAL 28 DAY)),
    (129,5,3,'PAID',DATE_SUB(NOW(),INTERVAL 29 DAY),DATE_SUB(NOW(),INTERVAL 29 DAY)),
    (130,6,4,'PAID',DATE_SUB(NOW(),INTERVAL 30 DAY),DATE_SUB(NOW(),INTERVAL 30 DAY)),
    (131,7,2,'OPEN',NOW(),NULL)
ON DUPLICATE KEY UPDATE id = id;

INSERT INTO order_details (id, order_id, food_id, food_name_snapshot, quantity, unit_price, note) VALUES
    (101,101,1,'Cơm gà nướng',2,55000,NULL), (102,102,2,'Cơm sườn bì chả',1,60000,NULL),
    (103,103,3,'Phở bò',2,65000,NULL), (104,104,4,'Bún chả Hà Nội',1,60000,NULL),
    (105,105,5,'Mì xào hải sản',1,72000,NULL), (106,106,6,'Cơm chiên dương châu',2,58000,NULL),
    (107,107,7,'Bò lúc lắc',1,95000,NULL), (108,108,8,'Bún bò Huế',1,65000,NULL),
    (109,109,9,'Gỏi cuốn tôm thịt',2,35000,NULL), (110,110,10,'Khoai tây chiên',1,30000,NULL),
    (111,111,11,'Chả giò',2,40000,NULL), (112,112,12,'Salad rau trộn',1,42000,NULL),
    (113,113,13,'Trà đào cam sả',2,35000,NULL), (114,114,14,'Cà phê sữa đá',2,28000,NULL),
    (115,115,15,'Nước ép cam',1,38000,NULL), (116,116,16,'Trà tắc',3,22000,NULL),
    (117,117,17,'Nước suối',4,15000,NULL), (118,118,18,'Sinh tố bơ',1,42000,NULL),
    (119,119,19,'Bánh flan',2,20000,NULL), (120,120,20,'Chè khúc bạch',1,32000,NULL),
    (121,121,21,'Rau câu dừa',2,18000,NULL), (122,122,22,'Đậu hũ sốt nấm',1,48000,NULL),
    (123,123,23,'Cơm chiên rau củ',2,45000,NULL), (124,124,24,'Bún xào chay',1,47000,NULL),
    (125,125,1,'Cơm gà nướng',1,55000,NULL), (126,126,3,'Phở bò',1,65000,NULL),
    (127,127,6,'Cơm chiên dương châu',1,58000,NULL), (128,128,9,'Gỏi cuốn tôm thịt',3,35000,NULL),
    (129,129,13,'Trà đào cam sả',2,35000,NULL), (130,130,7,'Bò lúc lắc',1,95000,NULL),
    (131,131,1,'Cơm gà nướng',1,55000,'Ít cay')
ON DUPLICATE KEY UPDATE id = id;

INSERT INTO invoices (id, invoice_number, order_id, settled_by, subtotal, discount_amount,
                      total_amount, amount_received, change_amount, payment_method, paid_at) VALUES
    (101,'DEMO-2026-0101',101,2,110000,0,110000,120000,10000,'CASH',DATE_SUB(NOW(),INTERVAL 1 DAY)),
    (102,'DEMO-2026-0102',102,3,60000,0,60000,60000,0,'TRANSFER_SIMULATED',DATE_SUB(NOW(),INTERVAL 2 DAY)),
    (103,'DEMO-2026-0103',103,4,130000,0,130000,150000,20000,'CASH',DATE_SUB(NOW(),INTERVAL 3 DAY)),
    (104,'DEMO-2026-0104',104,2,60000,0,60000,60000,0,'TRANSFER_SIMULATED',DATE_SUB(NOW(),INTERVAL 4 DAY)),
    (105,'DEMO-2026-0105',105,3,72000,0,72000,100000,28000,'CASH',DATE_SUB(NOW(),INTERVAL 5 DAY)),
    (106,'DEMO-2026-0106',106,4,116000,0,116000,120000,4000,'CASH',DATE_SUB(NOW(),INTERVAL 6 DAY)),
    (107,'DEMO-2026-0107',107,2,95000,0,95000,100000,5000,'CASH',DATE_SUB(NOW(),INTERVAL 7 DAY)),
    (108,'DEMO-2026-0108',108,3,65000,0,65000,65000,0,'TRANSFER_SIMULATED',DATE_SUB(NOW(),INTERVAL 8 DAY)),
    (109,'DEMO-2026-0109',109,4,70000,0,70000,100000,30000,'CASH',DATE_SUB(NOW(),INTERVAL 9 DAY)),
    (110,'DEMO-2026-0110',110,2,30000,0,30000,50000,20000,'CASH',DATE_SUB(NOW(),INTERVAL 10 DAY)),
    (111,'DEMO-2026-0111',111,3,80000,0,80000,80000,0,'TRANSFER_SIMULATED',DATE_SUB(NOW(),INTERVAL 11 DAY)),
    (112,'DEMO-2026-0112',112,4,42000,0,42000,50000,8000,'CASH',DATE_SUB(NOW(),INTERVAL 12 DAY)),
    (113,'DEMO-2026-0113',113,2,70000,0,70000,100000,30000,'CASH',DATE_SUB(NOW(),INTERVAL 13 DAY)),
    (114,'DEMO-2026-0114',114,3,56000,0,56000,60000,4000,'CASH',DATE_SUB(NOW(),INTERVAL 14 DAY)),
    (115,'DEMO-2026-0115',115,4,38000,0,38000,50000,12000,'CASH',DATE_SUB(NOW(),INTERVAL 15 DAY)),
    (116,'DEMO-2026-0116',116,2,66000,0,66000,70000,4000,'CASH',DATE_SUB(NOW(),INTERVAL 16 DAY)),
    (117,'DEMO-2026-0117',117,3,60000,0,60000,60000,0,'TRANSFER_SIMULATED',DATE_SUB(NOW(),INTERVAL 17 DAY)),
    (118,'DEMO-2026-0118',118,4,42000,0,42000,50000,8000,'CASH',DATE_SUB(NOW(),INTERVAL 18 DAY)),
    (119,'DEMO-2026-0119',119,2,40000,0,40000,50000,10000,'CASH',DATE_SUB(NOW(),INTERVAL 19 DAY)),
    (120,'DEMO-2026-0120',120,3,32000,0,32000,50000,18000,'CASH',DATE_SUB(NOW(),INTERVAL 20 DAY)),
    (121,'DEMO-2026-0121',121,4,36000,0,36000,40000,4000,'CASH',DATE_SUB(NOW(),INTERVAL 21 DAY)),
    (122,'DEMO-2026-0122',122,2,48000,0,48000,50000,2000,'CASH',DATE_SUB(NOW(),INTERVAL 22 DAY)),
    (123,'DEMO-2026-0123',123,3,90000,0,90000,100000,10000,'CASH',DATE_SUB(NOW(),INTERVAL 23 DAY)),
    (124,'DEMO-2026-0124',124,4,47000,0,47000,50000,3000,'CASH',DATE_SUB(NOW(),INTERVAL 24 DAY)),
    (125,'DEMO-2026-0125',125,2,55000,0,55000,60000,5000,'CASH',DATE_SUB(NOW(),INTERVAL 25 DAY)),
    (126,'DEMO-2026-0126',126,3,65000,0,65000,65000,0,'TRANSFER_SIMULATED',DATE_SUB(NOW(),INTERVAL 26 DAY)),
    (127,'DEMO-2026-0127',127,4,58000,0,58000,60000,2000,'CASH',DATE_SUB(NOW(),INTERVAL 27 DAY)),
    (128,'DEMO-2026-0128',128,2,105000,0,105000,120000,15000,'CASH',DATE_SUB(NOW(),INTERVAL 28 DAY)),
    (129,'DEMO-2026-0129',129,3,70000,0,70000,70000,0,'TRANSFER_SIMULATED',DATE_SUB(NOW(),INTERVAL 29 DAY)),
    (130,'DEMO-2026-0130',130,4,95000,0,95000,100000,5000,'CASH',DATE_SUB(NOW(),INTERVAL 30 DAY))
ON DUPLICATE KEY UPDATE id = id;

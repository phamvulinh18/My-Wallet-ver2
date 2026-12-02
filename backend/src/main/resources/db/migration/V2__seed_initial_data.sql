-- Seed tien te mac dinh & danh muc he thong
INSERT IGNORE INTO TienTe (code, name, symbol, exchange_rate_to_vnd) VALUES
('VND', 'Việt Nam Đồng', 'đ', 1.0000),
('USD', 'US Dollar', '$', 25400.0000),
('EUR', 'Euro', '€', 27200.0000),
('JPY', 'Japanese Yen', '¥', 165.0000),
('KRW', 'South Korean Won', '₩', 18.5000),
('GBP', 'British Pound', '£', 32100.0000);

INSERT INTO DanhMuc (user_id, name, type, icon_key, color_hex, is_system)
SELECT NULL, 'Mua sắm', 'EXPENSE', 'shopping_bag', '#EC4899', 1
WHERE NOT EXISTS (SELECT 1 FROM DanhMuc WHERE name = 'Mua sắm' AND is_system = 1);

INSERT INTO DanhMuc (user_id, name, type, icon_key, color_hex, is_system)
SELECT NULL, 'Ăn uống', 'EXPENSE', 'restaurant', '#22C55E', 1
WHERE NOT EXISTS (SELECT 1 FROM DanhMuc WHERE name = 'Ăn uống' AND is_system = 1);

INSERT INTO DanhMuc (user_id, name, type, icon_key, color_hex, is_system)
SELECT NULL, 'Cà phê', 'EXPENSE', 'coffee', '#D97706', 1
WHERE NOT EXISTS (SELECT 1 FROM DanhMuc WHERE name = 'Cà phê' AND is_system = 1);

INSERT INTO DanhMuc (user_id, name, type, icon_key, color_hex, is_system)
SELECT NULL, 'Di chuyển', 'EXPENSE', 'bus', '#0284C7', 1
WHERE NOT EXISTS (SELECT 1 FROM DanhMuc WHERE name = 'Di chuyển' AND is_system = 1);

INSERT INTO DanhMuc (user_id, name, type, icon_key, color_hex, is_system)
SELECT NULL, 'Hóa đơn', 'EXPENSE', 'receipt', '#8B5CF6', 1
WHERE NOT EXISTS (SELECT 1 FROM DanhMuc WHERE name = 'Hóa đơn' AND is_system = 1);

INSERT INTO DanhMuc (user_id, name, type, icon_key, color_hex, is_system)
SELECT NULL, 'Lương', 'INCOME', 'salary', '#10B981', 1
WHERE NOT EXISTS (SELECT 1 FROM DanhMuc WHERE name = 'Lương' AND is_system = 1);

INSERT INTO DanhMuc (user_id, name, type, icon_key, color_hex, is_system)
SELECT NULL, 'Khác', 'EXPENSE', 'more', '#64748B', 1
WHERE NOT EXISTS (SELECT 1 FROM DanhMuc WHERE name = 'Khác' AND is_system = 1);

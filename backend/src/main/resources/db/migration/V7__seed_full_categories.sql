-- Bổ sung đầy đủ danh mục Chi tiêu & Thu nhập mặc định hệ thống cho Admin & Client
INSERT INTO DanhMuc (user_id, name, type, icon_key, color_hex, is_system, is_enabled)
SELECT NULL, 'Giải trí', 'EXPENSE', 'gamepad', '#8B5CF6', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM DanhMuc WHERE name = 'Giải trí' AND is_system = 1);

INSERT INTO DanhMuc (user_id, name, type, icon_key, color_hex, is_system, is_enabled)
SELECT NULL, 'Sức khỏe', 'EXPENSE', 'heart', '#EF4444', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM DanhMuc WHERE name = 'Sức khỏe' AND is_system = 1);

INSERT INTO DanhMuc (user_id, name, type, icon_key, color_hex, is_system, is_enabled)
SELECT NULL, 'Giáo dục', 'EXPENSE', 'book', '#3B82F6', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM DanhMuc WHERE name = 'Giáo dục' AND is_system = 1);

INSERT INTO DanhMuc (user_id, name, type, icon_key, color_hex, is_system, is_enabled)
SELECT NULL, 'Quà tặng', 'INCOME', 'gift', '#EC4899', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM DanhMuc WHERE name = 'Quà tặng' AND is_system = 1);

INSERT INTO DanhMuc (user_id, name, type, icon_key, color_hex, is_system, is_enabled)
SELECT NULL, 'Thưởng', 'INCOME', 'star', '#F59E0B', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM DanhMuc WHERE name = 'Thưởng' AND is_system = 1);

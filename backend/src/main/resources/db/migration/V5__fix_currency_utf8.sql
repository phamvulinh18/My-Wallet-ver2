UPDATE TienTe SET name = 'Việt Nam Đồng', symbol = 'đ' WHERE code = 'VND';
UPDATE TienTe SET name = 'US Dollar', symbol = '$' WHERE code = 'USD';
UPDATE TienTe SET name = 'Euro', symbol = '€' WHERE code = 'EUR';
UPDATE TienTe SET name = 'Japanese Yen', symbol = '¥' WHERE code = 'JPY';
UPDATE TienTe SET name = 'South Korean Won', symbol = 'KRW' WHERE code = 'KRW';
UPDATE TienTe SET name = 'British Pound', symbol = '£' WHERE code = 'GBP';
DELETE FROM DanhGiaUngDung WHERE comment = 'TCP Verify Feedback';
DELETE FROM ThongBao WHERE content LIKE 'Về góp ý #%: Admin TCP verified';

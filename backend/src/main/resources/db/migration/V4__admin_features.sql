-- Mở rộng CSDL cho 6 phân hệ Quản trị Admin (TCP Socket)
ALTER TABLE DanhMuc
    ADD COLUMN is_enabled TINYINT(1) NOT NULL DEFAULT 1;

ALTER TABLE TienTe
    ADD COLUMN is_default TINYINT(1) NOT NULL DEFAULT 0,
    ADD COLUMN is_enabled TINYINT(1) NOT NULL DEFAULT 1;

UPDATE TienTe SET is_default = 1 WHERE code = 'VND';

ALTER TABLE DanhGiaUngDung
    ADD COLUMN category VARCHAR(30) NOT NULL DEFAULT 'SUPPORT',
    ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'OPEN';

CREATE TABLE IF NOT EXISTS NhatKyQuanTri (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    admin_username VARCHAR(80) NOT NULL,
    action_type VARCHAR(40) NOT NULL,
    target_label VARCHAR(160) NULL,
    detail TEXT NULL,
    client_addr VARCHAR(80) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS CauHinhHeThong (
    setting_key VARCHAR(80) PRIMARY KEY,
    setting_value VARCHAR(255) NOT NULL,
    description VARCHAR(255) NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT IGNORE INTO CauHinhHeThong (setting_key, setting_value, description) VALUES
('app_name', 'My Wallet TCP', 'Tên hiển thị hệ thống'),
('allow_registration', 'true', 'Cho phép người dùng mới đăng ký tài khoản'),
('single_session', 'true', 'Giới hạn 1 tài khoản / 1 thiết bị hoạt động'),
('maintenance_mode', 'false', 'Chế độ bảo trì (chỉ Admin được truy cập)'),
('support_email', 'support@mywallet.vn', 'Email tiếp nhận hỗ trợ');

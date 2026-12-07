CREATE TABLE IF NOT EXISTS NhatKyNguoiDung (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    username VARCHAR(80) NOT NULL,
    action_type VARCHAR(40) NOT NULL,
    action_label VARCHAR(160) NOT NULL,
    detail VARCHAR(255) NULL,
    packet_type VARCHAR(20) NOT NULL DEFAULT 'STRING',
    client_addr VARCHAR(80) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_nknd_user (user_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

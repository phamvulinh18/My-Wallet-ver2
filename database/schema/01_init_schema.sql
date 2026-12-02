-- My Wallet Database Schema (9 bang chuan docs/DATABASE.md)
-- Tuong thich MariaDB 10.4+ / MySQL 8.0+

CREATE TABLE IF NOT EXISTS NguoiDung (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(80) NOT NULL,
    email VARCHAR(150) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(120) NULL,
    avatar_url LONGTEXT NULL,
    default_currency VARCHAR(10) NOT NULL DEFAULT 'VND',
    app_language VARCHAR(16) NOT NULL DEFAULT 'vi',
    voice_language VARCHAR(16) NOT NULL DEFAULT 'vi',
    onboarding_completed TINYINT(1) NOT NULL DEFAULT 0,
    role VARCHAR(20) NOT NULL DEFAULT 'USER',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_nguoidung_username UNIQUE (username),
    CONSTRAINT uk_nguoidung_email UNIQUE (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS TienTe (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(10) NOT NULL,
    name VARCHAR(100) NOT NULL,
    symbol VARCHAR(12) NOT NULL,
    exchange_rate_to_vnd DECIMAL(18, 4) NOT NULL DEFAULT 1.0000,
    CONSTRAINT uk_tiente_code UNIQUE (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS ViTien (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    currency_id BIGINT NOT NULL,
    name VARCHAR(80) NOT NULL,
    wallet_type VARCHAR(30) NOT NULL DEFAULT 'CASH',
    balance BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_vitien_user FOREIGN KEY (user_id) REFERENCES NguoiDung(id) ON DELETE CASCADE,
    CONSTRAINT fk_vitien_currency FOREIGN KEY (currency_id) REFERENCES TienTe(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS DanhMuc (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NULL,
    name VARCHAR(80) NOT NULL,
    type VARCHAR(20) NOT NULL DEFAULT 'EXPENSE',
    icon_key VARCHAR(50) NOT NULL DEFAULT 'more',
    color_hex VARCHAR(16) NOT NULL DEFAULT '#64748B',
    is_system TINYINT(1) NOT NULL DEFAULT 1,
    CONSTRAINT fk_danhmuc_user FOREIGN KEY (user_id) REFERENCES NguoiDung(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS GiaoDich (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    client_uuid VARCHAR(64) NOT NULL,
    user_id BIGINT NOT NULL,
    wallet_id BIGINT NOT NULL,
    target_wallet_id BIGINT NULL,
    category_id BIGINT NULL,
    title VARCHAR(180) NOT NULL,
    category_name VARCHAR(80) NOT NULL,
    wallet_name VARCHAR(60) NOT NULL,
    type VARCHAR(20) NOT NULL DEFAULT 'EXPENSE',
    amount BIGINT NOT NULL,
    tx_date VARCHAR(20) NOT NULL,
    tx_time VARCHAR(10) NOT NULL,
    latitude DOUBLE NOT NULL DEFAULT 0,
    longitude DOUBLE NOT NULL DEFAULT 0,
    location_name VARCHAR(180) NULL,
    has_receipt_photo TINYINT(1) NOT NULL DEFAULT 0,
    note TEXT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_giaodich_client_uuid UNIQUE (client_uuid),
    CONSTRAINT fk_giaodich_user FOREIGN KEY (user_id) REFERENCES NguoiDung(id) ON DELETE CASCADE,
    CONSTRAINT fk_giaodich_wallet FOREIGN KEY (wallet_id) REFERENCES ViTien(id),
    CONSTRAINT fk_giaodich_target_wallet FOREIGN KEY (target_wallet_id) REFERENCES ViTien(id),
    CONSTRAINT fk_giaodich_category FOREIGN KEY (category_id) REFERENCES DanhMuc(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS HinhAnhGiaoDich (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    transaction_id BIGINT NOT NULL,
    image_url LONGTEXT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_hinhanh_giaodich FOREIGN KEY (transaction_id) REFERENCES GiaoDich(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS NganSach (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    category_id BIGINT NOT NULL,
    limit_amount BIGINT NOT NULL DEFAULT 0,
    period_type VARCHAR(20) NOT NULL DEFAULT 'MONTH',
    start_date VARCHAR(20) NOT NULL,
    end_date VARCHAR(20) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_ngansach_user FOREIGN KEY (user_id) REFERENCES NguoiDung(id) ON DELETE CASCADE,
    CONSTRAINT fk_ngansach_category FOREIGN KEY (category_id) REFERENCES DanhMuc(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS ThongBao (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(160) NOT NULL,
    content TEXT NOT NULL,
    is_read TINYINT(1) NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_thongbao_user FOREIGN KEY (user_id) REFERENCES NguoiDung(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS DanhGiaUngDung (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    rating INT NOT NULL,
    comment TEXT NULL,
    admin_reply TEXT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_danhgia_user FOREIGN KEY (user_id) REFERENCES NguoiDung(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

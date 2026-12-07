-- Support monthly budget rollover (Ngân sách lũy kế / chuyển số dư sang tháng sau)
ALTER TABLE NganSach
    ADD COLUMN rollover_enabled TINYINT(1) NOT NULL DEFAULT 0 AFTER end_date,
    ADD COLUMN carry_over_mode VARCHAR(20) NOT NULL DEFAULT 'POSITIVE_ONLY' AFTER rollover_enabled;

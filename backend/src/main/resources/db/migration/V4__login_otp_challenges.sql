-- =====================================================================
-- FINOVA Flyway Migration V4: Login OTP Challenges Table
-- MySQL 8.x Compatible (uses information_schema + dynamic SQL)
-- =====================================================================

CREATE TABLE IF NOT EXISTS login_otp_challenges (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    challenge_id VARCHAR(100) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL,
    email VARCHAR(150) NOT NULL,
    otp_hash VARCHAR(255) NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    attempts INT DEFAULT 0 NOT NULL,
    verified_at TIMESTAMP NULL,
    used_at TIMESTAMP NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_loc_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- Safely create index idx_otp_challenge_id if it does not exist
SET @idx_otp_challenge_exists := (
    SELECT COUNT(*)
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'login_otp_challenges'
      AND INDEX_NAME = 'idx_otp_challenge_id'
);
SET @sql_idx_otp_challenge := IF(
    @idx_otp_challenge_exists = 0,
    'CREATE INDEX idx_otp_challenge_id ON login_otp_challenges(challenge_id)',
    'SELECT 1'
);
PREPARE stmt_idx_otp_challenge FROM @sql_idx_otp_challenge;
EXECUTE stmt_idx_otp_challenge;
DEALLOCATE PREPARE stmt_idx_otp_challenge;

-- Safely create index idx_otp_user_email if it does not exist
SET @idx_otp_email_exists := (
    SELECT COUNT(*)
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'login_otp_challenges'
      AND INDEX_NAME = 'idx_otp_user_email'
);
SET @sql_idx_otp_email := IF(
    @idx_otp_email_exists = 0,
    'CREATE INDEX idx_otp_user_email ON login_otp_challenges(email)',
    'SELECT 1'
);
PREPARE stmt_idx_otp_email FROM @sql_idx_otp_email;
EXECUTE stmt_idx_otp_email;
DEALLOCATE PREPARE stmt_idx_otp_email;

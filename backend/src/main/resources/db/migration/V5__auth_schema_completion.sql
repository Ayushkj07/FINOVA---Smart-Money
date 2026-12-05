-- =====================================================================
-- FINOVA Flyway Migration V5: Complete Multi-User Auth Schema
-- MySQL 8.x Compatible (uses information_schema + dynamic SQL)
-- =====================================================================

-- 1. Safely add profile_picture_url and email_verified columns to users table
SET @col_profile_pic_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users'
      AND COLUMN_NAME = 'profile_picture_url'
);
SET @sql_add_profile_pic := IF(
    @col_profile_pic_exists = 0,
    'ALTER TABLE users ADD COLUMN profile_picture_url VARCHAR(500) NULL',
    'SELECT 1'
);
PREPARE stmt_add_profile_pic FROM @sql_add_profile_pic;
EXECUTE stmt_add_profile_pic;
DEALLOCATE PREPARE stmt_add_profile_pic;

SET @col_email_verified_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users'
      AND COLUMN_NAME = 'email_verified'
);
SET @sql_add_email_verified := IF(
    @col_email_verified_exists = 0,
    'ALTER TABLE users ADD COLUMN email_verified BOOLEAN DEFAULT FALSE',
    'SELECT 1'
);
PREPARE stmt_add_email_verified FROM @sql_add_email_verified;
EXECUTE stmt_add_email_verified;
DEALLOCATE PREPARE stmt_add_email_verified;

-- 2. Ensure email_verification_otps table exists
CREATE TABLE IF NOT EXISTS email_verification_otps (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    email VARCHAR(150) NOT NULL,
    otp_hash VARCHAR(255) NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    attempts INT DEFAULT 0 NOT NULL,
    used_at TIMESTAMP NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_evo_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

SET @idx_evo_user_id_exists := (
    SELECT COUNT(*)
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'email_verification_otps'
      AND INDEX_NAME = 'idx_evo_user_id'
);
SET @sql_idx_evo_user_id := IF(
    @idx_evo_user_id_exists = 0,
    'CREATE INDEX idx_evo_user_id ON email_verification_otps(user_id)',
    'SELECT 1'
);
PREPARE stmt_idx_evo_user_id FROM @sql_idx_evo_user_id;
EXECUTE stmt_idx_evo_user_id;
DEALLOCATE PREPARE stmt_idx_evo_user_id;

SET @idx_evo_email_exists := (
    SELECT COUNT(*)
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'email_verification_otps'
      AND INDEX_NAME = 'idx_evo_email'
);
SET @sql_idx_evo_email := IF(
    @idx_evo_email_exists = 0,
    'CREATE INDEX idx_evo_email ON email_verification_otps(email)',
    'SELECT 1'
);
PREPARE stmt_idx_evo_email FROM @sql_idx_evo_email;
EXECUTE stmt_idx_evo_email;
DEALLOCATE PREPARE stmt_idx_evo_email;

-- 3. Ensure password_reset_tokens table exists
CREATE TABLE IF NOT EXISTS password_reset_tokens (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    token_hash VARCHAR(255) NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    used_at TIMESTAMP NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_prt_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

SET @idx_prt_token_exists := (
    SELECT COUNT(*)
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'password_reset_tokens'
      AND INDEX_NAME = 'idx_prt_token'
);
SET @sql_idx_prt_token := IF(
    @idx_prt_token_exists = 0,
    'CREATE INDEX idx_prt_token ON password_reset_tokens(token_hash)',
    'SELECT 1'
);
PREPARE stmt_idx_prt_token FROM @sql_idx_prt_token;
EXECUTE stmt_idx_prt_token;
DEALLOCATE PREPARE stmt_idx_prt_token;

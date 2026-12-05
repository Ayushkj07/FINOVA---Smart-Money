-- =====================================================================
-- FINOVA Flyway Migration V3: Multi-User Authentication & OAuth Accounts
-- MySQL 8.x Compatible (uses information_schema + dynamic SQL)
-- =====================================================================

-- 1. Safely add account_status column to users if it does not exist
SET @col_account_status_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users'
      AND COLUMN_NAME = 'account_status'
);
SET @sql_add_account_status := IF(
    @col_account_status_exists = 0,
    'ALTER TABLE users ADD COLUMN account_status VARCHAR(30) DEFAULT ''ACTIVE''',
    'SELECT 1'
);
PREPARE stmt_add_account_status FROM @sql_add_account_status;
EXECUTE stmt_add_account_status;
DEALLOCATE PREPARE stmt_add_account_status;

-- 2. Safely add last_login column to users if it does not exist
SET @col_last_login_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users'
      AND COLUMN_NAME = 'last_login'
);
SET @sql_add_last_login := IF(
    @col_last_login_exists = 0,
    'ALTER TABLE users ADD COLUMN last_login TIMESTAMP NULL',
    'SELECT 1'
);
PREPARE stmt_add_last_login FROM @sql_add_last_login;
EXECUTE stmt_add_last_login;
DEALLOCATE PREPARE stmt_add_last_login;

-- 3. OAuth Accounts table for multiple providers and multiple Google accounts
CREATE TABLE IF NOT EXISTS oauth_accounts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    provider VARCHAR(50) NOT NULL,
    provider_user_id VARCHAR(150) NOT NULL,
    provider_email VARCHAR(150),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_oa_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_oauth_provider_user UNIQUE (provider, provider_user_id)
);

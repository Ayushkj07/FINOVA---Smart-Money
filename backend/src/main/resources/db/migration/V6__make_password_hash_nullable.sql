-- =====================================================================
-- FINOVA Flyway Migration V6: Make password_hash nullable for OAuth users
-- MySQL 8.x Compatible (handles both password_hash and legacy password column)
-- =====================================================================

SET @col_password_hash_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users'
      AND COLUMN_NAME = 'password_hash'
);
SET @col_password_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users'
      AND COLUMN_NAME = 'password'
);

SET @sql_v6_main := IF(
    @col_password_hash_exists > 0,
    'ALTER TABLE users MODIFY COLUMN password_hash VARCHAR(255) NULL',
    IF(
        @col_password_exists > 0,
        'ALTER TABLE users CHANGE COLUMN password password_hash VARCHAR(255) NULL',
        'SELECT 1'
    )
);
PREPARE stmt_v6_main FROM @sql_v6_main;
EXECUTE stmt_v6_main;
DEALLOCATE PREPARE stmt_v6_main;

-- If both password_hash and legacy password column exist, ensure legacy password column is nullable
SET @col_legacy_password_still_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users'
      AND COLUMN_NAME = 'password'
);
SET @sql_v6_legacy := IF(
    @col_password_hash_exists > 0 AND @col_legacy_password_still_exists > 0,
    'ALTER TABLE users MODIFY COLUMN password VARCHAR(255) NULL',
    'SELECT 1'
);
PREPARE stmt_v6_legacy FROM @sql_v6_legacy;
EXECUTE stmt_v6_legacy;
DEALLOCATE PREPARE stmt_v6_legacy;

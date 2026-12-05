-- =====================================================================
-- FINOVA Flyway Migration V7: Align budgets and google_oauth_tokens columns
-- with JPA entities (budget_month, budget_year, expires_at) for MySQL 8.x
-- Preserves all existing records and unique/foreign-key constraints.
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. Ensure dedicated index on budgets(user_id) so fk_b_user never blocks
--    recreating uk_user_month_year on (user_id, budget_month, budget_year).
-- ---------------------------------------------------------------------
SET @idx_budgets_user_exists := (
    SELECT COUNT(*)
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'budgets'
      AND INDEX_NAME = 'idx_budgets_user_id'
);
SET @sql_idx_budgets_user := IF(
    @idx_budgets_user_exists = 0,
    'CREATE INDEX idx_budgets_user_id ON budgets(user_id)',
    'SELECT 1'
);
PREPARE stmt_idx_budgets_user FROM @sql_idx_budgets_user;
EXECUTE stmt_idx_budgets_user;
DEALLOCATE PREPARE stmt_idx_budgets_user;

-- ---------------------------------------------------------------------
-- 2. Drop legacy uk_user_month_year if it references old columns (month / year)
-- ---------------------------------------------------------------------
SET @uk_uses_legacy_cols := (
    SELECT COUNT(*)
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'budgets'
      AND INDEX_NAME = 'uk_user_month_year'
      AND COLUMN_NAME IN ('month', 'year')
);
SET @sql_drop_legacy_uk := IF(
    @uk_uses_legacy_cols > 0,
    'ALTER TABLE budgets DROP INDEX uk_user_month_year',
    'SELECT 1'
);
PREPARE stmt_drop_legacy_uk FROM @sql_drop_legacy_uk;
EXECUTE stmt_drop_legacy_uk;
DEALLOCATE PREPARE stmt_drop_legacy_uk;

-- ---------------------------------------------------------------------
-- 3. Reconcile budgets.month -> budgets.budget_month
-- ---------------------------------------------------------------------
SET @col_month_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'budgets'
      AND COLUMN_NAME = 'month'
);
SET @col_budget_month_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'budgets'
      AND COLUMN_NAME = 'budget_month'
);

-- If Hibernate ddl-auto already created budget_month alongside legacy month, backfill first
SET @sql_backfill_month := IF(
    @col_month_exists > 0 AND @col_budget_month_exists > 0,
    'UPDATE budgets SET budget_month = month WHERE (budget_month IS NULL OR budget_month = 0) AND month IS NOT NULL',
    'SELECT 1'
);
PREPARE stmt_backfill_month FROM @sql_backfill_month;
EXECUTE stmt_backfill_month;
DEALLOCATE PREPARE stmt_backfill_month;

-- Either drop redundant legacy month column or rename month -> budget_month
SET @sql_align_month := IF(
    @col_month_exists > 0 AND @col_budget_month_exists > 0,
    'ALTER TABLE budgets DROP COLUMN month',
    IF(
        @col_month_exists > 0 AND @col_budget_month_exists = 0,
        'ALTER TABLE budgets CHANGE COLUMN month budget_month INT NOT NULL',
        'SELECT 1'
    )
);
PREPARE stmt_align_month FROM @sql_align_month;
EXECUTE stmt_align_month;
DEALLOCATE PREPARE stmt_align_month;

-- ---------------------------------------------------------------------
-- 4. Reconcile budgets.year -> budgets.budget_year
-- ---------------------------------------------------------------------
SET @col_year_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'budgets'
      AND COLUMN_NAME = 'year'
);
SET @col_budget_year_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'budgets'
      AND COLUMN_NAME = 'budget_year'
);

-- If Hibernate ddl-auto already created budget_year alongside legacy year, backfill first
SET @sql_backfill_year := IF(
    @col_year_exists > 0 AND @col_budget_year_exists > 0,
    'UPDATE budgets SET budget_year = year WHERE (budget_year IS NULL OR budget_year = 0) AND year IS NOT NULL',
    'SELECT 1'
);
PREPARE stmt_backfill_year FROM @sql_backfill_year;
EXECUTE stmt_backfill_year;
DEALLOCATE PREPARE stmt_backfill_year;

-- Either drop redundant legacy year column or rename year -> budget_year
SET @sql_align_year := IF(
    @col_year_exists > 0 AND @col_budget_year_exists > 0,
    'ALTER TABLE budgets DROP COLUMN year',
    IF(
        @col_year_exists > 0 AND @col_budget_year_exists = 0,
        'ALTER TABLE budgets CHANGE COLUMN year budget_year INT NOT NULL',
        'SELECT 1'
    )
);
PREPARE stmt_align_year FROM @sql_align_year;
EXECUTE stmt_align_year;
DEALLOCATE PREPARE stmt_align_year;

-- Ensure NOT NULL constraint on budget_month and budget_year
ALTER TABLE budgets MODIFY COLUMN budget_month INT NOT NULL;
ALTER TABLE budgets MODIFY COLUMN budget_year INT NOT NULL;

-- ---------------------------------------------------------------------
-- 5. Ensure uk_user_month_year unique constraint exists on (user_id, budget_month, budget_year)
-- ---------------------------------------------------------------------
SET @uk_exists := (
    SELECT COUNT(*)
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'budgets'
      AND INDEX_NAME = 'uk_user_month_year'
);
SET @sql_add_uk := IF(
    @uk_exists = 0,
    'ALTER TABLE budgets ADD CONSTRAINT uk_user_month_year UNIQUE (user_id, budget_month, budget_year)',
    'SELECT 1'
);
PREPARE stmt_add_uk FROM @sql_add_uk;
EXECUTE stmt_add_uk;
DEALLOCATE PREPARE stmt_add_uk;

-- ---------------------------------------------------------------------
-- 6. Reconcile google_oauth_tokens.expiry_date -> google_oauth_tokens.expires_at
-- ---------------------------------------------------------------------
SET @col_expiry_date_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'google_oauth_tokens'
      AND COLUMN_NAME = 'expiry_date'
);
SET @col_expires_at_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'google_oauth_tokens'
      AND COLUMN_NAME = 'expires_at'
);

SET @sql_backfill_oauth := IF(
    @col_expiry_date_exists > 0 AND @col_expires_at_exists > 0,
    'UPDATE google_oauth_tokens SET expires_at = expiry_date WHERE expires_at IS NULL AND expiry_date IS NOT NULL',
    'SELECT 1'
);
PREPARE stmt_backfill_oauth FROM @sql_backfill_oauth;
EXECUTE stmt_backfill_oauth;
DEALLOCATE PREPARE stmt_backfill_oauth;

SET @sql_align_oauth := IF(
    @col_expiry_date_exists > 0 AND @col_expires_at_exists > 0,
    'ALTER TABLE google_oauth_tokens DROP COLUMN expiry_date',
    IF(
        @col_expiry_date_exists > 0 AND @col_expires_at_exists = 0,
        'ALTER TABLE google_oauth_tokens CHANGE COLUMN expiry_date expires_at TIMESTAMP NULL',
        'SELECT 1'
    )
);
PREPARE stmt_align_oauth FROM @sql_align_oauth;
EXECUTE stmt_align_oauth;
DEALLOCATE PREPARE stmt_align_oauth;

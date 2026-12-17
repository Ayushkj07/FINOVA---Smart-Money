-- =====================================================================
-- FINOVA Flyway Migration V9: Non-destructive module enhancements
-- Compatible with MySQL 8.x; adds nullable/defaulted columns safely.
-- =====================================================================

-- 1. budgets.period_type (supports MONTHLY and WEEKLY budgets without breaking existing rows)
SET @col_b_period := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'budgets'
      AND COLUMN_NAME = 'period_type'
);
SET @sql_b_period := IF(
    @col_b_period = 0,
    'ALTER TABLE budgets ADD COLUMN period_type VARCHAR(20) NULL DEFAULT ''MONTHLY''',
    'SELECT 1'
);
PREPARE stmt_b_period FROM @sql_b_period;
EXECUTE stmt_b_period;
DEALLOCATE PREPARE stmt_b_period;

-- 2. debts.emi_amount (optional monthly installment amount)
SET @col_d_emi := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'debts'
      AND COLUMN_NAME = 'emi_amount'
);
SET @sql_d_emi := IF(
    @col_d_emi = 0,
    'ALTER TABLE debts ADD COLUMN emi_amount DECIMAL(12, 2) NULL',
    'SELECT 1'
);
PREPARE stmt_d_emi FROM @sql_d_emi;
EXECUTE stmt_d_emi;
DEALLOCATE PREPARE stmt_d_emi;

-- 3. subscriptions.start_date (optional start date tracking)
SET @col_s_start := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'subscriptions'
      AND COLUMN_NAME = 'start_date'
);
SET @sql_s_start := IF(
    @col_s_start = 0,
    'ALTER TABLE subscriptions ADD COLUMN start_date DATE NULL',
    'SELECT 1'
);
PREPARE stmt_s_start FROM @sql_s_start;
EXECUTE stmt_s_start;
DEALLOCATE PREPARE stmt_s_start;

-- 4. financial_journal.updated_at (supports persistent editing timestamps)
SET @col_fj_updated := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'financial_journal'
      AND COLUMN_NAME = 'updated_at'
);
SET @sql_fj_updated := IF(
    @col_fj_updated = 0,
    'ALTER TABLE financial_journal ADD COLUMN updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP',
    'SELECT 1'
);
PREPARE stmt_fj_updated FROM @sql_fj_updated;
EXECUTE stmt_fj_updated;
DEALLOCATE PREPARE stmt_fj_updated;

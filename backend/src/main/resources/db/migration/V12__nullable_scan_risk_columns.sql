-- =====================================================================
-- FINOVA Flyway Migration V12: Add nullable risk_score, risk_category,
-- and final_security_result columns to file_security_scans (MySQL 8.x)
-- Preserves all existing scan history rows without deleting data.
-- =====================================================================

SET @col_risk_score_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'file_security_scans'
      AND COLUMN_NAME = 'risk_score'
);
SET @sql_add_risk_score := IF(
    @col_risk_score_exists = 0,
    'ALTER TABLE file_security_scans ADD COLUMN risk_score INT NULL AFTER scam_analysis_id',
    'SELECT 1'
);
PREPARE stmt_add_risk_score FROM @sql_add_risk_score;
EXECUTE stmt_add_risk_score;
DEALLOCATE PREPARE stmt_add_risk_score;

SET @col_risk_cat_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'file_security_scans'
      AND COLUMN_NAME = 'risk_category'
);
SET @sql_add_risk_cat := IF(
    @col_risk_cat_exists = 0,
    'ALTER TABLE file_security_scans ADD COLUMN risk_category VARCHAR(40) NULL AFTER risk_score',
    'SELECT 1'
);
PREPARE stmt_add_risk_cat FROM @sql_add_risk_cat;
EXECUTE stmt_add_risk_cat;
DEALLOCATE PREPARE stmt_add_risk_cat;

SET @col_final_res_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'file_security_scans'
      AND COLUMN_NAME = 'final_security_result'
);
SET @sql_add_final_res := IF(
    @col_final_res_exists = 0,
    'ALTER TABLE file_security_scans ADD COLUMN final_security_result VARCHAR(50) NULL AFTER risk_category',
    'SELECT 1'
);
PREPARE stmt_add_final_res FROM @sql_add_final_res;
EXECUTE stmt_add_final_res;
DEALLOCATE PREPARE stmt_add_final_res;

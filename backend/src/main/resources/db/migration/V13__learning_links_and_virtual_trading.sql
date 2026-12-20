-- =====================================================================
-- FINOVA Flyway Migration V13:
-- 1. Learning Hub resources + link verification health history
-- 2. Non-destructive repair of broken/non-video seeded module URLs
-- 3. Virtual Trading limit/market orders, exchange & quote timestamps
-- Compatible with MySQL 8.x; preserves all existing user records.
-- =====================================================================

-- 1. Dedicated Learning Resources catalog with link health metadata
CREATE TABLE IF NOT EXISTS learning_resources (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    module_id BIGINT NULL,
    category VARCHAR(60) NOT NULL,
    learning_path VARCHAR(20) NOT NULL DEFAULT 'BEGINNER',
    resource_type VARCHAR(30) NOT NULL DEFAULT 'WEBSITE',
    title VARCHAR(255) NOT NULL,
    description TEXT NULL,
    provider_name VARCHAR(120) NOT NULL,
    url VARCHAR(700) NOT NULL,
    resolved_url VARCHAR(700) NULL,
    verification_status VARCHAR(30) NOT NULL DEFAULT 'UNVERIFIED',
    http_status_code INT NULL,
    status_note VARCHAR(500) NULL,
    is_youtube TINYINT(1) NOT NULL DEFAULT 0,
    youtube_title VARCHAR(255) NULL,
    last_checked_at TIMESTAMP NULL,
    display_order INT NOT NULL DEFAULT 1,
    is_active TINYINT(1) NOT NULL DEFAULT 1,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_lr_module FOREIGN KEY (module_id) REFERENCES learning_modules(id) ON DELETE SET NULL,
    INDEX idx_lr_cat_path (category, learning_path, display_order),
    INDEX idx_lr_status (verification_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. Verification audit history for Link Health Monitor
CREATE TABLE IF NOT EXISTS link_verification_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    resource_id BIGINT NOT NULL,
    checked_url VARCHAR(700) NOT NULL,
    resolved_url VARCHAR(700) NULL,
    verification_status VARCHAR(30) NOT NULL,
    http_status_code INT NULL,
    title_detected VARCHAR(255) NULL,
    message VARCHAR(500) NULL,
    checked_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_lvh_resource FOREIGN KEY (resource_id) REFERENCES learning_resources(id) ON DELETE CASCADE,
    INDEX idx_lvh_res_checked (resource_id, checked_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. Add learning_path column to learning_modules safely if absent
SET @col_lm_path := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'learning_modules' AND COLUMN_NAME = 'learning_path'
);
SET @sql_lm_path := IF(
    @col_lm_path = 0,
    'ALTER TABLE learning_modules ADD COLUMN learning_path VARCHAR(20) NULL DEFAULT ''BEGINNER'' AFTER difficulty',
    'SELECT 1'
);
PREPARE stmt_lm_path FROM @sql_lm_path;
EXECUTE stmt_lm_path;
DEALLOCATE PREPARE stmt_lm_path;

-- 4. Repair broken 404 AMFI URL and non-video placeholder video_urls in existing learning_modules
UPDATE learning_modules
SET reading_source_name = 'AMFI Mutual Funds Sahi Hai — Official Investor Guide',
    reading_source_url = 'https://www.mutualfundssahihai.com/en/what-is-a-mutual-fund',
    video_url = 'https://www.youtube.com/playlist?list=PLX2SHiKfualGsjgd7fKFC-JXRF6vO73hk'
WHERE slug = 'mutual-funds-sips-etfs'
  AND (reading_source_url = 'https://www.amfiindia.com/investor-corner' OR video_url = 'https://www.amfiindia.com/investor-corner');

UPDATE learning_modules
SET video_url = 'https://www.youtube.com/playlist?list=PLX2SHiKfualFOP8IhtCitEBNbLXZjm6oh'
WHERE slug = 'stock-market-fundamentals' AND video_url = 'https://investor.sebi.gov.in';

UPDATE learning_modules
SET video_url = 'https://www.youtube.com/playlist?list=PLX2SHiKfualHj_3Ms2t8cCd9tUpQHA9MW'
WHERE slug = 'personal-finance-emergency-budget' AND video_url = 'https://rbikehtahai.rbi.org.in';

UPDATE learning_modules
SET video_url = 'https://www.youtube.com/watch?v=2zjF09WJ2BI',
    learning_path = 'INTERMEDIATE'
WHERE slug = 'risk-diversification-drawdowns' AND video_url = 'https://www.nism.ac.in';

UPDATE learning_modules
SET video_url = 'https://www.youtube.com/watch?v=cTloM6t8u2w'
WHERE slug = 'fraud-prevention-scam-tactics' AND video_url = 'https://rbikehtahai.rbi.org.in';

UPDATE learning_modules
SET learning_path = 'INTERMEDIATE'
WHERE slug = 'sebi-investor-rights-scores' AND (learning_path IS NULL OR learning_path = 'BEGINNER');

-- 5. Virtual Orders table for MARKET / LIMIT / STOP_LOSS simulated order execution
CREATE TABLE IF NOT EXISTS virtual_orders (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    portfolio_id BIGINT NOT NULL,
    symbol VARCHAR(40) NOT NULL,
    exchange VARCHAR(30) NOT NULL DEFAULT 'NSE',
    asset_name VARCHAR(150) NOT NULL,
    side VARCHAR(10) NOT NULL,
    order_kind VARCHAR(20) NOT NULL DEFAULT 'MARKET',
    quantity INT NOT NULL,
    limit_price DECIMAL(12, 2) NULL,
    stop_loss_price DECIMAL(12, 2) NULL,
    target_price DECIMAL(12, 2) NULL,
    executed_price DECIMAL(12, 2) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    execution_note VARCHAR(500) NULL,
    quote_source VARCHAR(120) NULL,
    quote_timestamp TIMESTAMP NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_vo_portfolio FOREIGN KEY (portfolio_id) REFERENCES virtual_portfolios(id) ON DELETE CASCADE,
    INDEX idx_vo_port_status (portfolio_id, status, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 6. Extend virtual_transactions & watchlists safely
SET @col_vt_kind := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'virtual_transactions' AND COLUMN_NAME = 'order_kind'
);
SET @sql_vt_kind := IF(
    @col_vt_kind = 0,
    'ALTER TABLE virtual_transactions ADD COLUMN order_kind VARCHAR(20) NULL DEFAULT ''MARKET'' AFTER order_type',
    'SELECT 1'
);
PREPARE stmt_vt_kind FROM @sql_vt_kind;
EXECUTE stmt_vt_kind;
DEALLOCATE PREPARE stmt_vt_kind;

SET @col_vt_qts := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'virtual_transactions' AND COLUMN_NAME = 'quote_timestamp'
);
SET @sql_vt_qts := IF(
    @col_vt_qts = 0,
    'ALTER TABLE virtual_transactions ADD COLUMN quote_timestamp TIMESTAMP NULL AFTER data_source',
    'SELECT 1'
);
PREPARE stmt_vt_qts FROM @sql_vt_qts;
EXECUTE stmt_vt_qts;
DEALLOCATE PREPARE stmt_vt_qts;

SET @col_wl_exch := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'watchlists' AND COLUMN_NAME = 'exchange'
);
SET @sql_wl_exch := IF(
    @col_wl_exch = 0,
    'ALTER TABLE watchlists ADD COLUMN exchange VARCHAR(30) NULL DEFAULT ''NSE'' AFTER asset_type',
    'SELECT 1'
);
PREPARE stmt_wl_exch FROM @sql_wl_exch;
EXECUTE stmt_wl_exch;
DEALLOCATE PREPARE stmt_wl_exch;

SET @col_wl_tv := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'watchlists' AND COLUMN_NAME = 'tradingview_symbol'
);
SET @sql_wl_tv := IF(
    @col_wl_tv = 0,
    'ALTER TABLE watchlists ADD COLUMN tradingview_symbol VARCHAR(60) NULL AFTER exchange',
    'SELECT 1'
);
PREPARE stmt_wl_tv FROM @sql_wl_tv;
EXECUTE stmt_wl_tv;
DEALLOCATE PREPARE stmt_wl_tv;

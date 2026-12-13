-- =====================================================================
-- FINOVA Flyway Migration V8: FINOVA 2.0 Investor Protection, Education,
-- Virtual Trading, Financial Intelligence & Platform Tables (MySQL 8.x)
-- Preserves all existing V1-V7 tables and user records intact.
-- =====================================================================

-- 1. User Preferences (Multilingual EN/HI/MR, Learning Level, Alert Settings)
CREATE TABLE IF NOT EXISTS user_preferences (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    language VARCHAR(10) NOT NULL DEFAULT 'en',
    ai_learning_level VARCHAR(20) NOT NULL DEFAULT 'BEGINNER',
    in_app_alerts BOOLEAN NOT NULL DEFAULT TRUE,
    email_alerts BOOLEAN NOT NULL DEFAULT TRUE,
    fraud_alerts BOOLEAN NOT NULL DEFAULT TRUE,
    goal_reminders BOOLEAN NOT NULL DEFAULT TRUE,
    learning_reminders BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_upref_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- 2. Uploaded Documents (Secure Private Storage + OCR)
CREATE TABLE IF NOT EXISTS uploaded_documents (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    stored_filename VARCHAR(255) NOT NULL,
    content_type VARCHAR(100) NOT NULL,
    file_size BIGINT NOT NULL,
    sha256_hash VARCHAR(64) NOT NULL,
    extracted_text TEXT,
    ocr_method VARCHAR(50) NOT NULL DEFAULT 'NONE',
    scan_status VARCHAR(30) NOT NULL DEFAULT 'CLEAN',
    storage_path VARCHAR(500) NOT NULL,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_ud_user_created (user_id, created_at),
    CONSTRAINT fk_ud_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- 3. Scam Analyses (Feature 1 & 18)
CREATE TABLE IF NOT EXISTS scam_analyses (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    document_id BIGINT NULL,
    input_type VARCHAR(20) NOT NULL DEFAULT 'TEXT',
    submitted_text TEXT,
    extracted_text TEXT,
    risk_score INT NOT NULL,
    risk_category VARCHAR(20) NOT NULL,
    confidence_score INT NOT NULL,
    insufficient_information BOOLEAN NOT NULL DEFAULT FALSE,
    summary TEXT NOT NULL,
    recommended_actions_json TEXT,
    analysis_mode VARCHAR(30) NOT NULL DEFAULT 'HYBRID_RULES',
    disclaimer VARCHAR(500) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_sa_user_created (user_id, created_at),
    CONSTRAINT fk_sa_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_sa_doc FOREIGN KEY (document_id) REFERENCES uploaded_documents(id) ON DELETE SET NULL
);

-- 4. Scam Evidence Items (Feature 1 & 18)
CREATE TABLE IF NOT EXISTS scam_evidence (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    scam_analysis_id BIGINT NOT NULL,
    indicator_type VARCHAR(50) NOT NULL,
    severity VARCHAR(20) NOT NULL,
    matched_excerpt TEXT,
    explanation TEXT NOT NULL,
    is_verified_fact BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_se_analysis (scam_analysis_id),
    CONSTRAINT fk_se_analysis FOREIGN KEY (scam_analysis_id) REFERENCES scam_analyses(id) ON DELETE CASCADE
);

-- 5. Financial Misinformation Checks (Feature 2 & 18)
CREATE TABLE IF NOT EXISTS misinformation_checks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    input_text TEXT NOT NULL,
    extracted_claims_json TEXT,
    verdict VARCHAR(30) NOT NULL,
    confidence_score INT NOT NULL,
    explanation TEXT NOT NULL,
    source_citations_json TEXT,
    insufficient_information BOOLEAN NOT NULL DEFAULT FALSE,
    analysis_mode VARCHAR(30) NOT NULL DEFAULT 'HYBRID_RULES',
    user_flagged_incorrect BOOLEAN NOT NULL DEFAULT FALSE,
    user_feedback_note TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_mc_user_created (user_id, created_at),
    CONSTRAINT fk_mc_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- 6. Finfluencer Credibility Analyses (Feature 3 & 18)
CREATE TABLE IF NOT EXISTS influencer_analyses (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    source_url VARCHAR(500),
    influencer_handle VARCHAR(150),
    copied_content TEXT NOT NULL,
    credibility_rating VARCHAR(30) NOT NULL,
    risk_score INT NOT NULL,
    confidence_score INT NOT NULL,
    findings_json TEXT,
    promotional_indicators_json TEXT,
    unrealistic_claims_json TEXT,
    registration_note VARCHAR(500) NOT NULL,
    explanation TEXT NOT NULL,
    analysis_mode VARCHAR(30) NOT NULL DEFAULT 'HYBRID_RULES',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_ia_user_created (user_id, created_at),
    CONSTRAINT fk_ia_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- 7. Explainable Investment Risk Reports (Feature 4 & 18)
CREATE TABLE IF NOT EXISTS investment_risk_reports (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    symbol VARCHAR(40) NOT NULL,
    asset_name VARCHAR(200) NOT NULL,
    asset_type VARCHAR(30) NOT NULL,
    risk_score INT NOT NULL,
    risk_category VARCHAR(30) NOT NULL,
    confidence_score INT NOT NULL,
    volatility_pct DECIMAL(8, 2) NOT NULL DEFAULT 0.00,
    max_drawdown_pct DECIMAL(8, 2) NOT NULL DEFAULT 0.00,
    concentration_note VARCHAR(500),
    data_source VARCHAR(100) NOT NULL,
    is_sample_data BOOLEAN NOT NULL DEFAULT TRUE,
    methodology TEXT NOT NULL,
    explanation TEXT NOT NULL,
    historical_series_json TEXT,
    risk_factors_json TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_irr_user_created (user_id, created_at),
    CONSTRAINT fk_irr_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- 8. Interactive Learning Hub Modules (Feature 6)
CREATE TABLE IF NOT EXISTS learning_modules (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    slug VARCHAR(100) NOT NULL UNIQUE,
    category VARCHAR(50) NOT NULL,
    difficulty VARCHAR(20) NOT NULL DEFAULT 'BEGINNER',
    title VARCHAR(200) NOT NULL,
    title_hi VARCHAR(200),
    title_mr VARCHAR(200),
    summary TEXT NOT NULL,
    content_en TEXT NOT NULL,
    content_hi TEXT,
    content_mr TEXT,
    video_url VARCHAR(500),
    reading_source_name VARCHAR(200),
    reading_source_url VARCHAR(500),
    duration_minutes INT NOT NULL DEFAULT 10,
    display_order INT NOT NULL DEFAULT 1,
    is_published BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_lm_category (category, display_order)
);

-- 9. Learning Progress & Completion Certificates (Feature 6)
CREATE TABLE IF NOT EXISTS learning_progress (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    module_id BIGINT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'NOT_STARTED',
    progress_pct INT NOT NULL DEFAULT 0,
    quiz_passed BOOLEAN NOT NULL DEFAULT FALSE,
    certificate_code VARCHAR(80),
    completed_at TIMESTAMP NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_lp_user_module UNIQUE (user_id, module_id),
    CONSTRAINT fk_lp_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_lp_module FOREIGN KEY (module_id) REFERENCES learning_modules(id) ON DELETE CASCADE
);

-- 10. Quizzes & Investment Knowledge Assessments (Features 6 & 11)
CREATE TABLE IF NOT EXISTS quizzes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    module_id BIGINT NULL,
    title VARCHAR(200) NOT NULL,
    topic VARCHAR(80) NOT NULL,
    difficulty VARCHAR(20) NOT NULL DEFAULT 'BEGINNER',
    is_assessment BOOLEAN NOT NULL DEFAULT FALSE,
    time_limit_seconds INT NOT NULL DEFAULT 600,
    questions_json TEXT NOT NULL,
    is_published BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_q_topic (topic, difficulty),
    CONSTRAINT fk_q_module FOREIGN KEY (module_id) REFERENCES learning_modules(id) ON DELETE SET NULL
);

-- 11. Quiz & Assessment Attempts (Features 6 & 11)
CREATE TABLE IF NOT EXISTS quiz_attempts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    quiz_id BIGINT NOT NULL,
    score_pct INT NOT NULL,
    correct_count INT NOT NULL,
    total_questions INT NOT NULL,
    timed_mode BOOLEAN NOT NULL DEFAULT FALSE,
    duration_seconds INT NOT NULL DEFAULT 0,
    weak_topics_json TEXT,
    answers_json TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_qa_user_created (user_id, created_at),
    CONSTRAINT fk_qa_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_qa_quiz FOREIGN KEY (quiz_id) REFERENCES quizzes(id) ON DELETE CASCADE
);

-- 12. AI Financial & Learning Assistant Chat History (Feature 5)
CREATE TABLE IF NOT EXISTS ai_chat_messages (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    session_type VARCHAR(30) NOT NULL DEFAULT 'LEARNING',
    difficulty_level VARCHAR(20) NOT NULL DEFAULT 'BEGINNER',
    language VARCHAR(10) NOT NULL DEFAULT 'en',
    role VARCHAR(20) NOT NULL,
    content TEXT NOT NULL,
    follow_up_json TEXT,
    model_used VARCHAR(100),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_acm_user_session (user_id, session_type, created_at),
    CONSTRAINT fk_acm_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- 13. Virtual Trading Portfolios (Feature 7)
CREATE TABLE IF NOT EXISTS virtual_portfolios (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    cash_balance DECIMAL(14, 2) NOT NULL DEFAULT 100000.00,
    initial_capital DECIMAL(14, 2) NOT NULL DEFAULT 100000.00,
    total_invested DECIMAL(14, 2) NOT NULL DEFAULT 0.00,
    realized_pnl DECIMAL(14, 2) NOT NULL DEFAULT 0.00,
    reset_count INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_vp_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- 14. Virtual Holdings (Feature 7)
CREATE TABLE IF NOT EXISTS virtual_holdings (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    portfolio_id BIGINT NOT NULL,
    symbol VARCHAR(30) NOT NULL,
    asset_name VARCHAR(150) NOT NULL,
    quantity INT NOT NULL,
    average_buy_price DECIMAL(12, 2) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_vh_portfolio_symbol UNIQUE (portfolio_id, symbol),
    CONSTRAINT fk_vh_portfolio FOREIGN KEY (portfolio_id) REFERENCES virtual_portfolios(id) ON DELETE CASCADE
);

-- 15. Virtual Transactions (Feature 7)
CREATE TABLE IF NOT EXISTS virtual_transactions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    portfolio_id BIGINT NOT NULL,
    symbol VARCHAR(30) NOT NULL,
    asset_name VARCHAR(150) NOT NULL,
    order_type VARCHAR(10) NOT NULL,
    quantity INT NOT NULL,
    price DECIMAL(12, 2) NOT NULL,
    total_value DECIMAL(14, 2) NOT NULL,
    realized_pnl DECIMAL(12, 2) DEFAULT 0.00,
    data_source VARCHAR(80) NOT NULL DEFAULT 'SAMPLE_MARKET_DATASET',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_vt_portfolio_created (portfolio_id, created_at),
    CONSTRAINT fk_vt_portfolio FOREIGN KEY (portfolio_id) REFERENCES virtual_portfolios(id) ON DELETE CASCADE
);

-- 16. Watchlists (Feature 7)
CREATE TABLE IF NOT EXISTS watchlists (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    symbol VARCHAR(30) NOT NULL,
    asset_name VARCHAR(150) NOT NULL,
    asset_type VARCHAR(30) NOT NULL DEFAULT 'STOCK',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_wl_user_symbol UNIQUE (user_id, symbol),
    CONSTRAINT fk_wl_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- 17. Persisted Financial Health Score Snapshots (Feature 9)
CREATE TABLE IF NOT EXISTS financial_health_scores (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    overall_score INT NOT NULL,
    grade VARCHAR(40) NOT NULL,
    savings_score INT NOT NULL,
    expense_score INT NOT NULL,
    budget_score INT NOT NULL,
    goals_score INT NOT NULL,
    emergency_score INT NOT NULL,
    methodology TEXT NOT NULL,
    recommendations_json TEXT,
    calculated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_fhs_user_calc (user_id, calculated_at),
    CONSTRAINT fk_fhs_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- 18. User Scam Reports & AI Feedback (Feature 17)
CREATE TABLE IF NOT EXISTS user_reports (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    report_category VARCHAR(40) NOT NULL,
    reference_type VARCHAR(60),
    reference_id BIGINT NULL,
    document_id BIGINT NULL,
    title VARCHAR(200) NOT NULL,
    description TEXT NOT NULL,
    suspected_entity VARCHAR(200),
    suspected_contact_or_url VARCHAR(300),
    status VARCHAR(30) NOT NULL DEFAULT 'SUBMITTED',
    admin_notes TEXT,
    reviewed_by BIGINT NULL,
    reviewed_at TIMESTAMP NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_ur_user_status (user_id, status),
    INDEX idx_ur_status_created (status, created_at),
    CONSTRAINT fk_urep_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_urep_doc FOREIGN KEY (document_id) REFERENCES uploaded_documents(id) ON DELETE SET NULL
);

-- 19. SEBI & RBI Regulatory Awareness Resources (Features 8 & 15)
CREATE TABLE IF NOT EXISTS regulatory_resources (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    category VARCHAR(50) NOT NULL,
    title VARCHAR(200) NOT NULL,
    summary TEXT NOT NULL,
    official_source VARCHAR(150) NOT NULL,
    official_url VARCHAR(500) NOT NULL,
    language VARCHAR(10) NOT NULL DEFAULT 'en',
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    display_order INT NOT NULL DEFAULT 1,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_rr_cat_lang (category, language, display_order)
);

-- 20. Shared AI Assessment Audit Trail (Feature 18)
CREATE TABLE IF NOT EXISTS ai_assessment_audits (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    module_name VARCHAR(60) NOT NULL,
    engine_mode VARCHAR(30) NOT NULL,
    estimated_tokens INT NOT NULL DEFAULT 0,
    confidence_score INT NOT NULL DEFAULT 0,
    insufficient_information BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(30) NOT NULL DEFAULT 'SUCCESS',
    summary VARCHAR(500),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_aaa_user_created (user_id, created_at),
    CONSTRAINT fk_aaa_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

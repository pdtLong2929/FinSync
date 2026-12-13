CREATE TABLE financial_analyses (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    planned_month DATE NOT NULL,
    currency_code VARCHAR(3) NOT NULL,
    source VARCHAR(16) NOT NULL,
    limited_history BOOLEAN NOT NULL,
    generation_number INTEGER NOT NULL,
    input_snapshot JSONB NOT NULL,
    result_json JSONB NOT NULL,
    data_version VARCHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_financial_analysis_month CHECK (EXTRACT(DAY FROM planned_month) = 1),
    CONSTRAINT chk_financial_analysis_currency CHECK (currency_code IN ('VND', 'USD')),
    CONSTRAINT chk_financial_analysis_source CHECK (source IN ('AI', 'BASIC')),
    CONSTRAINT chk_financial_analysis_generation CHECK (generation_number > 0),
    CONSTRAINT uq_financial_analysis_month_currency UNIQUE (user_id, planned_month, currency_code)
);

CREATE INDEX idx_financial_analyses_user_month
    ON financial_analyses (user_id, planned_month DESC, id DESC);

CREATE TABLE financial_analysis_daily_requests (
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    local_date DATE NOT NULL,
    request_count INTEGER NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (user_id, local_date),
    CONSTRAINT chk_financial_analysis_daily_request_count CHECK (request_count BETWEEN 1 AND 5)
);

CREATE TABLE financial_analysis_applications (
    id BIGSERIAL PRIMARY KEY,
    analysis_id BIGINT NOT NULL REFERENCES financial_analyses(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    generation_number INTEGER NOT NULL,
    request_id VARCHAR(128) NOT NULL UNIQUE,
    selected_suggestions JSONB NOT NULL,
    confirmed_over_income BOOLEAN NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_analysis_application_generation CHECK (generation_number > 0)
);

CREATE INDEX idx_financial_analysis_applications_analysis
    ON financial_analysis_applications (analysis_id, created_at DESC, id DESC);

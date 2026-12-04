-- Milestone M7: AI Financial Advisor (22 / 22 tables)
-- Aligned with database_design.md (Final v1.0) §3.21 and §5.1.

CREATE TABLE ai_analyses (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    user_id UUID NOT NULL,
    analysis_month DATE NOT NULL,
    currency_code VARCHAR(3) NOT NULL,
    source VARCHAR(16) NOT NULL,
    generation_number INTEGER NOT NULL DEFAULT 1,
    schema_version INTEGER NOT NULL DEFAULT 1,
    limited_history BOOLEAN NOT NULL DEFAULT FALSE,
    baseline_month_count SMALLINT NOT NULL,
    generated_at TIMESTAMPTZ NOT NULL,
    input_snapshot JSONB NOT NULL,
    result JSONB NOT NULL,
    application_history JSONB NOT NULL DEFAULT '[]'::jsonb,
    CONSTRAINT fk_ai_analyses_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT uk_ai_analyses_user_month UNIQUE (user_id, analysis_month),
    CONSTRAINT ck_ai_analyses_month_first_day CHECK (EXTRACT(DAY FROM analysis_month) = 1),
    CONSTRAINT ck_ai_analyses_currency CHECK (currency_code IN ('VND', 'USD')),
    CONSTRAINT ck_ai_analyses_source CHECK (source IN ('AI', 'BASIC')),
    CONSTRAINT ck_ai_analyses_generation CHECK (generation_number > 0),
    CONSTRAINT ck_ai_analyses_schema_version CHECK (schema_version >= 1),
    CONSTRAINT ck_ai_analyses_baseline_count CHECK (baseline_month_count BETWEEN 0 AND 3),
    CONSTRAINT ck_ai_analyses_limited_history CHECK (limited_history = (baseline_month_count < 3)),
    CONSTRAINT ck_ai_analyses_input_json CHECK (jsonb_typeof(input_snapshot) = 'object'),
    CONSTRAINT ck_ai_analyses_result_json CHECK (jsonb_typeof(result) = 'object'),
    CONSTRAINT ck_ai_analyses_history_json CHECK (jsonb_typeof(application_history) = 'array')
);

CREATE INDEX idx_ai_analyses_user_month_desc ON ai_analyses (user_id, analysis_month DESC);

ALTER TABLE notifications
    ADD CONSTRAINT fk_notifications_ai_analysis
    FOREIGN KEY (ai_analysis_id) REFERENCES ai_analyses (id)
    ON DELETE RESTRICT ON UPDATE RESTRICT;

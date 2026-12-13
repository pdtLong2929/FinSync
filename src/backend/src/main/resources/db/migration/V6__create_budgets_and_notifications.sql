CREATE TABLE budgets (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    category_id BIGINT NOT NULL REFERENCES categories(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    title VARCHAR(150) NOT NULL DEFAULT 'Budget',
    currency_code VARCHAR(3) NOT NULL,
    period_type VARCHAR(16) NOT NULL,
    period_start DATE NOT NULL,
    period_end DATE NOT NULL,
    limit_amount NUMERIC(19,2) NOT NULL,
    archived_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_budgets_currency CHECK (currency_code IN ('VND', 'USD')),
    CONSTRAINT chk_budgets_period_type CHECK (period_type IN ('WEEKLY', 'MONTHLY')),
    CONSTRAINT chk_budgets_period_bounds CHECK (period_end >= period_start),
    CONSTRAINT chk_budgets_positive_limit CHECK (limit_amount > 0)
);

CREATE UNIQUE INDEX uq_budgets_active_scope
    ON budgets (user_id, category_id, currency_code, period_type, period_start)
    WHERE archived_at IS NULL;

CREATE INDEX idx_budgets_user_period
    ON budgets (user_id, period_start, period_end)
    WHERE archived_at IS NULL;

CREATE INDEX idx_budgets_category
    ON budgets (category_id);

CREATE TABLE notifications (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    type VARCHAR(24) NOT NULL,
    title VARCHAR(200) NOT NULL,
    body VARCHAR(2000) NOT NULL,
    budget_id BIGINT REFERENCES budgets(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    dedup_key VARCHAR(200) NOT NULL,
    read_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_notifications_type CHECK (
        type IN ('BUDGET_80', 'BUDGET_100', 'DEBT_REMINDER', 'SETTLEMENT_RECORDED', 'AI_READY', 'SYSTEM')
    ),
    CONSTRAINT uq_notifications_user_dedup UNIQUE (user_id, dedup_key)
);

CREATE INDEX idx_notifications_user_created
    ON notifications (user_id, created_at DESC);

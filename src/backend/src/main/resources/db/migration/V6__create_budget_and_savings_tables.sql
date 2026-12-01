-- Milestone M3: Budgets & Savings Goals (Groups 7 & 9)
-- Aligned with database_design.md (Final v1.0) §3.17 - §3.19.

CREATE TABLE budgets (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    user_id UUID NOT NULL,
    category_id UUID NOT NULL,
    title VARCHAR(150) NOT NULL,
    currency_code VARCHAR(3) NOT NULL,
    period_type VARCHAR(16) NOT NULL,
    period_start DATE NOT NULL,
    period_end DATE NOT NULL,
    limit_amount NUMERIC(19, 2) NOT NULL,
    archived_at TIMESTAMPTZ,
    CONSTRAINT fk_budgets_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_budgets_category FOREIGN KEY (category_id) REFERENCES categories (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT uk_budgets_user_cat_cur_period UNIQUE (user_id, category_id, currency_code, period_type, period_start),
    CONSTRAINT ck_budgets_title CHECK (btrim(title) <> ''),
    CONSTRAINT ck_budgets_currency CHECK (currency_code IN ('VND', 'USD')),
    CONSTRAINT ck_budgets_period_type CHECK (period_type IN ('WEEKLY', 'MONTHLY')),
    CONSTRAINT ck_budgets_period_range CHECK (period_end >= period_start),
    CONSTRAINT ck_budgets_limit_amount CHECK (limit_amount > 0)
);

CREATE INDEX idx_budgets_user_period ON budgets (user_id, period_start, period_end);
CREATE INDEX idx_budgets_category ON budgets (category_id);

CREATE TABLE savings_goals (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    user_id UUID NOT NULL,
    name VARCHAR(150) NOT NULL,
    currency_code VARCHAR(3) NOT NULL,
    target_amount NUMERIC(19, 2) NOT NULL,
    start_date DATE NOT NULL,
    target_date DATE,
    note VARCHAR(2000),
    archived_at TIMESTAMPTZ,
    CONSTRAINT fk_savings_goals_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_savings_goals_name CHECK (btrim(name) <> ''),
    CONSTRAINT ck_savings_goals_currency CHECK (currency_code IN ('VND', 'USD')),
    CONSTRAINT ck_savings_goals_target_amount CHECK (target_amount > 0),
    CONSTRAINT ck_savings_goals_dates CHECK (target_date IS NULL OR target_date >= start_date)
);

CREATE INDEX idx_savings_goals_user_archived ON savings_goals (user_id, archived_at);

CREATE TABLE savings_contributions (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    goal_id UUID NOT NULL,
    wallet_id UUID NOT NULL,
    type VARCHAR(16) NOT NULL,
    amount NUMERIC(19, 2) NOT NULL,
    entry_date DATE NOT NULL,
    note VARCHAR(2000),
    request_id UUID NOT NULL,
    request_hash VARCHAR(64) NOT NULL,
    CONSTRAINT fk_savings_contributions_goal FOREIGN KEY (goal_id) REFERENCES savings_goals (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_savings_contributions_wallet FOREIGN KEY (wallet_id) REFERENCES personal_wallets (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT uk_savings_contributions_request_id UNIQUE (request_id),
    CONSTRAINT ck_savings_contributions_type CHECK (type IN ('ALLOCATE', 'RELEASE')),
    CONSTRAINT ck_savings_contributions_amount CHECK (amount > 0)
);

CREATE INDEX idx_savings_contributions_goal_date ON savings_contributions (goal_id, entry_date);
CREATE INDEX idx_savings_contributions_wallet_date ON savings_contributions (wallet_id, entry_date);

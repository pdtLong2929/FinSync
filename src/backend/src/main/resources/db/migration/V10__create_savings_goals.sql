CREATE TABLE savings_goals (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    name VARCHAR(100) NOT NULL,
    currency_code VARCHAR(3) NOT NULL,
    target_amount NUMERIC(19,2) NOT NULL,
    start_date DATE NOT NULL,
    target_date DATE,
    archived_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_savings_goal_name CHECK (LENGTH(BTRIM(name)) > 0),
    CONSTRAINT chk_savings_goal_currency CHECK (currency_code IN ('VND', 'USD')),
    CONSTRAINT chk_savings_goal_target CHECK (target_amount > 0),
    CONSTRAINT chk_savings_goal_dates CHECK (target_date IS NULL OR target_date >= start_date)
);

CREATE INDEX idx_savings_goals_user ON savings_goals (user_id, id DESC);

CREATE TABLE savings_contributions (
    id BIGSERIAL PRIMARY KEY,
    goal_id BIGINT NOT NULL REFERENCES savings_goals(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    wallet_id BIGINT NOT NULL REFERENCES personal_wallets(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    type VARCHAR(16) NOT NULL,
    amount NUMERIC(19,2) NOT NULL,
    entry_date DATE NOT NULL,
    request_id VARCHAR(128) NOT NULL UNIQUE,
    request_hash VARCHAR(255) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_savings_contribution_type CHECK (type IN ('ALLOCATE', 'RELEASE')),
    CONSTRAINT chk_savings_contribution_amount CHECK (amount > 0)
);

CREATE INDEX idx_savings_contributions_goal ON savings_contributions (goal_id, entry_date DESC, id DESC);
CREATE INDEX idx_savings_contributions_wallet ON savings_contributions (wallet_id);

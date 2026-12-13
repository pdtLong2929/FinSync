CREATE TABLE group_expenses (
    id BIGSERIAL PRIMARY KEY,
    group_id BIGINT NOT NULL REFERENCES groups(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    category_id BIGINT NOT NULL REFERENCES categories(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    created_by_member_id BIGINT NOT NULL REFERENCES group_members(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    paid_by_member_id BIGINT REFERENCES group_members(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    title VARCHAR(200) NOT NULL,
    note VARCHAR(2000),
    amount NUMERIC(19,2) NOT NULL,
    expense_date DATE NOT NULL,
    funding_source VARCHAR(16) NOT NULL,
    split_mode VARCHAR(16) NOT NULL,
    request_id VARCHAR(128) NOT NULL UNIQUE,
    request_hash VARCHAR(255) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_group_expenses_title CHECK (LENGTH(BTRIM(title)) > 0),
    CONSTRAINT chk_group_expenses_amount CHECK (amount > 0),
    CONSTRAINT chk_group_expenses_funding_source CHECK (funding_source IN ('MEMBERS', 'GROUP_FUND')),
    CONSTRAINT chk_group_expenses_split_mode CHECK (split_mode IN ('EQUAL', 'EXACT', 'PERCENTAGE', 'SHARES')),
    CONSTRAINT chk_group_expenses_payer_source CHECK (
        (funding_source = 'MEMBERS' AND paid_by_member_id IS NOT NULL)
        OR (funding_source = 'GROUP_FUND' AND paid_by_member_id IS NULL)
    )
);

CREATE INDEX idx_group_expenses_group_date
    ON group_expenses (group_id, expense_date DESC, id DESC);

CREATE TABLE group_expense_splits (
    id BIGSERIAL PRIMARY KEY,
    expense_id BIGINT NOT NULL REFERENCES group_expenses(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    member_id BIGINT NOT NULL REFERENCES group_members(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    amount NUMERIC(19,2) NOT NULL,
    input_value NUMERIC(19,2),
    split_order INTEGER NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_group_expense_splits_member UNIQUE (expense_id, member_id),
    CONSTRAINT uq_group_expense_splits_order UNIQUE (expense_id, split_order),
    CONSTRAINT chk_group_expense_splits_amount CHECK (amount >= 0),
    CONSTRAINT chk_group_expense_splits_input CHECK (input_value IS NULL OR input_value >= 0),
    CONSTRAINT chk_group_expense_splits_order CHECK (split_order >= 0)
);

CREATE INDEX idx_group_expense_splits_member ON group_expense_splits (member_id);

CREATE TABLE group_fund_entries (
    id BIGSERIAL PRIMARY KEY,
    group_wallet_id BIGINT NOT NULL REFERENCES group_wallets(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    member_id BIGINT REFERENCES group_members(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    expense_id BIGINT UNIQUE REFERENCES group_expenses(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    recorded_by_member_id BIGINT NOT NULL REFERENCES group_members(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    type VARCHAR(16) NOT NULL,
    amount NUMERIC(19,2) NOT NULL,
    entry_date DATE NOT NULL,
    note VARCHAR(2000),
    request_id VARCHAR(128) NOT NULL UNIQUE,
    request_hash VARCHAR(255) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_group_fund_entries_type CHECK (type IN ('CONTRIBUTION', 'REFUND', 'EXPENSE')),
    CONSTRAINT chk_group_fund_entries_amount CHECK (amount > 0),
    CONSTRAINT chk_group_fund_entries_links CHECK (
        (type IN ('CONTRIBUTION', 'REFUND') AND member_id IS NOT NULL AND expense_id IS NULL)
        OR (type = 'EXPENSE' AND member_id IS NULL AND expense_id IS NOT NULL)
    )
);

CREATE INDEX idx_group_fund_entries_wallet_date
    ON group_fund_entries (group_wallet_id, entry_date DESC, id DESC);

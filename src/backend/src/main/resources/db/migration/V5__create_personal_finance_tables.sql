-- Milestone M2: Personal Wallets, Personal Transactions, Attachments & Internal Transfers
-- Aligned with database_design.md (Final v1.0) §3.5 - §3.8.

CREATE TABLE personal_wallets (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    user_id UUID NOT NULL,
    name VARCHAR(100) NOT NULL,
    type VARCHAR(20) NOT NULL,
    currency_code VARCHAR(3) NOT NULL,
    opening_balance NUMERIC(19, 2) NOT NULL DEFAULT 0,
    color_key VARCHAR(30) NOT NULL DEFAULT 'violet',
    archived_at TIMESTAMPTZ,
    CONSTRAINT fk_personal_wallets_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_personal_wallets_name CHECK (btrim(name) <> ''),
    CONSTRAINT ck_personal_wallets_type CHECK (type IN ('CASH', 'BANK', 'CREDIT_CARD', 'E_WALLET')),
    CONSTRAINT ck_personal_wallets_currency CHECK (currency_code IN ('VND', 'USD')),
    CONSTRAINT ck_personal_wallets_opening_balance CHECK (opening_balance >= 0 OR type = 'CREDIT_CARD'),
    CONSTRAINT ck_personal_wallets_color_key CHECK (btrim(color_key) <> '')
);

CREATE INDEX idx_personal_wallets_user_archived ON personal_wallets (user_id, archived_at);

CREATE TABLE personal_transactions (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    wallet_id UUID NOT NULL,
    category_id UUID,
    type VARCHAR(16) NOT NULL,
    scope VARCHAR(20) NOT NULL DEFAULT 'PERSONAL',
    amount NUMERIC(19, 2) NOT NULL,
    transaction_date DATE NOT NULL,
    title VARCHAR(200) NOT NULL,
    note VARCHAR(2000),
    group_expense_id UUID,
    settlement_id UUID,
    group_fund_entry_id UUID,
    deleted_at TIMESTAMPTZ,
    undo_expires_at TIMESTAMPTZ,
    request_id UUID NOT NULL,
    request_hash VARCHAR(64) NOT NULL,
    CONSTRAINT fk_personal_transactions_wallet FOREIGN KEY (wallet_id) REFERENCES personal_wallets (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_personal_transactions_category FOREIGN KEY (category_id) REFERENCES categories (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_personal_transactions_group_expense FOREIGN KEY (group_expense_id) REFERENCES group_expenses (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_personal_transactions_settlement FOREIGN KEY (settlement_id) REFERENCES settlements (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_personal_transactions_group_fund_entry FOREIGN KEY (group_fund_entry_id) REFERENCES group_fund_entries (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT uk_personal_transactions_request_id UNIQUE (request_id),
    CONSTRAINT ck_personal_transactions_type CHECK (type IN ('INCOME', 'EXPENSE')),
    CONSTRAINT ck_personal_transactions_scope CHECK (scope IN ('PERSONAL', 'GROUP_MOVEMENT')),
    CONSTRAINT ck_personal_transactions_amount CHECK (amount > 0),
    CONSTRAINT ck_personal_transactions_title CHECK (btrim(title) <> ''),
    CONSTRAINT ck_personal_transactions_scope_links CHECK (
        (scope = 'PERSONAL' AND category_id IS NOT NULL
            AND group_expense_id IS NULL AND settlement_id IS NULL AND group_fund_entry_id IS NULL)
        OR (scope = 'GROUP_MOVEMENT' AND category_id IS NULL
            AND ((CASE WHEN group_expense_id IS NOT NULL THEN 1 ELSE 0 END)
               + (CASE WHEN settlement_id IS NOT NULL THEN 1 ELSE 0 END)
               + (CASE WHEN group_fund_entry_id IS NOT NULL THEN 1 ELSE 0 END)) = 1)
    ),
    CONSTRAINT ck_personal_transactions_soft_delete CHECK (
        (deleted_at IS NULL AND undo_expires_at IS NULL)
        OR (deleted_at IS NOT NULL AND undo_expires_at IS NOT NULL AND undo_expires_at > deleted_at)
    )
);

CREATE INDEX idx_personal_transactions_wallet_date ON personal_transactions (wallet_id, transaction_date DESC);
CREATE INDEX idx_personal_transactions_category_active ON personal_transactions (category_id, transaction_date)
    WHERE deleted_at IS NULL;
CREATE INDEX idx_personal_transactions_group_expense ON personal_transactions (group_expense_id);
CREATE INDEX idx_personal_transactions_settlement ON personal_transactions (settlement_id);
CREATE INDEX idx_personal_transactions_group_fund_entry ON personal_transactions (group_fund_entry_id);

CREATE TABLE transaction_attachments (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    transaction_id UUID NOT NULL,
    storage_key VARCHAR(512) NOT NULL,
    original_name VARCHAR(255) NOT NULL,
    content_type VARCHAR(100) NOT NULL,
    size_bytes BIGINT NOT NULL,
    sort_order INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT fk_transaction_attachments_tx FOREIGN KEY (transaction_id) REFERENCES personal_transactions (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT uk_transaction_attachments_storage_key UNIQUE (storage_key),
    CONSTRAINT uk_transaction_attachments_tx_order UNIQUE (transaction_id, sort_order),
    CONSTRAINT ck_transaction_attachments_storage_key CHECK (btrim(storage_key) <> ''),
    CONSTRAINT ck_transaction_attachments_original_name CHECK (btrim(original_name) <> ''),
    CONSTRAINT ck_transaction_attachments_content_type CHECK (btrim(content_type) <> ''),
    CONSTRAINT ck_transaction_attachments_size CHECK (size_bytes > 0),
    CONSTRAINT ck_transaction_attachments_sort_order CHECK (sort_order >= 0)
);

CREATE TABLE wallet_transfers (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    from_wallet_id UUID NOT NULL,
    to_wallet_id UUID NOT NULL,
    amount NUMERIC(19, 2) NOT NULL,
    transfer_date DATE NOT NULL,
    note VARCHAR(2000),
    request_id UUID NOT NULL,
    request_hash VARCHAR(64) NOT NULL,
    CONSTRAINT fk_wallet_transfers_from FOREIGN KEY (from_wallet_id) REFERENCES personal_wallets (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_wallet_transfers_to FOREIGN KEY (to_wallet_id) REFERENCES personal_wallets (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT uk_wallet_transfers_request_id UNIQUE (request_id),
    CONSTRAINT ck_wallet_transfers_distinct CHECK (from_wallet_id <> to_wallet_id),
    CONSTRAINT ck_wallet_transfers_amount CHECK (amount > 0)
);

CREATE INDEX idx_wallet_transfers_from_date ON wallet_transfers (from_wallet_id, transfer_date);
CREATE INDEX idx_wallet_transfers_to_date ON wallet_transfers (to_wallet_id, transfer_date);

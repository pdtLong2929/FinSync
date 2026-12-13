CREATE TABLE wallet_transfers (
    id BIGSERIAL PRIMARY KEY,
    from_wallet_id BIGINT NOT NULL REFERENCES personal_wallets(id),
    to_wallet_id BIGINT NOT NULL REFERENCES personal_wallets(id),
    amount NUMERIC(19,2) NOT NULL,
    transfer_date DATE NOT NULL,
    request_id VARCHAR(128) NOT NULL,
    request_hash VARCHAR(255) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_wallet_transfers_positive_amount CHECK (amount > 0),
    CONSTRAINT chk_wallet_transfers_distinct_wallets CHECK (from_wallet_id <> to_wallet_id)
);

CREATE INDEX idx_wallet_transfers_from_wallet ON wallet_transfers (from_wallet_id, transfer_date DESC, id DESC);
CREATE INDEX idx_wallet_transfers_to_wallet ON wallet_transfers (to_wallet_id, transfer_date DESC, id DESC);

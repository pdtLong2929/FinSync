CREATE TABLE settlements (
    id BIGSERIAL PRIMARY KEY,
    group_id BIGINT NOT NULL REFERENCES groups(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    payer_member_id BIGINT NOT NULL REFERENCES group_members(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    receiver_member_id BIGINT NOT NULL REFERENCES group_members(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    recorded_by_member_id BIGINT NOT NULL REFERENCES group_members(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    amount NUMERIC(19,2) NOT NULL,
    settlement_date DATE NOT NULL,
    note VARCHAR(2000),
    status VARCHAR(16) NOT NULL DEFAULT 'CONFIRMED',
    request_id VARCHAR(128) NOT NULL UNIQUE,
    request_hash VARCHAR(255) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_settlement_amount CHECK (amount > 0),
    CONSTRAINT chk_settlement_distinct CHECK (payer_member_id <> receiver_member_id),
    CONSTRAINT chk_settlement_status CHECK (status = 'CONFIRMED')
);

CREATE INDEX idx_settlements_group_date
    ON settlements (group_id, settlement_date DESC, id DESC);

-- Milestone PA5: Reference Exchange Rates (append-only history, non-custodial reference only).
-- Aligned with PA2/PA3 UC-ADM-04 (AF-03) and PA5_Task_Assignment without altering segregated VND/USD ledgers.

CREATE TABLE exchange_rates (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    base_currency VARCHAR(3) NOT NULL,
    target_currency VARCHAR(3) NOT NULL,
    rate NUMERIC(19, 6) NOT NULL,
    source VARCHAR(100) NOT NULL DEFAULT 'ADMIN_MANUAL',
    effective_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by_admin_id UUID,
    note VARCHAR(500),
    CONSTRAINT fk_exchange_rates_admin FOREIGN KEY (updated_by_admin_id)
        REFERENCES users (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_exchange_rates_base_currency CHECK (base_currency IN ('VND', 'USD')),
    CONSTRAINT ck_exchange_rates_target_currency CHECK (target_currency IN ('VND', 'USD')),
    CONSTRAINT ck_exchange_rates_distinct_pair CHECK (base_currency <> target_currency),
    CONSTRAINT ck_exchange_rates_positive_rate CHECK (rate > 0),
    CONSTRAINT ck_exchange_rates_source CHECK (btrim(source) <> '')
);

CREATE INDEX idx_exchange_rates_pair_effective
    ON exchange_rates (base_currency, target_currency, effective_at DESC, created_at DESC);
CREATE INDEX idx_exchange_rates_admin ON exchange_rates (updated_by_admin_id);

INSERT INTO exchange_rates (id, base_currency, target_currency, rate, source, note)
VALUES (
    '33333333-3333-4333-8333-333333333301',
    'USD',
    'VND',
    25000.000000,
    'SYSTEM_DEFAULT',
    'Initial reference USD/VND exchange rate'
)
ON CONFLICT DO NOTHING;

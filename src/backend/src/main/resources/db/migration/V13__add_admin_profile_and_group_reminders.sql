ALTER TABLE users
    ADD COLUMN IF NOT EXISTS display_name VARCHAR(50),
    ADD COLUMN IF NOT EXISTS phone_number VARCHAR(32),
    ADD COLUMN IF NOT EXISTS avatar_storage_key VARCHAR(512),
    ADD COLUMN IF NOT EXISTS role VARCHAR(32) NOT NULL DEFAULT 'USER',
    ADD COLUMN IF NOT EXISTS locked_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS lock_reason VARCHAR(500),
    ADD COLUMN IF NOT EXISTS last_login_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS token_version BIGINT NOT NULL DEFAULT 0;

ALTER TABLE users
    ADD CONSTRAINT chk_users_role CHECK (role IN ('USER', 'ADMIN'));

CREATE INDEX IF NOT EXISTS idx_users_role_status
    ON users (role, status);

ALTER TABLE notifications
    ADD COLUMN IF NOT EXISTS group_id BIGINT REFERENCES groups(id) ON DELETE RESTRICT ON UPDATE RESTRICT;

CREATE INDEX IF NOT EXISTS idx_notifications_group
    ON notifications (group_id)
    WHERE group_id IS NOT NULL;

CREATE TABLE IF NOT EXISTS admin_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    admin_user_id BIGINT REFERENCES users(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    attempted_email VARCHAR(255),
    action VARCHAR(64) NOT NULL,
    target_user_id BIGINT REFERENCES users(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    category_id BIGINT REFERENCES categories(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    reason VARCHAR(500),
    details TEXT,
    remote_ip VARCHAR(64),
    user_agent VARCHAR(255),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_admin_audit_logs_created
    ON admin_audit_logs (created_at DESC, id DESC);

CREATE TABLE IF NOT EXISTS exchange_rates_history (
    id BIGSERIAL PRIMARY KEY,
    base_currency VARCHAR(3) NOT NULL,
    quote_currency VARCHAR(3) NOT NULL,
    rate NUMERIC(19,6) NOT NULL,
    updated_by_user_id BIGINT REFERENCES users(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_exchange_rates_positive CHECK (rate > 0),
    CONSTRAINT chk_exchange_rates_pair CHECK (base_currency <> quote_currency)
);

INSERT INTO exchange_rates_history (base_currency, quote_currency, rate)
SELECT 'VND', 'USD', 25450.000000
WHERE NOT EXISTS (
    SELECT 1 FROM exchange_rates_history WHERE base_currency = 'VND' AND quote_currency = 'USD'
);

CREATE TABLE IF NOT EXISTS notification_batch_runs (
    id BIGSERIAL PRIMARY KEY,
    run_type VARCHAR(32) NOT NULL,
    status VARCHAR(24) NOT NULL,
    eligible_count INTEGER NOT NULL DEFAULT 0,
    sent_count INTEGER NOT NULL DEFAULT 0,
    skipped_count INTEGER NOT NULL DEFAULT 0,
    failed_count INTEGER NOT NULL DEFAULT 0,
    triggered_by VARCHAR(64) NOT NULL,
    started_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    finished_at TIMESTAMPTZ
);

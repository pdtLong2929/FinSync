ALTER TABLE categories
    ADD COLUMN name VARCHAR(100),
    ADD COLUMN icon_key VARCHAR(50) NOT NULL DEFAULT 'category',
    ADD COLUMN color_key VARCHAR(30) NOT NULL DEFAULT 'violet';

UPDATE categories
SET name = 'Category ' || id
WHERE name IS NULL;

ALTER TABLE categories
    ALTER COLUMN name SET NOT NULL;

CREATE UNIQUE INDEX uq_categories_type_name ON categories (type, LOWER(name));

INSERT INTO categories (name, type) VALUES
    ('Salary', 'INCOME'),
    ('Investment', 'INCOME'),
    ('Gift', 'INCOME'),
    ('Other income', 'INCOME'),
    ('Food', 'EXPENSE'),
    ('Transport', 'EXPENSE'),
    ('Housing', 'EXPENSE'),
    ('Utilities', 'EXPENSE'),
    ('Health', 'EXPENSE'),
    ('Shopping', 'EXPENSE'),
    ('Travel', 'EXPENSE'),
    ('Other expense', 'EXPENSE')
ON CONFLICT DO NOTHING;

ALTER TABLE personal_transactions
    ADD COLUMN title VARCHAR(200) NOT NULL DEFAULT 'Transaction';

ALTER TABLE personal_transactions
    ALTER COLUMN note TYPE VARCHAR(2000);

UPDATE personal_transactions
SET category_id = (
        SELECT id FROM categories
        WHERE type = personal_transactions.type
          AND name = CASE
              WHEN personal_transactions.type = 'INCOME' THEN 'Other income'
              ELSE 'Other expense'
          END
    )
WHERE category_id IS NULL;

UPDATE personal_transactions
SET request_id = 'legacy-' || id
WHERE request_id IS NULL;

UPDATE personal_transactions
SET request_hash = MD5('legacy-request-' || id) || MD5('legacy-payload-' || id)
WHERE request_hash IS NULL;

UPDATE personal_transactions
SET undo_expires_at = deleted_at + INTERVAL '7 seconds'
WHERE deleted_at IS NOT NULL AND undo_expires_at IS NULL;

ALTER TABLE personal_transactions
    ALTER COLUMN request_id SET NOT NULL,
    ALTER COLUMN request_hash SET NOT NULL;

ALTER TABLE personal_transactions
    ADD CONSTRAINT chk_personal_transactions_positive_amount CHECK (amount > 0),
    ADD CONSTRAINT chk_personal_transactions_type CHECK (type IN ('INCOME', 'EXPENSE')),
    ADD CONSTRAINT chk_personal_transactions_scope CHECK (scope = 'PERSONAL'),
    ADD CONSTRAINT chk_personal_transactions_category CHECK (category_id IS NOT NULL),
    ADD CONSTRAINT chk_personal_transactions_deletion_window CHECK (
        (deleted_at IS NULL AND undo_expires_at IS NULL)
        OR (deleted_at IS NOT NULL AND undo_expires_at > deleted_at)
    ),
    ADD CONSTRAINT chk_personal_transactions_title CHECK (LENGTH(BTRIM(title)) > 0);

CREATE UNIQUE INDEX uq_personal_transactions_request_id ON personal_transactions (request_id);
CREATE INDEX idx_personal_transactions_wallet_history
    ON personal_transactions (wallet_id, transaction_date DESC, id DESC)
    WHERE deleted_at IS NULL;
CREATE INDEX idx_personal_transactions_category_history
    ON personal_transactions (category_id, transaction_date DESC)
    WHERE deleted_at IS NULL;

CREATE TABLE transaction_attachments (
    id BIGSERIAL PRIMARY KEY,
    transaction_id BIGINT NOT NULL REFERENCES personal_transactions(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    storage_key VARCHAR(512) NOT NULL UNIQUE,
    original_name VARCHAR(255) NOT NULL,
    content_type VARCHAR(100) NOT NULL,
    size_bytes BIGINT NOT NULL,
    sort_order INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_transaction_attachments_content_type
        CHECK (content_type IN ('image/jpeg', 'image/png', 'image/webp')),
    CONSTRAINT chk_transaction_attachments_size CHECK (size_bytes > 0),
    CONSTRAINT chk_transaction_attachments_sort_order CHECK (sort_order >= 0),
    CONSTRAINT uq_transaction_attachments_sort_order UNIQUE (transaction_id, sort_order)
);

CREATE INDEX idx_transaction_attachments_transaction
    ON transaction_attachments (transaction_id);

ALTER TABLE personal_wallets
    ADD CONSTRAINT uq_personal_wallet_id_user UNIQUE (id, user_id);

ALTER TABLE personal_transactions
    DROP CONSTRAINT chk_personal_transactions_scope,
    DROP CONSTRAINT chk_personal_transactions_category,
    ADD COLUMN source_user_id BIGINT,
    ADD COLUMN group_expense_id BIGINT REFERENCES group_expenses(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    ADD COLUMN settlement_id BIGINT REFERENCES settlements(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    ADD COLUMN group_fund_entry_id BIGINT REFERENCES group_fund_entries(id) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE personal_transactions
    ADD CONSTRAINT fk_personal_transactions_source_user
        FOREIGN KEY (source_user_id) REFERENCES users(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    ADD CONSTRAINT fk_personal_transactions_source_wallet_owner
        FOREIGN KEY (wallet_id, source_user_id) REFERENCES personal_wallets(id, user_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    ADD CONSTRAINT chk_personal_transactions_scope CHECK (
        (scope = 'PERSONAL'
            AND category_id IS NOT NULL
            AND source_user_id IS NULL
            AND group_expense_id IS NULL
            AND settlement_id IS NULL
            AND group_fund_entry_id IS NULL)
        OR
        (scope = 'GROUP_MOVEMENT'
            AND category_id IS NULL
            AND source_user_id IS NOT NULL
            AND num_nonnulls(group_expense_id, settlement_id, group_fund_entry_id) = 1)
    );

CREATE UNIQUE INDEX uq_personal_transaction_group_expense_user
    ON personal_transactions (source_user_id, group_expense_id)
    WHERE group_expense_id IS NOT NULL;
CREATE UNIQUE INDEX uq_personal_transaction_settlement_user
    ON personal_transactions (source_user_id, settlement_id)
    WHERE settlement_id IS NOT NULL;
CREATE UNIQUE INDEX uq_personal_transaction_fund_entry_user
    ON personal_transactions (source_user_id, group_fund_entry_id)
    WHERE group_fund_entry_id IS NOT NULL;

CREATE INDEX idx_personal_transactions_group_expense ON personal_transactions (group_expense_id)
    WHERE group_expense_id IS NOT NULL;
CREATE INDEX idx_personal_transactions_settlement ON personal_transactions (settlement_id)
    WHERE settlement_id IS NOT NULL;
CREATE INDEX idx_personal_transactions_group_fund_entry ON personal_transactions (group_fund_entry_id)
    WHERE group_fund_entry_id IS NOT NULL;

-- Milestone M4: In-App Notifications
-- Aligned with database_design.md (Final v1.0) §3.20, §4.2, and §5.2.
-- Note: fk_notifications_ai_analysis -> ai_analyses(id) will be added in V9 when ai_analyses is created.

CREATE TABLE notifications (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    user_id UUID NOT NULL,
    type VARCHAR(24) NOT NULL,
    title VARCHAR(200) NOT NULL,
    body VARCHAR(2000) NOT NULL,
    budget_id UUID,
    group_expense_id UUID,
    settlement_id UUID,
    ai_analysis_id UUID,
    dedup_key VARCHAR(200) NOT NULL,
    read_at TIMESTAMPTZ,
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_notifications_budget FOREIGN KEY (budget_id) REFERENCES budgets (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_notifications_group_expense FOREIGN KEY (group_expense_id) REFERENCES group_expenses (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_notifications_settlement FOREIGN KEY (settlement_id) REFERENCES settlements (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT uk_notifications_user_dedup UNIQUE (user_id, dedup_key),
    CONSTRAINT ck_notifications_type CHECK (type IN ('BUDGET_80', 'BUDGET_100', 'DEBT_REMINDER', 'SETTLEMENT_RECORDED', 'AI_READY', 'SYSTEM')),
    CONSTRAINT ck_notifications_title CHECK (btrim(title) <> ''),
    CONSTRAINT ck_notifications_body CHECK (btrim(body) <> ''),
    CONSTRAINT ck_notifications_dedup_key CHECK (btrim(dedup_key) <> ''),
    CONSTRAINT ck_notifications_type_links CHECK (
        (type IN ('BUDGET_80', 'BUDGET_100') AND budget_id IS NOT NULL AND group_expense_id IS NULL AND settlement_id IS NULL AND ai_analysis_id IS NULL)
        OR (type = 'DEBT_REMINDER' AND group_expense_id IS NOT NULL AND budget_id IS NULL AND settlement_id IS NULL AND ai_analysis_id IS NULL)
        OR (type = 'SETTLEMENT_RECORDED' AND settlement_id IS NOT NULL AND budget_id IS NULL AND group_expense_id IS NULL AND ai_analysis_id IS NULL)
        OR (type = 'AI_READY' AND ai_analysis_id IS NOT NULL AND budget_id IS NULL AND group_expense_id IS NULL AND settlement_id IS NULL)
        OR (type = 'SYSTEM' AND budget_id IS NULL AND group_expense_id IS NULL AND settlement_id IS NULL AND ai_analysis_id IS NULL)
    )
);

CREATE INDEX idx_notifications_user_created ON notifications (user_id, created_at DESC);
CREATE INDEX idx_notifications_user_unread ON notifications (user_id, created_at) WHERE read_at IS NULL;

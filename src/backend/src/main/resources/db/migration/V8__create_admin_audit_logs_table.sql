-- Milestone M6: System Administration & Immutable Audit Logs (Group 10)
-- Aligned with database_design.md (Final v1.0) §3.22 and §5.2.

CREATE TABLE admin_audit_logs (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    admin_user_id UUID NOT NULL,
    target_user_id UUID,
    category_id UUID,
    action VARCHAR(24) NOT NULL,
    reason VARCHAR(500),
    before_data JSONB,
    after_data JSONB NOT NULL,
    CONSTRAINT fk_admin_audit_logs_admin FOREIGN KEY (admin_user_id) REFERENCES users (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_admin_audit_logs_target_user FOREIGN KEY (target_user_id) REFERENCES users (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_admin_audit_logs_category FOREIGN KEY (category_id) REFERENCES categories (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_admin_audit_logs_action CHECK (
        action IN ('USER_LOCK', 'USER_UNLOCK', 'CATEGORY_CREATE', 'CATEGORY_UPDATE', 'CATEGORY_ARCHIVE', 'CATEGORY_RESTORE')
    ),
    CONSTRAINT ck_admin_audit_logs_action_target CHECK (
        (action IN ('USER_LOCK', 'USER_UNLOCK') AND target_user_id IS NOT NULL AND category_id IS NULL)
        OR (action IN ('CATEGORY_CREATE', 'CATEGORY_UPDATE', 'CATEGORY_ARCHIVE', 'CATEGORY_RESTORE')
            AND category_id IS NOT NULL AND target_user_id IS NULL)
    ),
    CONSTRAINT ck_admin_audit_logs_lock_reason CHECK (
        action <> 'USER_LOCK' OR (reason IS NOT NULL AND btrim(reason) <> '')
    ),
    CONSTRAINT ck_admin_audit_logs_before_json CHECK (before_data IS NULL OR jsonb_typeof(before_data) = 'object'),
    CONSTRAINT ck_admin_audit_logs_after_json CHECK (jsonb_typeof(after_data) = 'object'),
    CONSTRAINT ck_admin_audit_logs_create_before CHECK (action <> 'CATEGORY_CREATE' OR before_data IS NULL)
);

CREATE INDEX idx_admin_audit_logs_admin_created ON admin_audit_logs (admin_user_id, created_at DESC);
CREATE INDEX idx_admin_audit_logs_target_user_created ON admin_audit_logs (target_user_id, created_at DESC);
CREATE INDEX idx_admin_audit_logs_category_created ON admin_audit_logs (category_id, created_at DESC);

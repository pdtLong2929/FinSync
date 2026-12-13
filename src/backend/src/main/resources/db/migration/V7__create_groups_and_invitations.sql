CREATE TABLE groups (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(1000),
    currency_code VARCHAR(3) NOT NULL,
    archived_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_groups_name CHECK (LENGTH(BTRIM(name)) > 0),
    CONSTRAINT chk_groups_currency CHECK (currency_code IN ('VND', 'USD'))
);

CREATE TABLE group_members (
    id BIGSERIAL PRIMARY KEY,
    group_id BIGINT NOT NULL REFERENCES groups(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    user_id BIGINT REFERENCES users(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    display_name VARCHAR(100) NOT NULL,
    role VARCHAR(16) NOT NULL DEFAULT 'MEMBER',
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    member_order INTEGER NOT NULL,
    joined_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    left_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_group_members_group_user UNIQUE (group_id, user_id),
    CONSTRAINT uq_group_members_group_order UNIQUE (group_id, member_order),
    CONSTRAINT chk_group_members_name CHECK (LENGTH(BTRIM(display_name)) > 0),
    CONSTRAINT chk_group_members_role CHECK (role IN ('OWNER', 'MEMBER')),
    CONSTRAINT chk_group_members_status CHECK (status IN ('ACTIVE', 'LEFT')),
    CONSTRAINT chk_group_members_order CHECK (member_order >= 0),
    CONSTRAINT chk_group_members_owner_active CHECK (
        role <> 'OWNER' OR (user_id IS NOT NULL AND status = 'ACTIVE')
    ),
    CONSTRAINT chk_group_members_left_at CHECK (
        (status = 'ACTIVE' AND left_at IS NULL)
        OR (status = 'LEFT' AND left_at IS NOT NULL)
    )
);

CREATE UNIQUE INDEX uq_group_members_single_owner
    ON group_members (group_id)
    WHERE role = 'OWNER' AND status = 'ACTIVE';

CREATE INDEX idx_group_members_user
    ON group_members (user_id);

CREATE TABLE group_wallets (
    id BIGSERIAL PRIMARY KEY,
    group_id BIGINT NOT NULL UNIQUE REFERENCES groups(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    name VARCHAR(100) NOT NULL DEFAULT 'Shared fund',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_group_wallets_name CHECK (LENGTH(BTRIM(name)) > 0)
);

CREATE TABLE group_invitations (
    id BIGSERIAL PRIMARY KEY,
    group_id BIGINT NOT NULL REFERENCES groups(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    created_by_member_id BIGINT NOT NULL REFERENCES group_members(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    target_member_id BIGINT REFERENCES group_members(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    max_uses INTEGER NOT NULL DEFAULT 1,
    use_count INTEGER NOT NULL DEFAULT 0,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_group_invitations_uses CHECK (use_count >= 0 AND max_uses > 0 AND use_count <= max_uses),
    CONSTRAINT chk_group_invitations_target_max_uses CHECK (target_member_id IS NULL OR max_uses = 1),
    CONSTRAINT chk_group_invitations_expiry CHECK (expires_at > created_at)
);

CREATE INDEX idx_group_invitations_group ON group_invitations (group_id);
CREATE INDEX idx_group_invitations_creator ON group_invitations (created_by_member_id);
CREATE INDEX idx_group_invitations_target ON group_invitations (target_member_id);

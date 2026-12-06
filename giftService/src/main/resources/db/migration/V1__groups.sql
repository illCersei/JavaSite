CREATE TABLE gift_group (
    id UUID PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    created_by UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE group_member (
    id UUID PRIMARY KEY,
    group_id UUID NOT NULL REFERENCES gift_group(id),
    user_id UUID NOT NULL,
    role VARCHAR(10) NOT NULL CHECK (role IN ('OWNER', 'ADMIN', 'MEMBER')),
    joined_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (group_id, user_id)
);
CREATE UNIQUE INDEX one_group_owner ON group_member(group_id) WHERE role = 'OWNER';
CREATE INDEX member_groups ON group_member(user_id, group_id);
CREATE TABLE group_invite (
    id UUID PRIMARY KEY,
    group_id UUID NOT NULL REFERENCES gift_group(id),
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    max_uses INT NOT NULL CHECK (max_uses > 0),
    uses INT NOT NULL DEFAULT 0 CHECK (uses >= 0 AND uses <= max_uses),
    revoked BOOLEAN NOT NULL DEFAULT false
);

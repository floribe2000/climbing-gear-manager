-- A club owns gear like a user does: the items have owner_type GROUP and the id of the club as owner_id. The club is
-- its own owner, so that its record reaches everybody who may see its gear.
CREATE TABLE clubs (
    id         UUID PRIMARY KEY,
    owner_type TEXT        NOT NULL,
    owner_id   UUID        NOT NULL,
    name       TEXT        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    deleted_at TIMESTAMPTZ,
    server_seq BIGINT      NOT NULL UNIQUE,
    CHECK (owner_type = 'GROUP' AND owner_id = id)
);

-- The owner is the member.
CREATE TABLE club_memberships (
    id         UUID PRIMARY KEY,
    owner_type TEXT        NOT NULL CHECK (owner_type = 'USER'),
    owner_id   UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    club_id    UUID        NOT NULL REFERENCES clubs (id),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    deleted_at TIMESTAMPTZ,
    server_seq BIGINT      NOT NULL UNIQUE
);

CREATE INDEX club_memberships_pull ON club_memberships (owner_type, owner_id, server_seq);
-- Somebody who comes back gets a new membership. The old ones stay as tombstones.
CREATE UNIQUE INDEX club_memberships_current ON club_memberships (club_id, owner_id) WHERE deleted_at IS NULL;

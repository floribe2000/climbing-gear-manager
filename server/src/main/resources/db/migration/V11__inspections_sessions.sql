CREATE TABLE inspection_sessions (
    id          UUID PRIMARY KEY,
    owner_type  TEXT        NOT NULL,
    owner_id    UUID        NOT NULL,
    title       TEXT        NOT NULL,
    started_at  TIMESTAMPTZ NOT NULL,
    finished_at TIMESTAMPTZ,
    item_ids    JSONB       NOT NULL,
    notes       TEXT,
    created_at  TIMESTAMPTZ NOT NULL,
    updated_at  TIMESTAMPTZ NOT NULL,
    deleted_at  TIMESTAMPTZ,
    server_seq  BIGINT      NOT NULL UNIQUE
);

CREATE INDEX inspection_sessions_pull ON inspection_sessions (owner_type, owner_id, server_seq);

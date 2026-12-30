-- The items of a kit are one column, because clients always send the whole list. They have no foreign key: deleted items
-- stay in the list, and the rows of items are never removed.
CREATE TABLE kits (
    id          UUID PRIMARY KEY,
    owner_type  TEXT        NOT NULL,
    owner_id    UUID        NOT NULL,
    name        TEXT        NOT NULL,
    description TEXT,
    sort_order  INTEGER     NOT NULL,
    item_ids    JSONB       NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL,
    updated_at  TIMESTAMPTZ NOT NULL,
    deleted_at  TIMESTAMPTZ,
    server_seq  BIGINT      NOT NULL UNIQUE
);

CREATE INDEX kits_pull ON kits (owner_type, owner_id, server_seq);

CREATE TABLE inspections (
    id                  UUID PRIMARY KEY,
    owner_type          TEXT        NOT NULL,
    owner_id            UUID        NOT NULL,
    item_id             UUID        NOT NULL REFERENCES gear_items (id),
    session_id          UUID,
    inspected_at        DATE        NOT NULL,
    inspector_id        UUID        NOT NULL,
    outcome             TEXT        NOT NULL,
    resulting_condition TEXT        NOT NULL,
    notes               TEXT,
    answers             JSONB       NOT NULL,
    created_at          TIMESTAMPTZ NOT NULL,
    updated_at          TIMESTAMPTZ NOT NULL,
    deleted_at          TIMESTAMPTZ,
    server_seq          BIGINT      NOT NULL UNIQUE
);

CREATE INDEX inspections_pull ON inspections (owner_type, owner_id, server_seq);
CREATE INDEX inspections_item ON inspections (item_id);

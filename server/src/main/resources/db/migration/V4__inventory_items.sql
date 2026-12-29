-- The tag id is not unique on purpose: two offline devices can create the same tag, and rejecting one would lose data.
CREATE TABLE gear_items (
    id                                          UUID PRIMARY KEY,
    owner_type                                  TEXT        NOT NULL,
    owner_id                                    UUID        NOT NULL,
    tag_id                                      TEXT        NOT NULL,
    category                                    TEXT        NOT NULL,
    material_id                                 UUID        NOT NULL REFERENCES materials (id),
    check_interval_days_override                INTEGER,
    max_lifetime_from_manufacture_days_override INTEGER,
    brand                                       TEXT,
    model                                       TEXT,
    name                                        TEXT,
    attributes                                  JSONB       NOT NULL,
    purchase_date                               DATE,
    manufacture_date                            DATE,
    first_use_date                              DATE,
    condition                                   TEXT        NOT NULL,
    last_inspection_date                        DATE,
    notes                                       TEXT,
    retired_at                                  DATE,
    retired_reason                              TEXT,
    created_at                                  TIMESTAMPTZ NOT NULL,
    updated_at                                  TIMESTAMPTZ NOT NULL,
    deleted_at                                  TIMESTAMPTZ,
    server_seq                                  BIGINT      NOT NULL UNIQUE
);

CREATE INDEX gear_items_pull ON gear_items (owner_type, owner_id, server_seq);

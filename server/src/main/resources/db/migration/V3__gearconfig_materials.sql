CREATE TABLE materials (
    id                                  UUID PRIMARY KEY,
    name                                TEXT        NOT NULL,
    description                         TEXT,
    check_interval_days                 INTEGER     NOT NULL,
    worn_check_interval_days            INTEGER,
    max_lifetime_from_manufacture_days  INTEGER,
    max_lifetime_from_first_use_days    INTEGER,
    sort_order                          INTEGER     NOT NULL,
    archived                            BOOLEAN     NOT NULL,
    updated_at                          TIMESTAMPTZ NOT NULL,
    deleted_at                          TIMESTAMPTZ,
    server_seq                          BIGINT      NOT NULL UNIQUE
);

-- Defaults. Plastics and textiles age: 3652 days are ten years.
INSERT INTO materials (id, name, description, check_interval_days, max_lifetime_from_manufacture_days, sort_order,
                       archived, updated_at, server_seq)
VALUES ('6d0f7a52-3c1e-4b0e-9a55-0c5b1f0e0001', 'Polyamide (nylon)', 'Ropes, harnesses, slings', 365, 3652, 10,
        FALSE, date_trunc('milliseconds', now()), nextval('server_seq')),
       ('6d0f7a52-3c1e-4b0e-9a55-0c5b1f0e0002', 'Dyneema/UHMWPE', 'Thin slings and quickdraw slings', 365, 3652, 20,
        FALSE, date_trunc('milliseconds', now()), nextval('server_seq')),
       ('6d0f7a52-3c1e-4b0e-9a55-0c5b1f0e0003', 'Aluminium', 'Carabiners, belay devices, cams', 365, NULL, 30,
        FALSE, date_trunc('milliseconds', now()), nextval('server_seq')),
       ('6d0f7a52-3c1e-4b0e-9a55-0c5b1f0e0004', 'Steel', 'Ice screws, crampons, steel carabiners', 365, NULL, 40,
        FALSE, date_trunc('milliseconds', now()), nextval('server_seq')),
       ('6d0f7a52-3c1e-4b0e-9a55-0c5b1f0e0005', 'EPS/Polycarbonate', 'Helmets', 365, 3652, 50,
        FALSE, date_trunc('milliseconds', now()), nextval('server_seq'));

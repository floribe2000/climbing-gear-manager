-- The lock of all writes, see SyncWrite. Without it, a client could see a later server_seq first and miss the new rows.
SELECT pg_advisory_xact_lock(4327001);

-- One row per user, made by the server at the first login. Clients only change it.
CREATE TABLE user_settings (
    id                   UUID PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    owner_type           TEXT        NOT NULL,
    owner_id             UUID        NOT NULL,
    due_soon_window_days INTEGER     NOT NULL,
    timezone             TEXT        NOT NULL,
    locale               TEXT        NOT NULL,
    created_at           TIMESTAMPTZ NOT NULL,
    updated_at           TIMESTAMPTZ NOT NULL,
    deleted_at           TIMESTAMPTZ,
    server_seq           BIGINT      NOT NULL UNIQUE,
    CHECK (owner_type = 'USER' AND owner_id = id)
);

-- The same values as in Accounts. Times have milliseconds, because clients may not store more.
INSERT INTO user_settings (id, owner_type, owner_id, due_soon_window_days, timezone, locale, created_at, updated_at,
                           server_seq)
SELECT id, 'USER', id, 30, 'UTC', 'en', date_trunc('milliseconds', now()), date_trunc('milliseconds', now()),
       nextval('server_seq')
FROM users;

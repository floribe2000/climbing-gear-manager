-- One row per person and login server. The id, not the Keycloak subject, is the owner of all records, so a rebuilt
-- Keycloak can be linked to the existing data again.
CREATE TABLE users (
    id         UUID PRIMARY KEY,
    issuer     TEXT        NOT NULL,
    subject    TEXT        NOT NULL,
    username   TEXT        NOT NULL,
    email      TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (issuer, subject)
);

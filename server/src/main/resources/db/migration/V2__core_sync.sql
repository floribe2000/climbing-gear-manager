-- Every write to a synchronised table takes the next value. Clients use the highest one they have seen as cursor.
CREATE SEQUENCE server_seq;

-- Mutations that were applied, so that a repeated one is recognised.
CREATE TABLE sync_mutations (
    user_id     UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    mutation_id UUID        NOT NULL,
    applied_at  TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (user_id, mutation_id)
);

-- Finds the time of the last push.
CREATE INDEX sync_mutations_applied_at ON sync_mutations (applied_at);

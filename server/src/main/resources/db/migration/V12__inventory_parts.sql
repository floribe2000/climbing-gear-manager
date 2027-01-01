-- The parts are one field of their item, so that a change replaces the whole list. Existing items have none, so their
-- records stay the same and clients do not have to pull them again.
ALTER TABLE gear_items ADD COLUMN parts JSONB NOT NULL DEFAULT '[]';

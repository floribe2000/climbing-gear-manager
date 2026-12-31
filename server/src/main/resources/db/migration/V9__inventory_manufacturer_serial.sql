-- Not unique on purpose, like the tag id: a rejected item would lose data. Existing items have no serial number, so their
-- records stay the same and clients do not have to pull them again.
ALTER TABLE gear_items ADD COLUMN manufacturer_serial TEXT;

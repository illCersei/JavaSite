-- The application no longer reads or writes event phases. Preserve the legacy
-- column and its values; a default allows new events without rewriting history.
ALTER TABLE gift_event ALTER COLUMN status SET DEFAULT 'WISHES_OPEN';

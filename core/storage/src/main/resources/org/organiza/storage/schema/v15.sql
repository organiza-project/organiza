-- Organiza local schema v15. See docs/schema.md and ADR-0042.
-- Habits, dailies, to-dos and the XP log sync between a person's own devices, sealed. Each XP event
-- gains an id every device agrees on, and sync_record remembers the last state of each synced row
-- that was sent or received, so a change goes out once and the later of two changes wins.

ALTER TABLE rpg_event ADD COLUMN uid TEXT;
UPDATE rpg_event SET uid = lower(hex(randomblob(16))) WHERE uid IS NULL;
CREATE UNIQUE INDEX rpg_event_uid ON rpg_event (uid);

CREATE TABLE sync_record (
    key   TEXT PRIMARY KEY,
    hash  TEXT,
    at_ms INTEGER NOT NULL
) STRICT, WITHOUT ROWID;

PRAGMA user_version = 15;

-- Organiza local schema v16. See docs/schema.md.
-- Dailies gain an optional local reminder time (0..1439), synced alongside rpg_task.

ALTER TABLE rpg_task ADD COLUMN reminder_minute INTEGER CHECK (reminder_minute IS NULL OR reminder_minute BETWEEN 0 AND 1439);

PRAGMA user_version = 16;

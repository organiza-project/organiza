# Local schema

The source of truth is the scripts in
[`schema/`](../core/storage/src/main/resources/org/organiza/storage/schema/), applied in
order by `Migrations` and tested by `SchemaV1Test` and `MigrationsTest`. The current
version is 16. Decisions are in ADR-0004, ADR-0006, ADR-0008, ADR-0011, ADR-0013, ADR-0016, ADR-0018, ADR-0019 and ADR-0024.

| Table | Purpose | Notes |
|-------|---------|-------|
| `rule` | A named set of blocks, optionally bound to a calendar tag | `calendar_tag` is `#focus`, `#deepwork` and so on |
| `rule_target` | What a rule blocks | `package`, `domain` or, on Linux, `process`; full URLs are not stored |
| `session` | A planned or running block period | History survives rule deletion; calendar occurrences are unique per UID and start; from v8 a tier: lockdown, standard or monitor |
| `habit` | A criterion and its plan; syncs to linked devices (v15) | `manual`, `screen_time_under` or `zero_launches`; daily, weekly or monthly with a target of met days and an optional reminder time; from v8 an optional minute goal and linked app |
| `habit_log` | One result per habit per local day | Holds the result only, never the underlying usage; syncs, sealed (v15) |
| `habit_minutes` | Minutes logged by hand per habit and day (v8) | App minutes from a linked app are read live and never stored; syncs, sealed (v15) |
| `note` | A journal entry or reminder (v11), with a typed title (v13) | Typed or dictated; leaves the device only when the person asks the AI about it |
| `calendar_event` | An event on the calendar, with an optional reminder before it (v14) | Its title stays on the device |
| `device_usage` | Other linked devices' minutes per app and day (v12) | Opened from sealed reports; never sent from here |
| `tamper_event` | A capability lost during a session | Capability and time only; columns are pinned by a test |
| `usage_limit` | A daily foreground limit per app | 5 to 720 minutes; applies all day |
| `setting` | Switches and small values outside sessions | Reels and Shorts blocking, the last day RPG damage was settled |
| `rpg_task` | A habit, daily or to-do | Syncs, sealed, to linked devices only (v15); only a to-do has a done time; from v16 dailies may carry `reminder_minute` |
| `rpg_event` | Each XP or HP change, applied in time order | One `daily` row per task and day; rows outlive a deleted task; from v15 a `uid` every device agrees on |
| `sync_record` | The last state of each synced row sent or received (v15) | A hash and a time per row, so a change goes out once and the later change wins |
| `intervention_event` | A blocked app or site, and whether the person stayed focused or overrode | The block-list entry, never the URL; reason, note and pass length for overrides; columns are pinned by a test |
| `focus_change` | The app that came to the front on the Linux desktop, or none (v9) | Time and desktop app only, never window titles or URLs; Linux has no OS usage log, so the app keeps this one |

## Conventions

- All tables are `STRICT`, and `PRAGMA foreign_keys = ON` is required on every connection.
- Instants are `*_at_ms`, UTC epoch milliseconds. Days are `local_date`, ISO-8601.
- The date `GLOB` checks catch format errors only, so `2026-13-45` passes. The domain layer
  validates real dates.
- Primary keys are app-generated text IDs.
- A released `vN.sql` is never edited. Changes ship as a new version with tests.
- On Android this SQL runs under SQLCipher (ADR-0008). Calendar events are stored only as a UID
  and times, never titles or descriptions.

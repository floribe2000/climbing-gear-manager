# contract

Records, rules and messages of every slice, in `com.floribe2000.climbinggear.contract.<slice>`. The apps and the server
share them, so a rule exists only once. No Compose, no Room, no Ktor.

| Slice | Content |
|---|---|
| `inventory` | Items and kits, categories, conditions, tag ids, check and retirement dates |
| `inspections` | Inspections and sessions, and what an inspection means for an item |
| `gearconfig` | Materials and checklist questions, maintained by admins |
| `account` | The signed-in user and the synchronised settings |
| `export` | Format of the data export (not started) |

Records are sent as JSON exactly as they are defined here, with `GearJson` from `core`. Rules for changing them:

- A new field needs a default value, because older data does not have it.
- A new value of an enum is safe: older apps show it as `UNKNOWN` and leave it alone.
- Anything else needs a higher `minClientVersion`.

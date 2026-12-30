# contract

Records, rules and messages of every slice, in `com.floribe2000.climbinggear.contract.<slice>`. The apps and the server
share them, so a rule exists only once. No Compose, no Room, no Ktor.

| Slice | Content |
|---|---|
| `inventory` | Items and kits, categories, conditions, tag ids, check and retirement dates |
| `inspections` | Inspections and sessions, and what an inspection means for an item |
| `gearconfig` | Materials and checklist questions, maintained by admins |
| `account` | The signed-in user and the synchronised settings |
| `clubs` | Clubs, their members, and the messages for managing them |
| `export` | Format of the data export (not started) |

Records are sent as JSON exactly as they are defined here, with `GearJson` from `core`. Rules for changing them:

- A new field needs a default value, because older data does not have it. This is only safe at the top level of a
  record. Older apps would delete new fields inside nested objects, such as an inspection answer.
- An enum that has the value `UNKNOWN` can get new values: older apps show them as `UNKNOWN` and leave them alone.
- Anything else needs a higher `minClientVersion`.

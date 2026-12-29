# server

The API and its database, in `com.floribe2000.climbinggear.server.<slice>`.

| Package | Content |
|---|---|
| `core` | Authentication, sync endpoints, database access, health checks |
| `shell` | Puts the slices together and starts the server |
| `inventory` | Items and kits |
| `inspections` | Inspections and sessions |
| `gearconfig` | Materials and checklist questions |
| `account` | Users and their settings |
| `export` | Data export |

A slice may use `core`, any contract, and the `api` package of other slices. `ArchitectureSpec` enforces this.

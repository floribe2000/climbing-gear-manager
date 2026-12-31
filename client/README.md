# client

Everything the Android and the web app have in common, in `com.floribe2000.climbinggear.client.<slice>`.

| Package | Content |
|---|---|
| `core` | Local database, sync engine, HTTP client, theme |
| `shell` | Puts the slices together: database, dependency injection, navigation |
| `inventory` | Items and kits |
| `inspections` | Inspection sessions, wizard and history |
| `gearconfig` | Materials and checklist questions |
| `account` | Login, account and settings |
| `scanning` | Reads tag ids with the camera (Android only) |
| `export` | Saves all gear in a JSON file: share sheet on Android, download in the browser |
| `dashboard` | What is due |

A slice may use `core`, any contract, and the `api` package of other slices. `ArchitectureSpec` enforces this.

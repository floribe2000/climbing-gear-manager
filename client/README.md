# client

Everything the Android and the web app have in common, in `com.floribe2000.climbinggear.client.<slice>`.

| Package | Content |
|---|---|
| `core` | Local database, sync engine, HTTP client, list of open pages, theme |
| `shell` | Puts the slices together: database, dependency injection, navigation |
| `inventory` | Items and kits |
| `inspections` | Inspection sessions, wizard and history |
| `gearconfig` | Materials and checklist questions, with the pages on which admins maintain them |
| `account` | Login, account and settings |
| `clubs` | Clubs of the user, the choice whose gear is shown, and the page on which an admin manages clubs |
| `scanning` | Reads tag ids with the camera (Android only) |
| `export` | Saves all gear of the chosen inventory in a JSON file: share sheet on Android, download in the browser |
| `dashboard` | What is due |
| `reminders` | Notifications about what is due, from a daily job on the phone (Android only) |

A slice may use `core`, any contract, and the `api` package of other slices. `ArchitectureSpec` enforces this.

## Own gear and club gear

The local database holds the records of the user and of all clubs the user belongs to. `Inventories.chosen` says which
of them the user looks at.

- `items()` and `kits()` return only the chosen inventory. Lists and everything that counts or exports gear use these.
- `allItems()` and `allKits()` return everything. They are for finding a single record, whoever it belongs to.
- `Inspections.inspections()` and `Sessions.sessions()` return everything as well. Filter sessions by their owner, and
  inspections by their item.
- `itemsWithStatus()` and `allItemsWithStatus()` do the same for items with their status. Always get a status from there,
  because it depends on the settings of the user.
- A new record gets the owner that was chosen when its editor was opened, a copy the owner of the original. It never
  moves to another one.

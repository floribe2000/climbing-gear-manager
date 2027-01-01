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
| `clubs` | Clubs and their members |
| `export` | Data export: all own gear of a user in one JSON file, `GET /api/v1/export` |

A slice may use `core`, any contract, and the `api` package of other slices. `ArchitectureSpec` enforces this.

## Settings

| Variable | Meaning |
|---|---|
| `DATABASE_URL` | JDBC URL of a PostgreSQL 18 database, including the login: `jdbc:postgresql://host:5432/gear?user=…&password=…` |
| `OIDC_ISSUER` | Address of the Keycloak realm, for example `https://auth.floribe2000.com/realms/gear` |
| `OIDC_AUDIENCE` | Audience that access tokens must have: `gear-api` |
| `PORT` | Default 8080 |
| `LOG_LEVEL` | Default `INFO` |
| `WEB_ROOT` | Directory with the built web app, served under `/app/`. Without it the server only offers the API |

The server brings the database schema up to date when it starts, and stops if the database cannot be reached.

## Running it locally

```bash
docker run -d --name gear-db -p 5432:5432 -e POSTGRES_USER=gear -e POSTGRES_PASSWORD=gear postgres:18
export DATABASE_URL='jdbc:postgresql://localhost:5432/gear?user=gear&password=gear'
export OIDC_ISSUER=http://localhost:8081/realms/gear OIDC_AUDIENCE=gear-api
export JAVA_TOOL_OPTIONS=-Dlogback.configurationFile=logback-dev.xml   # readable log output
./gradlew :server:run
```

The tests start their own PostgreSQL and need Docker.

## Synchronised records

| Entity | Clients can |
|---|---|
| `material` | read; admins change them through `/api/v1/admin/materials` |
| `question` | read; admins change them through `/api/v1/admin/questions` |
| `item` | read and change |
| `kit` | read and change; contains no items of other owners |
| `inspection` | read and change; a new one also updates condition and `lastInspectionDate` of its item |
| `session` | read and change; contains no items of other owners |
| `userSettings` | read, update; the server creates them at the first login |
| `club`, `clubMembership` | read; admins change them through `/api/v1/admin/clubs` |

A pull contains the records of the user, the materials and the questions, or, at `/api/v1/sync/clubs/<id>/pull`, the records of one
club. Records of a club have the owner type `GROUP`. Which clubs a user belongs to is looked up at every request.

A new kind of record needs a table (`SyncTable` or `OwnedSyncTable`), a handler (`SyncHandler` or `OwnedSyncHandler`) and
one line in `Application.gearServer`. If users should find it in their export, it also has to be added to
`GearExport`. Push, pull, ownership and conflicts are the same for all and live in `core.sync`.

## Changing the database

Add a new file to `src/main/resources/db/migration` with the next number and the slice in its name, for example
`V42__inventory_item_photos.sql`. Never change a file that has been on `main`: databases that already ran it refuse to start.
Existing data has to survive every migration.

- A migration that changes records clients can pull has to set `server_seq = nextval('server_seq')` and `updated_at` on
  them, otherwise nobody hears of the change. Before that it takes the write lock, because an old server may still be
  running: `SELECT pg_advisory_xact_lock(4327001);`
- The previous server version should be able to read the new schema and the data written with it, or going back to it is
  not possible. New enum values and new columns without a default break that.
- Update the server before the app. An older server ignores fields it does not know, and the app then loses them.

## Restoring a backup

Clients remember how far they have read. After a restore they can miss changes that reuse the same numbers, and they
still show records that the backup does not contain. The server only notices this while no new changes have been made.
Until there is a better way, delete the app's data on every phone after a restore and sign in again. Changes that have
not been sent yet are lost by that. The web app needs nothing, because it loads everything at every start.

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
| `material` | read |
| `item` | read and change |
| `inspection` | read and change; also sets `lastInspectionDate` of the item, but not its condition |

A new kind of record needs a table (`SyncTable` or `OwnedSyncTable`), a handler (`SyncHandler` or `OwnedSyncHandler`) and
one line in `Application.gearServer`. Push, pull, ownership and conflicts are the same for all and live in `core.sync`.

## Changing the database

Add a new file to `src/main/resources/db/migration` with the next number and the slice in its name, for example
`V6__inventory_kits.sql`. Never change a file that has been on `main`: databases that already ran it refuse to start.
Existing data has to survive every migration.

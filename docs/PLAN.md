# Climbing Gear Manager – Implementation Plan

> Status: planning session finished 2026-09-18, reviewed 2026-12-29 (login chain, sync rules,
> release pipeline and scope corrected). This file is the hand-off document for
> implementation (human or AI agent).

## 1. Context

A multi-user inventory for climbing PPE (personal protective equipment), self-hosted under
`floribe2000.com`. Each user has a private inventory. Clubs can own gear that their members share
(first version in milestone M4b); trip planning comes later. Every physical piece of gear carries a tough tag with a sequential ID (e.g.
`A12`, `042`). A user wants to:

- register each item with its properties (category, material, purchase date, manufacture
  date, condition, custom tag ID, notes), including many identical items with distinct IDs;
- group items into named lists ("kits", e.g. *Sport rack*, *Alpine rack*);
- have the next check date computed from material type, last check and condition, and a
  retire-by date computed from manufacture date and material lifetime;
- run periodic inspections: walk through a list of items, answer category-specific questions,
  record the result and the new condition;
- use it on an Android phone (native app, camera scanning of tag IDs) and from Linux/Windows
  desktops in the browser;
- later: plan outdoor trips with a group, define required gear per person / per team / per
  group by *type* (not model), and get suggestions who can lend what.

The project was planned before any code existed. The module READMEs show what is
implemented so far.

## 2. Decisions made in this session

| Topic | Decision |
|---|---|
| Stack | Kotlin Multiplatform + Compose Multiplatform (Android native app, Compose for Web on Kotlin/Wasm for desktop browsers), Ktor server |
| Data | Server (Postgres) is source of truth. The Android app keeps a full local replica of the user's data (Room 3, on disk) plus an outbox and works offline. The web app is **online only**: same code, but its Room database is in memory and is filled by a pull at every start, so nothing is stored in the browser (§6.1). Sync is last-write-wins per field (§6.2, §7) |
| Hosting | Production on the user's existing k3s cluster: Kustomize manifests synced by GitOps (Flux/Argo), Traefik ingress. Reachable from the internet **only** through a Cloudflare Tunnel that forwards straight to Traefik: no public host IP, no port forwarding, no open inbound ports (§8.3). Cloudflare provides TLS and bot/DDoS protection. App at `gear.floribe2000.com`, Keycloak at `auth.floribe2000.com`. Postgres (CloudNativePG) and Keycloak are deployed by this plan. Local development uses Docker Compose with the same Traefik + oauth2-proxy wiring |
| Auth | Multi-user from v1 against a dedicated Keycloak instance; each user has a private inventory. Accounts are **invite-only**: self-registration is off and the admin creates each account. Users sign in with their password or with Google, which is an optional identity provider inside Keycloak and only works for accounts that already exist (§8.2). The apps, oauth2-proxy and the server only ever trust Keycloak's tokens. Android: OIDC Auth Code + PKCE in the app (bearer tokens). Web: login enforced by oauth2-proxy as a Traefik ForwardAuth middleware (session cookie, whole site behind login), tokens never reach browser JavaScript |
| Ownership | Every record has a polymorphic owner (`ownerType` USER or GROUP), so club-owned gear needs no data migration of item tables |
| Clubs | Requested 2026-12-30: soon, a small version in which selected users switch between their own gear and a club's (§4.5, M4b). The final app also restricts who may create a club and what each member may do in it (§11, Later) |
| Scanning | Android only: camera + on-device OCR (ML Kit Text Recognition), tags are plain printed text, not QR/barcode. Desktop: typed ID / search. Also reads the manufacturer's Data Matrix and QR codes for the serial number (§11, M6) |
| Config | Categories fixed in code. Materials (intervals, lifetimes) and checklist questions are global, admin-editable data with seeded defaults |
| Lifetime | Track manufacture date + per-material max lifetime from v1 |
| Gear made of several parts | Requested 2026-12-30: an item can list parts with their own material and dates, for example the sling of a belay device. The earliest retire-by date counts. Condition and checks belong to the whole item (§4.3, M5b) |
| Photos | Not in v1; schema keeps room for attachments |
| Languages | English (default) + German via Compose resources |
| Repo / CI | GitHub + GitHub Actions, images to GHCR; every `main` build goes to the Play Store internal testing track (workload identity auth), releases are tagged |
| Export | JSON export of own data in v1; CSV import later |
| Commits | Imperative mood, short summary line, optional brief body separated by a blank line |
| Lint | ktlint (`ktlint_official`) driven by a shared `.editorconfig` so IntelliJ and the linter agree; detekt for static analysis without its formatting rules |
| Architecture | Vertical Slice Architecture: slices as packages (`inventory`, `inspections`, `gearconfig`, `account`, `clubs`, `scanning`, `export`, `dashboard`, from M5a on `reminders`) inside `core` / `contract` / `client` / `server` modules, boundaries enforced by ArchUnit rules in a Kotest spec; tests live inside the slice |
| Package | `com.floribe2000.climbinggear` |
| Logging | Kermit everywhere. Clients: one logger per slice with Logcat/console writers. Server: Kermit with a custom `Slf4jLogWriter` so records flow through SLF4J → Logback (JSON, MDC, OTel bridge). No PII in logs (no tag notes, no e-mail addresses) |
| Observability | Server instrumented by the OpenTelemetry Java agent; traces, metrics **and logs** exported over OTLP to an OpenTelemetry Collector that fans out to the existing Prometheus/Mimir and to Tempo + Loki (deployed by an optional kustomization, since the cluster has neither yet). Existing Grafana consumes all three. No client-side telemetry in v1 beyond a `traceparent` header |
| Testing | Kotest 6 (framework + assertions + property testing) on all targets, JUnit 4 only for Android instrumented tests; every milestone ships with tests; CI blocks merges on failures |
| Branches | `main` protected; `feature/<topic>` and `fix/<topic>` branches with readable names, merged via PR |
| Cost | The build and deployment pipeline must be free: public GitHub repo, standard hosted runners only, GHCR, Sigstore, Renovate/Dependabot, no metered SaaS; public images straight from Docker Hub, which does not limit GitHub's hosted runners (see `docs/CI.md` §7). Server hosting is existing infrastructure and out of scope of this rule |

### Verified library versions (29 December 2026)

Latest stable releases on that date, limited by the AGP rule below. These are the starting
values for `gradle/libs.versions.toml` and the image tags; Renovate keeps them current.

**Build toolchain (upgrade as one set):**

| Tool | Version | Notes |
|---|---|---|
| Android Gradle plugin | 9.4.1 | **Must stay on 9.4.x**: IntelliJ does not support newer versions. Needs Gradle ≥ 9.6.0. AGP 9.5 exists and is skipped on purpose |
| Kotlin | 2.5.0 | KMP, Kotlin/Wasm. Officially supports AGP 8.8.2–9.4.1 and Gradle 8.14–9.8.1, so AGP 9.4 needs at least this version (Kotlin 2.4.2x ends at AGP 9.3.1) |
| Gradle | 9.9.x (9.9.4) | Newer than what Kotlin 2.5.0 documents (up to 9.8.1), because vulnerabilities in 9.8.2 are only fixed in 9.9. The full build passes with it |
| KSP | 2.3.16 | Versioned independently of Kotlin since 2.3; used by Room and Kotest |
| Compose Multiplatform | 1.13.0 | Web target is **Beta**; JS fallback mode exists for browsers without WasmGC. Needs `compileSdk` 37.1, which AGP 9.4 supports. The Compose compiler plugin always has the Kotlin version |
| JVM | 21 (LTS) | Server runtime and Gradle JDK. Reviewed 2026-12-29: stay on 21, the set was tested on it and nothing needs Java 25. The version is set in one place (Gradle toolchain + base image) so the server can move to 25 later |
| ktlint / ktlint-gradle | 1.8.0 / 15.0.1 | Set the ktlint version explicitly, the Gradle plugin defaults to 1.5.0 |
| detekt | 2.0.0-alpha.8 (`dev.detekt`) | Pre-release on purpose: the last stable release (1.23.8, February 2025) predates Kotlin 2.5, alpha.8 is built against it. Move to 2.0.0 once released |
| Kover | 0.9.9 | Coverage |
| Gradle Play Publisher | 4.1.2 | Play uploads |

**Libraries and services:**

| Library | Version | Notes |
|---|---|---|
| Ktor | 3.6.3 | Server (Netty) + multiplatform client; typed auth and OIDC plugin new in 3.6 |
| Room | 3.0.3 | KMP targets Android/JVM/iOS/JS/WasmJS; `androidx.sqlite:sqlite-web` 2.7.1 Web-Worker driver, used with an in-memory database on the web (no OPFS file, §6.1); all DAO functions are `suspend` or return `Flow`. 3.1.0 is at rc01 |
| Navigation 3, Lifecycle (JetBrains builds) | 1.2.0, 2.11.0 | Multiplatform navigation and view models. Navigation 2 only receives critical fixes. Navigation 3 has no support for the address bar and history of the browser yet (CMP-8924), so the web app has its own (§6.4) |
| CameraX | 1.7.0 | Android scanner preview and `ImageAnalysis` |
| WorkManager | 2.12.0 | The daily job for reminders on Android (§11, M5a) |
| ML Kit Text Recognition | 16.0.1 (`com.google.mlkit:text-recognition`) | Bundled Latin model, on-device |
| kotlin-multiplatform-oidc (kalinjul) | 0.18.4 | Auth Code + PKCE + discovery, used on **Android only** (its wasmJs support is not needed, see §6.3) |
| Exposed, Flyway | 1.6.2, 13.15.0 | Server persistence + migrations; Flyway needs `flyway-database-postgresql` as well |
| PostgreSQL JDBC driver, HikariCP | 42.7.15, 7.1.0 | |
| Koin | 4.2.2 | DI (multiplatform) |
| kotlinx-datetime, kotlinx-serialization, kotlinx-coroutines | 0.9.1, 1.13.0, 1.11.0 | |
| Kotest | 6.3.0 | Gradle plugin `io.kotest` (KSP-based), `kotest-framework-engine` in `commonTest`, `kotest-runner-junit5` on JVM, `kotest-assertions-core`, `kotest-property`, Testcontainers/Koin extensions. Wasm engine is feature-limited (no annotation config) |
| ArchUnit | 1.5.1 | Slice-boundary rules (`slices()` API) on the JVM classes of `contract`, `client`, `server`, run inside a Kotest spec |
| Testcontainers, Turbine | 2.0.5, 1.2.1 | Testcontainers 2 modules are prefixed: `testcontainers-postgresql`. `kotlinx-coroutines-test` and Compose UI Test follow their parent versions |
| Kermit | 2.2.1 | Logging API on every target: Logcat / browser console writers on clients, custom SLF4J writer on the server; supports wasmJs |
| Logback + logstash-logback-encoder | 1.6.10 / 9.0 | Server log backend and JSON console output; fed by Kermit through `Slf4jLogWriter`. Encoder 9 uses Jackson 3; `jackson-bom` lifts it to a version without known vulnerabilities |
| OpenTelemetry Java agent / API | 2.34.0 / 1.69.1 | `-javaagent` in the server image; instruments Ktor 3/Netty, JDBC, HikariCP, kotlinx-coroutines (context propagation across suspension), Logback appender bridge for OTLP logs; `opentelemetry-api` + `opentelemetry-extension-kotlin` for custom spans in suspend code |
| PostgreSQL | 18.7 | Not 19: Keycloak's documentation lists PostgreSQL 18 as its newest tested version, and app and Keycloak should run the same major |
| CloudNativePG | 1.31.0 | Postgres operator for the app DB and the Keycloak DB, with scheduled backups through the Barman Cloud plugin (the built-in `barmanObjectStore` is removed in 1.32) |
| Keycloak | 26.8.4 | Realm `gear`, clients `gear-app` (public, PKCE, Android) and `gear-web` (confidential, oauth2-proxy), realm role `gear-admin` |
| oauth2-proxy | 7.15.6 | Web login enforcement as a Traefik ForwardAuth middleware; sessions in Valkey |
| Valkey | 9.2.2 | Redis-protocol compatible, BSD-3 licensed |
| Traefik | 3.8.3 (Compose); k3s-bundled v3 in prod | Ingress + `forwardAuth` middleware. k3s bundles its own, usually older, 3.x release: pin the Compose image to the cluster's version once it is known |
| OpenTelemetry Collector (contrib) | 0.167.0 | Receives OTLP from the server; exports to Prometheus/Mimir (remote write or OTLP), Tempo, Loki |
| Tempo, Loki | 3.1.2, 3.7.11 | Traces and logs backends, monolithic mode, optional kustomization. Tempo 3 configs no longer have `ingester` or `compactor` blocks |
| grafana/otel-lgtm | 0.44.0 | Single dev container with Collector + Grafana + Tempo + Loki + Prometheus for Compose |

**What the AGP 9 line means for the modules:** `core`, `contract` and `client` use
`com.android.kotlin.multiplatform.library`; using `com.android.library` in a KMP module is
deprecated and goes away in AGP 10. That plugin has a single variant and no build types,
its unit tests are off until enabled with `withHostTest { }`, and its test source sets are
`androidHostTest` and `androidDeviceTest`. `app/android` is a plain `com.android.application`
module and does not apply the separate `org.jetbrains.kotlin.android` plugin, because Kotlin
support is built into AGP 9. `renovate.json` limits AGP with `allowedVersions: "<9.5"` and
Gradle with `"<9.10"` until IntelliJ and Kotlin support more.

This set was built together in a throwaway project: debug APK, release bundle, wasm
distribution, Kotest on JVM, Android host and wasmJs, Room, Compose UI, and the server against
PostgreSQL 18. Not covered: device tests, real Play uploads and the deployed services.

**Why Room 3 instead of SQLDelight:** Room 3.0 is stable, supports wasmJs and persists to OPFS
out of the box. SQLDelight's web-worker driver runs on sql.js in memory and needs hand-written
IndexedDB persistence. Room's "everything is suspend/Flow" fits the async web storage model.

**Known risk – Compose for Web is Beta.** Canvas rendering means no native browser forms,
weaker text selection/printing, multi-MB initial download, and it needs a WasmGC-capable
browser (Chrome 119+, Firefox 120+, Safari 18.2+) unless the JS fallback is built too.
Mitigation: keep all rules in the slice contracts and all persistence/sync in the slices'
data code; screens are a thin layer. If the web experience turns out unacceptable, a
TypeScript web UI can be added against the same server API without touching contracts, sync
or server code.

## 3. Repository layout – Vertical Slice Architecture

The code is organised by **feature slice**, not by technical layer. A slice owns everything
for one capability: models, rules, API DTOs, client persistence, sync handlers, view models
and screens on the client, and routes plus persistence on the server. Layers only appear
*inside* a slice.

KMP forces one horizontal cut: the server must depend on a slice's models/rules/DTOs but must
not pull in Compose or Room. Each slice therefore has a **contract** half (pure Kotlin) and a
**client** half (Room + Compose). Room also needs one `@Database` class that lists all
entities, and the pages must be assembled somewhere; a thin **app shell** does
both. Slices are packages inside a small number of Gradle modules; an ArchUnit test enforces
the boundaries (see §10).

Base package: `com.floribe2000.climbinggear`.

```
climbing-gear/
  settings.gradle.kts, build.gradle.kts, gradle/libs.versions.toml
  build-logic/                  # convention plugins: KMP library, linters + coverage, app version from git
  docs/PLAN.md, docs/CI.md, docs/adr/, docs/deploy.md, docs/play-upload.md, docs/testing.md
  scripts/ci/                   # integration-compose.sh, validate-manifests.sh (same commands CI runs)
  core/                         # KMP (android, jvm, wasmJs). Cross-cutting, Compose-free, tiny:
                                #   ids/dates, OwnerRef + AccessPolicy, sync envelope + mutation types, Result/error types
  contract/                     # KMP (android, jvm, wasmJs). Compose-free. One package per slice:
    …contract.inventory         #   GearItem, Kit, Category, Condition, CheckRules, TagIds, attribute schemas, DTOs
    …contract.inspections       #   Inspection, InspectionSession, InspectionRules, DTOs
    …contract.gearconfig        #   Material, ChecklistQuestion, DTOs
    …contract.account           #   UserInfo, roles, UserSettings (synced: dueSoonWindowDays, timezone, locale)
    …contract.clubs             #   Club, ClubMembership, DTOs of the admin routes
    …contract.export            #   Export document schema
  client/                       # KMP (android, jvm for tests, wasmJs). Room + Compose. One package per slice:
    …client.inventory           #   Room entities/DAO, repository, sync handler, view models, screens (list, detail, editor, bulk create, kits)
    …client.inspections         #   entities/DAO, repository, sync handler, session + wizard screens, history
    …client.gearconfig          #   entities/DAO, repository, sync handler, admin screens
    …client.account             #   AuthSession expect/actual, Ktor client auth, login/account screen, UserSettings on the account screen + sync handler
    …client.scanning            #   TagScanner expect/actual (Android actual), scan screen
    …client.export              #   JSON export use case + share/download actual
    …client.clubs               #   entities/DAO, sync handlers, inventory switcher, admin page
    …client.dashboard           #   due-items home screen (reads inventory via its public API)
    …client.reminders           #   daily notification about due items, androidMain: WorkManager job, switch, notification
    …client.core                #   drivers, HttpClient, SyncEngine + registry,
                                #   `Navigator` and `Addresses`, design system/theme, string resources
    …client.shell               #   composition root, exempt from the slice rules: AppDatabase (@Database listing
                                #   all slices' entities), Koin root, assembly of pages and routes
  client/sqlite-worker/         # own web worker around @sqlite.org/sqlite-wasm, the script the Room web driver talks to
  server/                       # Ktor 3.6, JVM 21. One package per slice + core:
    …server.inventory           #   Exposed tables, routes, sync handlers, seed data for this slice
    …server.inspections, …server.gearconfig, …server.account, …server.clubs, …server.export
    …server.core                #   JWT auth, AccessPolicy wiring, CSRF guard, sync push/pull endpoint + handler registry,
                                #   Flyway, health, static web app hosting
  app/
    android/                    # Android entry point: MainActivity, OIDC redirect activity, CameraX/ML Kit wiring, DI start
    web/                        # wasmJs entry point: index.html, ComposeViewport; no auth code, no service worker
  deploy/
    compose/                    # local dev stack: docker-compose.yml, traefik/, oauth2-proxy.cfg, .env.example
    keycloak/realm-export.json  # shared by compose and k8s (ConfigMap)
    k8s/base/, k8s/overlays/{staging,prod}/
    k8s/observability/          # optional kustomization: OTel Collector, Tempo, Loki (monolithic), Grafana datasources + dashboards ConfigMaps
  .github/workflows/_build.yml, ci.yml, quick.yml, release.yml, nightly.yml   # see docs/CI.md
  renovate.json
```

Module dependency direction: `app/*` → `client` → `contract` → `core`; `server` → `contract`
→ `core`. `core` and `contract` depend only on kotlinx-datetime/serialization/coroutines.

Slice rules (enforced by ArchUnit on the JVM target of `client`, `contract` and `server`):

- A slice may import `core`, any contract package, and `client.core` / `server.core`.
- Contract packages are the public part of their slice. Which contract packages may import each other is listed in the `ArchitectureSpec` of `contract`.
- A slice may import **another slice only through that slice's `api` sub-package**
  (e.g. `client.inventory.api.Inventory` used by `inspections`, `ItemStatuses` used by `dashboard`);
  never its entities, DAOs, tables or screens.
- Cross-cutting infrastructure (`client.core`, `server.core`) never imports a slice. Slices
  register themselves (sync handlers, navigation entries, Koin modules, routes) through
  registries defined in core and wired in the app shell / server `Application.module()`.
- Adding a slice = new package in `contract`, `client`, `server` + one line each in the
  Koin root, `AppDatabase` entity list, pages, `allRoutes` and server routing. Nothing else.
- Composition roots are the only code that may import every slice, and only the entry points
  import them: `client.shell` (`AppDatabase`, Koin root, pages) and `server.shell`
  (`Application.module()`). Both are excluded from the ArchUnit slice rules. Room foreign keys
  never cross a slice, because that would mean importing another slice's entity.

ArchUnit expression of the rules (one `ArchitectureSpec` per module, `jvmTest`):
`slices().matching("..client.(*)..").should().notDependOnEachOther().ignoreDependency(alwaysTrue(), resideInAPackage("..api.."))`,
plus `noClasses().that().resideInAPackage("..client.core..").should().dependOnClassesThat().resideInAnyPackage(<slice packages>)`
and, for `contract`/`core`, `noClasses().should().dependOnClassesThat().resideInAnyPackage("androidx.compose..", "androidx.room..")`.
Classes are imported from the module's own JVM `build/classes` so common code is covered.

Tests live inside the slice they test (`commonTest`/`jvmTest` mirror the slice package);
cross-slice flows are tested in `client.shell` and `server.core`.

## 4. Domain model (slice contracts)

Types below live in `core` (ownership) and in the `contract.<slice>` packages named per
section. All IDs are UUID strings generated on the client that creates the record, so offline
creation never collides. Only `UserSettings` are created by the server, with the id of the user. Every syncable user entity carries an `owner: OwnerRef`, `createdAt`,
`updatedAt`, `deletedAt?` (soft delete) — see §7.

```kotlin
enum class OwnerType { USER, GROUP }          // GROUP is a club (§4.5)
data class OwnerRef(val type: OwnerType, val id: String)   // id = internal user UUID for USER (users.id, mapped from the Keycloak sub, §5), club UUID for GROUP
```

Ownership rules from day one, so clubs need no change to the item tables:
- `owner` is stored as two columns (`owner_type`, `owner_id`) on every user entity.
  A `tagId` should be unique per owner among live items, but this is **not** a database
  constraint: two offline devices can create the same tag, a soft-deleted item must not block
  its tag, and a rejected create would lose data. Duplicates among non-deleted items are found
  by a query and shown as a warning that the user resolves.
- Access is decided by one function `AccessPolicy.canRead/canWrite(user, ownerRef)` in
  `core`: the user's own records, and those of the clubs the user belongs to (§4.5).
- A sync pull returns the records of one owner: the user, or one club if the app asks for it (§7).
- `Inspection.inspectorId` is always a user, independent of who owns the item.

### 4.1 Fixed enums (code; `contract.inventory` and `contract.inspections`)

```kotlin
enum class Category { ROPE, SLING, HARNESS, HELMET, CARABINER, QUICKDRAW, BELAY_DEVICE,
  PROTECTION /* cams, nuts */, ICE_SCREW, CRAMPONS, ICE_TOOL, VIA_FERRATA_SET, OTHER }

enum class Condition { NEW, GOOD, WORN, DAMAGED /* do not use until inspected */, RETIRED }

enum class InspectionOutcome { PASS, PASS_WITH_WEAR, FAIL, RETIRE }

enum class QuestionType { YES_NO, CHOICE, NUMBER, TEXT }

// Category, Condition, InspectionOutcome and QuestionType also have UNKNOWN: what a newer version sent. It is never a valid new value.

enum class DerivedStatus { OK, CHECK_DUE_SOON, CHECK_OVERDUE, RETIRE_DUE_SOON, RETIRE_DUE,
  DO_NOT_USE, RETIRED, MISSING_DATA }
```

### 4.2 Global configuration entities (`contract.gearconfig`; admin-editable, synced to all users, read-only for non-admins)

```kotlin
data class Material(
  id, name: String, description: String?,                 // e.g. "Polyamide (nylon)", "Dyneema/UHMWPE", "Aluminium", "Steel", "EPS/Polycarbonate"
  checkIntervalDays: Int,                                  // default 365
  wornCheckIntervalDays: Int?,                             // interval when condition == WORN; null → checkIntervalDays / 2
  maxLifetimeFromManufactureDays: Int?,                    // e.g. 10 years for textiles, null = unlimited (metal)
  maxLifetimeFromFirstUseDays: Int?,                       // optional manufacturer rule
  sortOrder: Int, archived: Boolean)

data class ChecklistQuestion(
  id, category: Category, text: LocalizedText /* en, de */, helpText: LocalizedText?,
  type: QuestionType, choices: List<QuestionChoice>,       // CHOICE only, 2 to 20
  failAnswer: Boolean?,                                    // YES_NO only: the answer that implies FAIL (true = "yes", false = "no"); null = informational, never fails
  sortOrder: Int, archived: Boolean)

data class QuestionChoice(text: LocalizedText,
  fails: Boolean,                                          // this answer implies FAIL
  remembered: Boolean)                                     // the next inspection of the item starts with this answer
```

Seeded defaults (Flyway migration on server): materials above; ~5-8 questions per category
(rope: sheath damage, core feel, length measured, fall history; carabiner: gate action, burrs,
corrosion, wear grooves; harness: stitching, buckles, tie-in wear; helmet: shell cracks, foam
dents, straps; etc.). Questions are data, so adding one is an admin action, not a release.
The first questions were written by Claude in English and German. They are a starting point
that the admin reviews and changes in the app.

Every text exists in both languages, so the server refuses a question with a missing one. An answer to a choice stores the
text that the user saw, not a key, for the same reason as the text of the question (§4.3): old inspections stay readable
whatever happens to the question.

`remembered` is for answers such as "It has no loop": a belay device does not grow one between two inspections. The first
questions set it for all answers of this kind. Admins should not set it for anything that has to be looked at again, and the
editor says so. Like all answers, it is found by its text, so a reworded answer has to be chosen once more.

Which answer to a yes/no question is the bad one depends on the question, so it is set per
question through `failAnswer`. Questions are worded naturally and never negated just to make
"no" the failing answer:

| Question | `failAnswer` |
|---|---|
| "Does the gate close and lock properly?" | `false` ("no" fails) |
| "Can the gate be opened abnormally?" | `true` ("yes" fails) |
| "Is the rope's middle mark still visible?" | `null` (recorded only) |

The inspection wizard therefore must not style "yes" as good and "no" as bad; it highlights an
answer as failing only when it equals `failAnswer`.

### 4.3 User entities (`contract.inventory`: GearItem, Kit; `contract.inspections`: the rest)

```kotlin
data class GearItem(
  id, owner: OwnerRef,
  tagId: String,                    // user-visible ID, normalised (trim, uppercase); duplicates per owner are flagged, not rejected
  category: Category, materialId,
  checkIntervalDaysOverride: Int?,                // per-item values that win over the material: manufacturer rules and
  maxLifetimeFromManufactureDaysOverride: Int?,   // mixed-material gear (a quickdraw's sling ages, its carabiners do not)
  brand: String?, model: String?,   // used for implicit grouping "12× Petzl Spirit"
  name: String?,                    // optional label
  manufacturerSerial: String?,      // serial number from the manufacturer, exactly as printed; in addition to tagId, not unique
  attributes: Map<String, String>,  // category-specific facts: rope.lengthM, rope.diameterMm, sling.lengthCm, ... (validated by category schema in domain)
  purchaseDate: LocalDate?, manufactureDate: LocalDate?, firstUseDate: LocalDate?,
  condition: Condition,
  lastInspectionDate: LocalDate?,   // derived: newest non-deleted Inspection; set by the server (§5), read-only for clients
  notes: String?, retiredAt: LocalDate?, retiredReason: String?,
  parts: List<GearPart> = emptyList(),            // ordered; added in M5b
  createdAt, updatedAt, deletedAt?)

data class GearPart(                              // embedded in the item, no record of its own
  id, name: String /* "Sling" */, category: Category /* which checklist questions apply */, materialId,
  tagId: String?, manufacturerSerial: String?,             // only if the part has one of its own
  manufactureDate: LocalDate?, firstUseDate: LocalDate?,   // null = unknown; the item's dates are never used instead
  maxLifetimeFromManufactureDaysOverride: Int?, notes: String?)

data class Kit(id, owner: OwnerRef, name, description?, sortOrder, itemIds: List<String> /* ordered */,
  createdAt, updatedAt, deletedAt?)                       // no separate KitItem entity: it would need its own sync envelope

data class InspectionSession(                              // one "annual check" run
  id, owner: OwnerRef, title, startedAt, finishedAt?, itemIds: List<String> /* scope snapshot, 1 to 1000 */, notes?)

data class Inspection(                                     // one item checked once
  id, owner: OwnerRef /* same as the item's owner */, itemId, sessionId?, inspectedAt: LocalDate, inspectorId,
  outcome: InspectionOutcome, resultingCondition: Condition, notes?,
  answers: List<InspectionAnswer>)
data class InspectionAnswer(questionId, questionTextSnapshot, valueBool?, valueNumber?, valueText?, valueChoice?,
  failed: Boolean,                                         // this answer made the check fail, as it was judged on that day
  partId?, partNameSnapshot?)                              // null = the item itself

data class UserSettings(                                   // contract.account; one per user, synced
  id /* = userId */, owner: OwnerRef, dueSoonWindowDays: Int = 30, timezone: String /* IANA */,
  locale: String /* "en" | "de" */, createdAt, updatedAt)
```

Answers snapshot the question text and whether the answer failed, so old inspections stay readable after admins edit
questions. The server limits their number and length (`InspectionRules.problems`). The progress of a session is not
stored: an item is done as soon as there is an inspection with this `sessionId`. The server checks sessions like kits: no
items of other owners, but items it does not know are accepted, because the
server may have refused one that was created offline.
`Attachment` (itemId/inspectionId, url, mime) is reserved for a later milestone; do not build
storage now, just don't design against it.

**Gear made of several parts.** Some gear is one piece in use but ages at different speeds, for example an
assisted-braking device with a metal body, a textile sling and a carabiner that is only used with it.

- The item's own material, dates and lifetime describe the main body and **always count**. Parts are what else belongs
  to it. An item without parts works as before.
- What decides is independence, not the tag: a piece that is also used elsewhere, is checked on its own, or is kept
  when the rest is retired, is an item (and belongs into a kit). A piece that is only replaced in its place is a part,
  such as the sling of a belay device. If this changes later, a part can become an item (§6.4). A part never gets a
  condition, checks, a history or an owner of its own. Otherwise it would become a second, incomplete kind of item.
- A part can have a tag ID and a serial number of its own, for example the carabiner that stays with a belay device. The
  search finds the item by them, and the warning about a tag that is used twice looks at them as well. They have to be
  in the first release, because fields of `GearPart` are hard to add later (see below).
- Simple mixed gear, such as a quickdraw, does not need parts: the item's own lifetime is enough, and the questions of
  its category already cover the sling and both carabiners.
- Replacing a part means entering what is known about the new one: dates, tag and serial number. The item keeps its
  tag and its history. The condition does not change by itself: after a repair a new check decides, as for any other
  item.
- `parts` is one field of the item (server: `JSONB`, client: JSON column), so the last change of the list wins as a
  whole (§6.2).
- Parts follow the same validation as the item: valid ids that are unique within the item, no dates in the future,
  lifetime within `MAX_DAYS`, limited text lengths, and at most 10 parts. The server also refuses a part whose
  material does not exist, because the database cannot check a reference inside JSON. It checks the form of the id
  before looking it up, so that a malformed id is `REJECTED` and does not fail the whole push.
- A check of the item also asks about its parts (confirmed 2027-01-01): first the questions for the item's category,
  then those for the category of each part, under the part's name. So checking a belay device also asks about its
  sling and its carabiner. It stays one check with one outcome: a failing answer for any part suggests FAIL for the
  whole item. The answer stores the part's id and name, so old checks stay readable after a part was renamed or
  removed. "Mark as checked" stays available and asks nothing.
- Fields of `GearPart` cannot be extended freely later: an older app that edits the list would delete a field it does
  not know. A new field there needs a higher `minClientVersion`.

### 4.4 Rules (pure functions in the slice contracts, fully unit-tested)

`CheckRules` and `TagIds` belong to `contract.inventory`; `InspectionRules` to
`contract.inspections` (it takes `Material` from `contract.gearconfig` as a parameter, no
slice-internal import).

For an item with parts, `CheckRules` treats the item itself and each part as one *component* (material, manufacture date,
first use date, own lifetime):

- **Retire-by:** the earliest date of all components. The result also names the component, so that the app can say
  "Sling: replace by …". The status is computed from this date as before; there is no new `DerivedStatus`.
- **Next check:** counted from the item's last check as before. The item's own interval wins if it is set, otherwise the
  shortest interval of all component materials counts. For worn gear the rule below is applied per material, and the
  shortest result counts.
- **Missing data:** if a rule of any component cannot be evaluated, or this device does not know its material. The dates
  that follow from the other components are then shown as "at the latest", never as certain.

```kotlin
object CheckRules {
  // materials: those of the item and of its parts, others do not matter
  fun nextCheckDate(item: GearItem, materials: List<Material>): LocalDate? {
    if (item.condition == RETIRED) return null
    val base = item.lastInspectionDate ?: item.firstUseDate ?: item.purchaseDate ?: return null
    val interval = the shortest of all materials: when (item.condition) {
      WORN -> the shortest of: material.wornCheckIntervalDays, half of the item's override, the regular interval;
              half of material.checkIntervalDays if neither of the first two is set    // wear never lengthens an interval
      else -> item.checkIntervalDaysOverride ?: material.checkIntervalDays
    }
    return base.plus(interval, DAY)
  }
  fun components(item, materials): List<ItemComponent>   // the item itself, then its parts: part (null for the item), material,
                                                         // retireBy, isMissingData
    // retireBy = listOfNotNull(
    //   (component.maxLifetimeFromManufactureDaysOverride ?: material.maxLifetimeFromManufactureDays)?.let { d -> component.manufactureDate?.plus(d, DAY) },
    //   material.maxLifetimeFromFirstUseDays?.let { d -> component.firstUseDate?.plus(d, DAY) }
    // ).minOrNull()
  fun firstToRetire(components): ItemComponent?          // the earliest retireBy, and the component it belongs to
  fun status(item, materials, today, dueSoonWindowDays): DerivedStatus   // precedence: RETIRED > DO_NOT_USE(DAMAGED) > RETIRE_DUE > CHECK_OVERDUE > RETIRE_DUE_SOON > CHECK_DUE_SOON > MISSING_DATA > OK
  fun missingData(item, materials): Boolean  // a rule cannot be evaluated: no base date for the next check, or the lifetime is limited but
                                             // manufactureDate is missing, or it counts from the first use and a used item has no
                                             // firstUseDate, or a material or the condition is unknown. Shown as a marker next to the status, never hidden by it
}
object InspectionRules {
  fun isFailing(question, answer): Boolean                         // stored with the answer as `failed` (YES_NO: value == failAnswer; CHOICE: the chosen text belongs to a choice that fails)
  fun outcomeFromAnswers(answers): InspectionOutcome              // any failed answer → FAIL, else PASS (user can override to PASS_WITH_WEAR / RETIRE)
  fun conditionAfter(outcome, previous, used): Condition?             // PASS keeps the previous condition (WORN stays WORN, wear does not heal; NEW→GOOD once used; DAMAGED→GOOD after a repair), RETIRED stays RETIRED for every outcome, UNKNOWN → null (the user has to choose), PASS_WITH_WEAR→WORN, FAIL→DAMAGED, RETIRE→RETIRED
  fun apply(item, inspection, others): GearItem                            // sets condition and retiredAt; only the newest inspection (by inspectedAt, then createdAt) decides, so a late offline check cannot replace a newer result. Also sets lastInspectionDate
}
object TagIds {
  fun normalise(raw: String): String                               // trim, uppercase, collapse inner whitespace
  val naturalOrder: Comparator<String>                             // A2 < A10 < B1
  fun sequence(first: String, count: Int): List<String>?           // Q09, Q10, …; null if there is no number to count
  fun candidatesFromOcr(lines: List<String>, known: Set<String>): List<String>   // exact + fuzzy (O/0, I/1, S/5) matches
}
```

### 4.5 Clubs (`contract.clubs`)

```kotlin
data class Club(id, owner: OwnerRef /* the club itself: (GROUP, id) */, name, createdAt, updatedAt, deletedAt?)
data class ClubMembership(id, owner: OwnerRef /* the member: (USER, userId) */, clubId, createdAt, updatedAt, deletedAt?)
```

- A club is an owner like a user. Its items, inspections, sessions and kits have `owner = (GROUP, clubId)` and
  follow the same rules. An inspection, a session and a kit always have the owner of their items.
- First version: every member can add, change, check and delete the club's gear. Only `gear-admin` creates and renames
  clubs and decides who belongs to them. Finer permissions come later (§11).
- Members can delete each other's checks, for example one recorded for the wrong item, but only the inspector can change a
  check. Otherwise a check could say something that the person named in it never recorded.
- Both records are read-only in the sync. They change through the admin routes (§5).
- An admin sees no club gear without being a member.
- Only people who have signed in once can become members, because the server learns about a user at the first request.
- The inspection already stores who made it (`inspectorId`). Showing the name to other members comes later.
- A membership that ends is soft-deleted, so its tombstone tells the member's devices. At most one live membership per
  user and club exists (partial unique index).

## 5. Server (`server`, Ktor 3.6, JVM 21)

Slice packages (`server.inventory`, `server.inspections`, `server.gearconfig`,
`server.account`, `server.clubs`, `server.export`) each contain their Exposed tables, Flyway migrations
(one running number and the slice, e.g. `V4__inventory_items.sql`), routes, request handlers and a
`SyncHandler` implementation. `server.core` provides what every slice needs and registers the
slices in `Application.module()`.

- **Auth:** bearer JWT validated against Keycloak JWKS (`ktor-server-auth-jwt` with
  `JwkProviderBuilder`, issuer/audience from env). `userId` is the internal id of the `users` row for this issuer and `sub`. Role `gear-admin` from
  `realm_access.roles`. First request upserts a `users` row (internal UUID `id`, issuer, `sub`, preferred_username, email) and creates the `UserSettings`. The internal id, not the Keycloak `sub`, is the owner id everywhere, so a rebuilt Keycloak database can be re-linked without touching inventory data.
  Accounts are invite-only: the admin creates each user in Keycloak, which mails a link to
  verify the address and set a password; self-registration is off. Users sign in with their
  password or with Google through Keycloak (§8.2). Both end in the same
  kind of Keycloak token, so the server has no Google-specific code. The server never trusts
  client-supplied owner fields: every write goes through `AccessPolicy` and a write with an owner the caller may not use is `REJECTED`.
  There is exactly **one** authentication path: `Authorization: Bearer <JWT>`. Android sends
  its own token; for browsers oauth2-proxy injects the session's access token into the same
  header (§8), so the server does not know or care which client type is calling. In
  production the server has a `ClusterIP` Service only and is reached through Traefik.
- **CSRF guard** (browser sessions are cookie-based at the proxy): every state-changing route
  (`POST/PUT/DELETE`) requires `Content-Type: application/json`; requests without it get 415
  before any handler runs. Together with the proxy's `SameSite=Lax` cookie this blocks
  cross-site form posts. No CORS allow-list in production (same origin only).
- **Persistence:** Postgres 18, Exposed DSL, Flyway migrations in `server/src/main/resources/db/migration`.
  Tables mirror §4 plus `users` (id, issuer, sub, username, e-mail), `user_settings` (the only place for timezone and locale), `sync_mutations` (idempotency). There is no change log: pull reads the entity tables by `server_seq`.
  Every syncable table has `server_seq BIGINT` from one global sequence, set on every insert/update/soft-delete.
  Every transaction that changes synchronised records (also in a migration) first takes one advisory lock (`pg_advisory_xact_lock`) and only then draws
  sequence values. Transactions therefore commit in sequence order, and a client that stores the highest
  `server_seq` it has seen can never skip a record that commits late. Write volume is tiny, so serialising
  writes costs nothing. `last_inspection_date` on items is set by the server from the newest non-deleted
  inspection and is never taken from a client. When the server accepts a new inspection, it also updates the item's
  condition and retirement with `InspectionRules.apply` in the same transaction. Clients send only the inspection and
  apply the rule locally for display.
- **Routes (`/api/v1`)**, DTOs in each slice's `contract` package; the sync endpoint lives in
  `server.core` and dispatches per entity to the slice's `SyncHandler`:
  - `GET  /me` → user + roles + `minClientVersion` (§6.2)
  - `POST /sync/push` `{ mutations: [ { mutationId, entity, op: CREATE|UPDATE|DELETE, recordId, payload /* UPDATE: changed fields only */, baseUpdatedAt? } ] }` → `{ results: [ { mutationId, result: APPLIED|ALREADY_APPLIED|OVERWROTE_NEWER|REJECTED, updatedAt?, reason?, current? /* only for REJECTED: the server's record or tombstone, so the client can undo its change */ } ] }`, at most 500 mutations
  - `GET  /sync/pull?since=<seq>&limit=500` → `{ changes: [ { entity, record | tombstone, serverSeq } ], next: <seq>, hasMore }` (own records + global config)
  - `GET  /sync/clubs/{id}/pull?since=…` → the same for the records of one club, without the global config; 403 for
    everybody who is not a member. A path of its own, because an older server would ignore a new parameter of the other one
  - Admin only: `GET /admin/users` (id and username), `GET /admin/clubs` (with the ids of the members) and
    `PUT /admin/clubs/{id}` `{ name, memberIds }`, which creates the club or changes it (the app chooses the id). 400 if the
    name is empty, longer than 100 characters or has spaces around it, or if a member does not exist. If two admins save
    the same club, the later one wins as a whole
  - Admin only: `PUT /admin/materials` `{ materials: [ … ] }` creates or changes these materials, all or none, and answers
    with them as they are stored. Several at once, because a new order changes more than one. 400 if one is not valid. 409 if
    another admin has changed one of them since this one has loaded it, so that an outdated copy never undoes a change
  - Admin only: `PUT /admin/questions` `{ questions: [ … ] }` does the same for checklist questions
  - Not built yet, and nothing needs it so far (§13): plain REST for non-sync clients and admin tooling: `GET/POST/PUT/DELETE /items`, `/kits`, `/inspections`, `/sessions`. The global configuration needs none: reading it is part of the pull, and admins change it as described above.
  - `GET /export` → JSON of all the user's own gear, without that of clubs (`GearExport` in `contract.export`, the same format as the export of the apps): items with their materials and inspections, kits, and sessions. Questions are not in it on their own, because every answer contains its question. `UserSettings` are left out, because the file is about the gear.
  - `DELETE /me` (not built yet) → account deletion: hard-deletes the user's records (with memberships), tombstones and `users` row. Club gear stays. The Keycloak account is removed by the admin.
  - `GET /healthz`, `GET /readyz`.
- Serves the `app/web` distribution from the directory in `WEB_ROOT` as static files under `/app/` (single container), with `/`
  redirecting to `/app/` until a landing page exists. CORS only needed for local dev.
- Config via env vars: `DATABASE_URL` (JDBC URL including the login), `OIDC_ISSUER`, `OIDC_AUDIENCE`, `PORT`, `LOG_LEVEL`, `WEB_ROOT` (directory of the built web app; without it only the API is served),
  plus the standard `OTEL_*` variables read by the agent.
- **Logging:** Kermit, same API as the clients. `server.core.logging` provides
  `Slf4jLogWriter : LogWriter` (~20 lines): `isLoggable(tag, severity)` delegates to
  `LoggerFactory.getLogger(tag).isXxxEnabled` so lazy message lambdas are skipped when Logback
  has the level off; `log()` maps Verbose→trace, Debug→debug, Info→info, Warn→warn,
  Error/Assert→error and passes the throwable. Each
  logger asks Logback for its level, because Kermit builds the message before it asks the writer.
  Logback alone decides levels. Tag = fully qualified class name
  (`Logger.withTag(this::class.qualifiedName!!)` via a small `logger()` helper) so per-package
  levels in Logback keep working. MDC set by Ktor is picked up unchanged because the writer
  logs on the calling coroutine's thread. Logback config
  in `server/src/main/resources/logback.xml` with a stdout appender using the logstash JSON
  encoder (one JSON line per event, MDC included; a `logback-dev.xml` with a plain pattern for
  local runs). Ktor `CallId` (taken from the client's `X-Request-Id` or generated, echoed as `X-Request-Id`) and
  `CallLogging` put `callId`, `userId` (internal id, never e-mail) into MDC; the OTel agent
  adds `trace_id`/`span_id` to MDC automatically. Levels: `INFO` for lifecycle and sync
  summaries, `DEBUG` for per-record sync detail (off in prod), `WARN` for `OVERWROTE_NEWER`
  and rejected mutations, `ERROR` only for failures that need a human. Never log payloads,
  item notes, tokens, e-mail addresses or usernames (for users who sign up with Google,
  Keycloak uses the e-mail address as `preferred_username`). This is enforced in review
  and structurally: the `SyncHandler` base class logs record ids and counts only, never payloads.
- **Telemetry:** the OpenTelemetry Java agent is baked into the image and enabled via
  `JAVA_TOOL_OPTIONS=-javaagent:/otel/opentelemetry-javaagent.jar`. Auto-instrumentation covers
  Ktor 3 server spans (route-templated names), JDBC/HikariCP, outgoing Ktor client calls
  (Keycloak JWKS), JVM runtime metrics, and the Logback appender bridge so every log record is
  exported over OTLP with its trace context. Do **not** also install `KtorServerTelemetry`
  (double spans). Custom instrumentation through `opentelemetry-api` (`GlobalOpenTelemetry`)
  in `server.core`: spans `sync.push`/`sync.pull` with attributes `mutation.count`,
  `entity`, `result`; counters `gear_sync_mutations_total{entity,result}`,
  `gear_sync_pull_records_total{entity}`; histogram `gear_sync_push_batch_size`; gauge
  `gear_users_active` (users who synced in the last 24 h, updated by a periodic job).
  Metric and span names are constants in `server.core.telemetry` so dashboards do not drift.
- **Coroutines and the agent:** the agent's `kotlinx-coroutines` instrumentation restores the
  OpenTelemetry context when a coroutine resumes, so request handlers, Exposed's
  `newSuspendedTransaction` (dispatcher switch to IO) and outgoing Ktor client calls nest
  correctly under the server span with no code. Two rules keep it that way:
  1. Manual spans in suspend code never use `Span.makeCurrent()` (thread-bound `Scope`, lost
     or leaked across suspension). `server.core.telemetry` provides
     `suspend fun <T> traced(name, attrs, block)` that starts the span and runs `block` inside
     `withContext(Context.current().with(span).asContextElement())` from
     `opentelemetry-extension-kotlin`, records exceptions, sets status and ends the span.
     All custom spans (`sync.push`, `sync.pull`, per-entity handler spans) go through it.
  2. Coroutines launched from application scopes (startup jobs, the periodic
     `gear_users_active` refresh) have no ambient context; they start an explicit root span
     via the same helper so they are traced and their logs carry a `trace_id`.
  detekt custom rule or review check: `makeCurrent()` is forbidden outside
  `server.core.telemetry`.
  Health probes are excluded from tracing (`OTEL_INSTRUMENTATION_HTTP_SERVER_...` exclude or
  sampler rule) to keep Tempo clean.

## 6. Clients (`client`, `app/android`, `app/web`)

### 6.1 Local database (Room 3)

Each slice declares its own Room entities and DAOs in its `client.<slice>` package (§4 tables
1:1). `client.shell` owns `AppDatabase` (`@Database` listing every slice's entities); `client.core` owns the
`sync_state(cursor, appVersion, syncedAt)`, `club_sync_state(clubId, cursor, appVersion, isComplete)`, `outbox(position, mutationId, entity, op, recordId, payloadJson, baseUpdatedAt, createdAt)` and dead-letter tables, drivers (`BundledSQLiteDriver` on Android/JVM, `WebWorkerSQLiteDriver` with
an in-memory database on wasmJs), schema export and migrations (one schema, versioned centrally; each migration
names the slice it serves). Migrations are tested with `MigrationTestHelper` (JVM). DAOs expose
`Flow` for lists and `suspend` for writes. Derived status is computed by the contract rules
at read time (never stored), and so is `lastInspectionDate`, from the local inspections. Deleted records are removed
locally; only the server keeps tombstones.

**Web is online only.** The browser keeps no data. The wasmJs database is in memory, a full pull
fills it at every start, and writes go through the same outbox and are pushed at once. Without a
connection or a session the web app shows a banner and blocks edits instead of queueing them.
There is no OPFS file, no service worker and no offline shell, so two open tabs, data left behind
on a shared PC and unsynced edits lost to storage eviction cannot occur. The first web build in M0
proves that the worker driver opens an in-memory database.

### 6.2 Repositories and sync engine

- Each slice has a repository per kind of record (`InventoryRepository`, `KitRepository`, `InspectionRepository`,
  `SessionRepository`, `UserSettingsRepository`) that writes locally first, enqueues an outbox mutation and returns
  immediately (UI is always optimistic). Only `GearConfigRepository` saves on the server first (§6.4). Repositories are slice-private; other slices use the
  slice's `api` sub-package (query interfaces, and a write only where two slices change something in one transaction:
  `Inventory.applyInspection`).
- Each slice contributes a `SyncHandler` (entity name, serializer, upsert/tombstone into its
  DAO) to the registry in `client.core`; the `SyncEngine` knows no slice by name.
- `SyncEngine.sync()`: (1) push outbox in order, remove applied, keep failed with backoff;
  (2) pull since cursor, upsert/tombstone locally, advance cursor; (3) the same for every club the user belongs to,
  each with its own cursor, and remove the records of clubs the user has left (§7). Runs on app start, on
  network regain, debounced 5 s after a local write, when the app comes to the front or leaves it, and on pull-to-refresh or
  "Synchronise now". Single-flight. Reports `SyncStatus` (idle / syncing / offline / error) to the UI.
- Conflict rule: last write wins **per field**, by arrival on the server. An `UPDATE` mutation
  carries only the fields the user changed, so a stale device cannot revert fields it did not
  touch (for example an inspection result recorded on another device), and an older app version
  cannot wipe fields it does not know. If the server record's `updatedAt` is newer than the
  mutation's `baseUpdatedAt`, the server still applies the changed fields but answers
  `OVERWROTE_NEWER`; earlier mutations of the same push do not count, and after every push the client sets
  `baseUpdatedAt` of its remaining mutations to the returned `updatedAt`, so a user's own edits never conflict; the client logs it and shows a non-blocking notice. Accepted for clubs as well: two
  members who change the same field at the same time are rare, and the notice names the case. A kit's item list is one
  field, so the later change of the same kit wins there.
- Mutation results: `APPLIED`, `ALREADY_APPLIED` and `OVERWROTE_NEWER` remove the mutation from
  the outbox. A network or 5xx error keeps it for a retry with backoff. `REJECTED` is final, and a retry
  gets the same answer (only `UNKNOWN_ENTITY`, a server older than the app, keeps the mutation in the outbox): the
  mutation moves to a dead-letter table, the local record is restored from the server, mutations
  for other records continue, and the user sees what was rejected and why.
- A pull never overwrites fields of a record that still has pending outbox mutations: pulled
  values are applied underneath and the pending change stays on top until it is pushed.
- Version skew: clients ignore unknown JSON fields and decode unknown enum values to `UNKNOWN`. An update does not
  send it, because it has only changed fields, and shared validation refuses it in new records. After an app update the client pulls everything again. `GET /me` returns `minClientVersion` (an Android `versionCode`); an older app shows "update
  required" and stops syncing instead of failing.

### 6.3 Auth session (`client.account`)

`AuthSession` (an interface with one implementation per platform) exposes
`state: StateFlow<Starting | SignedOut(problem) | SignedIn(user, sessionExpired)>`, `login()`, `logout()` and is published through `client.account.api`. Every
other slice and `client.core` only see this interface.

- **Android actual:** `kotlin-multiplatform-oidc`, Auth Code + PKCE with discovery against
  Keycloak client `gear-app`, custom-scheme redirect `climbinggear://auth`, tokens in
  the library's token store or DataStore encrypted with a Keystore key (`EncryptedSharedPreferences` is
  deprecated); the Ktor client adds the token and refreshes it once on 401. A refresh that fails
  for lack of network never signs the user out; only an `invalid_grant` answer does, and local data stays.
  Google login needs no app code or Google SDK: the button is on Keycloak's login page, which
  opens in a Custom Tab. Google rejects logins from an embedded WebView, and the library falls
  back to one when no Custom Tabs browser is installed; password login is the way in there.
- **Web actual (proxy-enforced):** no OIDC code and no tokens in the browser. The whole site
  is behind oauth2-proxy, so if the app is running the user is signed in. The app calls
  `GET /api/v1/me` at the start and before every sync, because another user may sign in from another tab; `login()` navigates to `/oauth2/start?rd=<current url>`; `logout()`
  navigates to `/oauth2/sign_out?rd=<keycloak end-session url>`. The Ktor client sends no
  auth header; the browser attaches the proxy's session cookie automatically (same origin).
  A 401 from `/api/*` (expired session, proxy returns 401 for API routes instead of redirecting)
  sets `sessionExpired`; the UI shows a "session expired, sign in again" banner and
  blocks edits until the user has signed in again (the web app is online only, §6.1).

### 6.4 UI (Compose Multiplatform, per slice)

Architecture: screen `ViewModel` (androidx lifecycle multiplatform) with `StateFlow<UiState>`
+ one-shot events; Koin for DI (one Koin module per slice, aggregated in `client.core`);
Navigation 3 with type-safe routes: each slice exposes its route objects in `api` as a sealed interface
`<Slice>Routes : NavKey`, which the app shell registers in `allRoutes`, and an `EntryProviderScope<NavKey>.<slice>Pages()`
extension that the app shell calls. The open pages are a plain list in `client.core.navigation.Navigator`, which also keeps
the state of main pages that the user has left. `Addresses` translates routes into web addresses, and `BrowserHistory` (web only)
connects the list with the address bar and the history of the browser until Navigation 3 can do that;
every route has a stable deep link (`https://gear.floribe2000.com/app/items/<id>`,
`/app/dashboard?status=CHECK_OVERDUE`, Android intent filter for the same paths plus
`climbinggear://…`) so future notifications and shared links can open a screen directly. Today the web app has addresses for its screens, as
`/app/#item/<id>`, and the reminders on Android use `climbinggear://item/<id>` and
`climbinggear://dashboard?status=CHECK_OVERDUE&club=<id>` (both parameters are optional). They are only sent to the app
itself. An intent filter for links from elsewhere is still missing: the login library already listens to every
`climbinggear://` address, so its filter has to be limited to `climbinggear://auth` first.

The main pages (dashboard, items, kits and checks) are entries of a navigation bar at the bottom, or at the side if the window is
at least 600 dp wide. It is only shown on these pages. Changing between them keeps their filters and their position.
Going back from any of them leads to the dashboard, the start page, and closes the other page. Only the back button of a browser leads to whatever was shown before.
Loading the web app again keeps all open pages, but never those of another user. An address that is typed in opens above the
open page, because that can be an editor with unsaved changes.

If the window is at least 840 dp wide, which includes many phones in landscape, a touched item, kit or session appears next to the
list of the main page (`ListWithDetails` in `client.core`). Otherwise it opens its own page, and it moves there if the
window becomes narrower. Editors, a new copy and the items of a kit always have their own page. The address in the browser
only changes with the page, so it does not name an item that is shown next to a list. This is plain Compose instead of the
adaptive library of Material 3, because two panes need little code and the library brings a navigation of its own.

Screens (v1), grouped by owning slice:

1. **Login / account** (`account`) – Keycloak login (password or Google, chosen on Keycloak's page), sync status, logout; the export
   section comes from the `export` slice. The export is a file with all gear of the chosen inventory (item 11) on the device, including changes that are not
   synchronised yet: Android opens the share sheet, a browser downloads it. It is offered after the first synchronisation,
   because before that it could be incomplete.
2. **Items list** (`inventory`) – search (tag ID, brand, model, name, and the serial number for words of 4 or more characters, also the tags and serial numbers of parts), filter by category /
   kit / status, sort by natural tag order or next-check date; group toggle "by model".
   Status chip per row.
3. **Item detail** (`inventory`) – all fields, computed next check / retire-by, kits;
   inspection history is a composable provided by `inspections.api` and embedded here.
4. **Item editor** (`inventory`) – create/edit; **bulk create**: same model, N items, start
   tag ID + number of items, counted up by one (`A12`…`A23`), up to 100 at once, with a warning (not an error) for IDs that exist
   already.
   **Serial number**: an optional text next to the tag ID. It belongs to one piece, so the field is hidden while several
   items are created. From M6 on, a button next to it reads the number from the manufacturer's code (Android).
   **Copy** (from the item detail): a new item with the general properties of an existing one (category, material,
   brand, model, name, attributes and the item's own check interval and lifetime). An archived material has to be
   replaced. Everything that belongs to the single piece starts as for any new item: tag ID, serial number, dates, condition,
   retirement and notes. Inspections are not copied. A copy belongs to the same inventory as the original (§4.5).
   **Parts** (M5b): an optional section to add, edit, reorder and remove parts. A new part starts with the item's dates
   filled in, visibly, so the user can correct them. If the item has a limited lifetime (from its material or its own),
   the section also offers "Turn the current entry into a part", because an entry made before parts existed usually
   describes its fastest-ageing part. This creates a part with the item's material, dates and lifetime, lets the user
   name it, and asks for the material, manufacture date and lifetime of the main body. Bulk create gives every new item
   the same parts, but without their tags and serial numbers, which are hidden meanwhile. Copy takes over the parts
   without their tags, serial numbers, dates and notes.
   The item detail lists the parts with their retire-by dates and offers "Replace part", which asks for the new dates and
   the serial number, and shows the tag and the notes, because they may only be true for the old part. The new part gets
   an id of its own.
   "Make it its own item" opens the editor for a new item with everything that is known about the part, and asks for a
   tag. It starts with the condition and the check interval of the whole item, or as damaged if that is retired, until
   a check says otherwise. Earlier checks and kits stay with the item it belonged to, and the editor says so. Without a
   check, the next one counts from the first use, as for any other new item. Saving adds the item and removes the part,
   on the device in one step. The server gets two changes, the new item first. If another device changes the list of
   parts at the same time, the later list wins, so the part can come back and has to be removed again.
5. **Kits** (`inventory`) – list, editor (multi-select items, with search and "select all shown"), kit detail. List and
   detail show the most urgent status of the items. Retired items only count if there are no others, and can only be added
   while they are not retired. Changes that
   arrive from another device while the editor is open are kept. If two devices change the items without having
   synchronised in between, the later list wins (§6.2).
6. **Inspection session** (`inspections`, main page "Checks") – the page lists the sessions of the chosen inventory,
   those that can be continued first. Starting one: title, notes, and the items, found by search, kit, category or
   "check due" (overdue, due soon, or not known for sure because of a missing date or material). Retired items are not
   offered, nor are those with a condition that only a newer app knows.
   Then item by item, identical ones after each other: category questions, outcome (auto from answers, editable),
   resulting condition, notes. As long as nothing has been entered, an item can be skipped. It comes again at the end.
   "Use the answers of A1" takes over what was chosen for the last item of the same model, but no numbers and texts,
   because they belong to one item only. It is only offered if both items have the same parts by name and category.
   The questions about a part follow those about the item, under its name. What the item did not have when the
   question was asked last, such as a loop, is selected again (`remembered` in §4.2). A note says so, and the user can
   change it. Then the new answer counts for the next check. "Use the answers of A1" does not replace it.
   The session shows its progress, can be left and continued at any time and on another device, finished with items left
   over, and opened again. Deleting it keeps the inspections.
   A single item can be checked with its questions from its detail page as well, without a session; "Mark as checked"
   stays the quick way. Reads items via `inventory.api`, questions via `gearconfig.api`.
   - A check in the history of an item opens a page with its questions and answers, as they were worded on that day, and the
     session it belongs to. It can be removed there. The session shows how many items passed and failed, and a checked item
     in it opens the same page.
   - The condition follows from the outcome. Only an item that passes leaves a choice (new, good or worn).
   - As soon as another answer speaks against the item, a chosen outcome that lets the item pass is dropped, so that a
     serious finding cannot be overlooked. A worse outcome than the suggested one always stays.
   - Before saving, the app asks if yes/no or choice questions are unanswered, if there are no questions, if the item passes
     although an answer speaks against it, and if it was damaged before. Numbers and texts are optional. A forgotten question
     is stored without a value, and the history shows it.
   - Before the questions have arrived for the first time, nothing can be checked with them, because no questions would look
     like no problems.
   - What was entered for one item survives Android ending the app, but is only saved and synchronised with its check.
7. **Due dashboard** (`dashboard`, home) – counts + lists, the most urgent first: do not use, too old, check overdue,
   replace soon, check soon (both within the due-soon window of the user), date missing. An item is in the list of its most urgent need (§4.4),
   and in the last one as well if a date is missing. Choosing a count shows
   only these items, otherwise every list starts with five of them. If all lists are empty, the dashboard names the next check. It never
   says that everything is fine before all gear has arrived.
   Pure consumer of `inventory.api`, whose items already contain the date of their last inspection.
8. **Scan** (`scanning`, Android only) – camera preview, OCR, candidate IDs matched against
   known tags (from `inventory.api`), tap to open item; falls back to typed search. Data Matrix and QR codes of the
   manufacturer are matched against the serial numbers in the same way (§11, M6).
9. **Admin** (`gearconfig`, opened by admins from the account page) – add, edit, reorder and archive materials, and the
   same for the questions of a category. Nothing can be deleted, because items refer to materials, but something archived can be
   used again later. The pages show what is synchronised. Saving needs a connection: a change affects everybody, so it does
   not wait in the outbox. If saving fails, the editor keeps what was entered.
10. **Settings** (`account`) – a section of the account page. The due-soon window is one of 7, 14, 30, 60 or 90 days, is
    saved immediately and applies to all statuses in the app, also to those of clubs. `timezone` and `locale` are synced
    as well, but not shown: the app follows the device, and only messages of the server will need them (§11, R2). They
    get their fields together with these messages. Until then every user has `UTC` and `en`, so the app can then replace
    these with the values of the device. The server accepts 0 to 365 days, so that the choices can change. The only
    option for a single device is the switch for reminders, which only the Android app shows (§11, M5a). The account page also names the version of the app.
11. **Clubs** (`clubs`) – the title of the main pages becomes a menu ("My gear", then the clubs) as soon as the user
    belongs to a club. The choice applies to all screens with gear (dashboard, list, kits, checks, export);
    everything below works the same in either inventory. Search, filters and position start anew after switching.
    The app starts with the user's own gear, but Android restores the choice if it had only stopped the app in the
    background. The editor names the club that a new
    item will belong to, and duplicate tag IDs are only looked for within the same inventory. Admins get a page to
    create and rename clubs and to choose members; it needs a connection.

i18n: `composeResources/values/strings.xml` (EN) + `values-de/strings.xml` in `client`,
keys prefixed by slice (`inventory_…`, `inspections_…`); enum display names via string
resources; dates via `kotlinx-datetime` + platform formatter.

### 6.5 Client logging and request correlation

- Kermit: one `Logger.withTag("<slice>")` per slice;
  Logcat writer on Android, console writer on wasmJs. Release builds set min severity `Warn`;
  debug builds `Debug`. Same PII rule as the server: log ids and counts, never notes,
  e-mail addresses or tokens.
- The shared `HttpClient` adds a W3C `traceparent` header with a fresh random trace id and
  a client-generated `X-Request-Id` to every call. The server's spans join that trace id, so
  a phone-side sync attempt can be found in Tempo by the id shown in the app's sync status
  screen ("last sync id"). No OpenTelemetry SDK ships in the clients in v1; if error
  reporting is wanted later, add Sentry's KMP SDK for Android behind the same `Logger`.

### 6.6 Platform apps

- `app/android`: `MainActivity` hosting `App()`, OIDC redirect activity, min SDK 26, target
  SDK 37, compile SDK 37.1. The `TagScanner` Android actual (CameraX `ImageAnalysis` + ML Kit `TextRecognition`,
  Latin, and `BarcodeScanning` for the manufacturer's codes, both on-device, CAMERA permission flow) lives in `client.scanning`'s `androidMain`, not in
  the app module.
- `app/web`: wasmJs `main()` → `ComposeViewport`, `index.html` with loading indicator. No
  service worker in v1, because the web app is online only (§6.1). Web Push reminders later add
  a small hand-written worker with `push`/`notificationclick` handlers only. Optionally also a Kotlin/JS fallback build
  for old browsers (decide after first web build).

## 7. Sync data contract (summary)

- Syncable entities: `GearItem`, `Kit`, `InspectionSession`, `Inspection` (answers
  embedded as JSON), `UserSettings` (clients only update them), and read-only `Material`, `ChecklistQuestion`,
  `Club`, `ClubMembership`.
- Record envelope fields: `id`, `owner` (`ownerType` + `ownerId`; absent for global config),
  `updatedAt` (server clock), `deletedAt?`, `serverSeq`.
- Client cursor = highest `serverSeq` seen. This is only safe because writes are serialised by the advisory lock (§5). Pull returns records with `serverSeq > cursor`
  where `owner = user OR owner IS NULL`, ordered by `serverSeq`, paginated.
- Every club is a stream of its own (`/sync/clubs/{id}/pull`) with its own cursor. An app that does not know clubs never
  asks for one, so it cannot mix club gear into the personal list.
- The user's `ClubMembership` records arrive in the personal stream. A new one makes the client pull that club from the
  start, so it gets the gear that was there before. As soon as there is no membership for a club any more, whether
  through a tombstone or a full pull, the client removes the club's records and cursor.
  Records with changes still in the outbox stay until the server has refused those changes. They then appear among
  the rejected changes, so nothing disappears silently. The app cannot name the item of such a change any more.
- A pull from the start removes only local records of the same stream. A rejected change makes the client pull all
  streams from the start.
- If the pull of one club fails, the others continue, and the sync reports the failure at the end. After a 403 the
  client first pulls the personal stream again: a member removed at this moment only loses the club, without an error.
- The name of a club comes with its own records. The app offers a club only after its first pull.
- Local Room tables are keyed the same way; a user who logs into a different account on the
  same device gets a separate database file (`gear-<userId>.db`) so replicas never mix.
- Mutation idempotency: `mutationId` (UUID) stored in `sync_mutations`; replays answer
  `ALREADY_APPLIED`.
- Deletes are soft everywhere; tombstones are kept (small data set, simplifies sync). The one
  hard delete is account deletion (`DELETE /me`), which removes all rows of that user.

## 8. Deployment (`deploy/`)

> Decided 2026-12-29: the Kubernetes files are written in the owner's own Flux repository. This
> repository provides the server image, the Keycloak realm file and `docs/deploy.md`, which also lists
> where the alpha differs from this section. `deploy/k8s` below describes what that other repository
> has to contain.

### 8.1 Request path (identical in prod and dev)

```
browser / Android
  → Cloudflare edge (TLS, bot + DDoS protection) [prod only]
  → Cloudflare Tunnel (opened outbound by cloudflared in the cluster)   [prod only]
  → Traefik, plain HTTP inside the cluster       [prod]   /   Traefik on localhost   [dev]
  → Traefik router gear.floribe2000.com
      middleware forwardAuth → oauth2-proxy / (static upstream that answers 202)
        - session cookie valid   → 202, response header Authorization: Bearer <access token>
        - Android bearer token   → 202 (skip_jwt_bearer_tokens), header passed through
        - no session, path /api/ → 401 (api_routes)
        - no session, other path → 302 to Keycloak login
      Traefik copies Authorization (authResponseHeaders) to the upstream
  → server (Ktor) validates the JWT — the only auth path it knows
```

`/oauth2/*` is routed by Traefik straight to oauth2-proxy (no middleware).
`/.well-known/assetlinks.json` is served without the middleware too: Android App Links only verify
when Google can read it without a login. It lists the fingerprints of the Play signing key and of
the upload key that signs the GitHub APK. Keycloak has its own router `auth.floribe2000.com`
without middleware, limited to the paths `/realms/gear/` and `/resources/`; the admin console and
the `master` realm are not reachable from the internet (admin access, §8.3). In production the tunnel is the only way
in from the internet; there is no direct path to Traefik or to any host.

### 8.2 Components

- **Keycloak 26** (plain `start`, because `start --optimized` needs a custom-built image; realm
  import from a ConfigMap/`realm-export.json`): realm `gear`, self-registration **off**
  (invite-only: the admin creates users and Keycloak mails a link to verify the address and set
  a password), SMTP configured from the first deployment, brute-force detection on, SSO session
  idle and max set to 30 days (Keycloak's defaults of 30 minutes and 10 hours would make the
  Android app ask for a login at almost every start), role `gear-admin`, two clients:
  - `gear-app` – public, PKCE, redirect URI `climbinggear://auth` (Android);
  - `gear-web` – confidential (secret from a k8s Secret / `.env`), redirect URI
    `https://gear.floribe2000.com/oauth2/callback` (dev: `http://gear.localhost/oauth2/callback`),
    used only by oauth2-proxy.
  - Google login: identity provider `google`, off by default, see below.
  - Audience mapper so access tokens carry `aud: gear-api`, validated by the server for both clients.
  - `KC_PROXY_HEADERS=xforwarded`, hostname `auth.floribe2000.com`; Keycloak sits behind
    Cloudflare + Traefik and never terminates TLS itself.
- **Google login (optional, inside Keycloak)**: Keycloak's built-in `google` identity provider in
  realm `gear` adds a Google button to the login page, next to password login.
  - Realm export: `enabled`, `clientId` and `clientSecret` are the placeholders
    `${GOOGLE_IDP_ENABLED:false}`, `${GOOGLE_CLIENT_ID:}` and `${GOOGLE_CLIENT_SECRET:}`, so no
    credentials are committed. Default scopes (`openid profile email`), `storeToken=false`.
    Keycloak skips the import when the realm already exists, so later changes to these
    values are made in the admin console.
  - Google side: one OAuth client of type *Web application* per environment, redirect URI
    `https://<keycloak host>/realms/gear/broker/google/endpoint`. Consent screen: user type
    *External*, publishing status *In production*. These basic scopes need no Google app
    verification; Google shows the domain instead of the app name until the optional brand
    verification is done.
  - Accounts: Google never creates an account, because accounts are invite-only. The realm uses a
    copy of the `first broker login` flow in which *Create User If Unique* is replaced by *Detect
    Existing Broker User*, so a Google account whose address matches no existing user is refused.
    Not tested yet: prove it on staging before Google is switched on.
    `trustEmail=true`, because Google reports whether the address is verified. If the
    address already belongs to a Keycloak account, the default `first broker login` flow asks the
    user to prove ownership of that account (e-mail link, or its password without SMTP) before
    linking. Never use the auto-link authenticator. SMTP and verified addresses are there from the
    first deployment (see above).
  - Dev and CI: Google only accepts redirect hosts with a public top-level domain (or plain
    `localhost`), so `auth.localhost` cannot complete a real Google login. It stays off in dev, CI
    checks the button and the redirect with dummy credentials, and real logins are tested on
    staging.
  - Keycloak needs outbound HTTPS to `accounts.google.com` and `*.googleapis.com`. If Google is
    unavailable, password login still works, but only for users who have set a password.
- **oauth2-proxy 7.x**: provider `keycloak-oidc`, client `gear-web`, `reverse_proxy=true`,
  `cookie_secure=true`, `cookie_samesite=lax`, `cookie_domains=gear.floribe2000.com`,
  `session_store_type=redis` with `redis_connection_url=redis://valkey:6379` (oauth2-proxy speaks the Redis protocol; Valkey is a drop-in), `upstreams=static://202`, header injection that builds `Authorization: Bearer` from the **`access_token`** claim (not `set_authorization_header`: it sends the ID token, which has the wrong audience and no roles), `skip_jwt_bearer_tokens=true`
  with `extra_jwt_issuers=<keycloak issuer>=gear-api`, `api_routes=^/api/`,
  `skip_auth_routes=^/healthz$`, `cookie_refresh` shorter than the access-token lifetime
  (transparent refresh), `whitelist_domains` limited to the app host and the Keycloak host (for the redirect after signing out). oauth2-proxy refuses users whose `email_verified`
  claim is false, so every account needs a verified address (the invite mail provides it). Dev and CI
  use a Mailpit container as SMTP server and never set `insecure_oidc_allow_unverified_email`.
- **Valkey 9** for oauth2-proxy sessions (no persistence; a restart only signs web users out). Chosen over Redis for its BSD-3 license; wire-compatible, so the oauth2-proxy config is unchanged except the hostname.
- **Postgres** via **CloudNativePG**: one `Cluster` for the app (`gear`), one for Keycloak, each
  with a `ScheduledBackup` through the Barman Cloud plugin to the owner's existing S3-compatible
  storage, which must sit on hardware separate from the cluster. CloudNativePG cannot back up to a
  plain PVC. Endpoint and credentials come from a Secret and are never committed.
  Dev: plain `postgres:18` container.
- **server**: Deployment with 1–2 replicas (stateless), readiness `/readyz`, liveness `/healthz`,
  resources set, non-root image. Connection secret produced by CNPG.
- **Traefik**: k3s' bundled Traefik v3. Resources: `IngressRoute` (or `Ingress` + annotations)
  for `gear.floribe2000.com` with the `forwardAuth` `Middleware`
  (`address: http://oauth2-proxy:4180/`, `trustForwardHeader: true`,
  `authResponseHeaders: [Authorization]`), a second router for `/oauth2` to oauth2-proxy without
  middleware, and one for `auth.floribe2000.com` to Keycloak that matches only `/realms/gear/` and `/resources/`.
  The forwardAuth address is oauth2-proxy's root, not `/oauth2/auth`: that endpoint only answers 202
  or 401 and never redirects a browser to the login.
- **Cloudflare**: `cloudflared` runs in the cluster (existing). The tunnel routes the app and
  Keycloak hostnames (prod and staging) to Traefik's in-cluster Service and to nothing else;
  Traefik does all further routing. Network rules are in §8.3.

### 8.3 Network exposure: tunnel only

- **No public host IP:** the hosts accept no inbound connections from the internet. No port
  forwarding on the router, no public `LoadBalancer`/`NodePort`, and the firewall drops inbound
  traffic, including SSH and the Kubernetes API. `cloudflared` only dials out (port 7844,
  UDP for QUIC or TCP for HTTP/2), so egress on that port must be allowed.
- **DNS:** every public hostname is a proxied record pointing at the tunnel. No `A`/`AAAA`
  record, not even a DNS-only one, contains a host IP. This repository is public, so host IPs,
  tunnel IDs and tunnel credentials are never committed to it.
- **Traefik Service:** k3s publishes the bundled Traefik on ports 80/443 of every node by
  default. Change its Service to `ClusterIP` through a `HelmChartConfig`. If other workloads
  need Traefik on the LAN, it may stay a `LoadBalancer`, but reachable from the LAN only.
- **TLS:** ends at the Cloudflare edge, and the tunnel encrypts the way to `cloudflared`. The
  last hop to Traefik is plain HTTP inside the cluster, so no ACME/Let's Encrypt setup is
  needed. The Traefik entrypoint used by the tunnel must not redirect to HTTPS, that would loop.
- **Forwarded headers:** Traefik's `forwardedHeaders.trustedIPs` is limited to the cloudflared
  pod network. It keeps `X-Forwarded-Proto: https`, which oauth2-proxy and Keycloak need for
  correct redirects. Rate limits and logs take the client IP from `CF-Connecting-IP`, because
  clients can prepend their own entries to `X-Forwarded-For`.
- **Availability:** without the tunnel the app is unreachable from outside. Run two
  `cloudflared` replicas and alert when the tunnel has no healthy connection. Android keeps
  working offline and syncs once the tunnel is back.
- **Admin access** (SSH, `kubectl`, Grafana) is not routed through this tunnel; use the LAN or
  a VPN. GitOps pulls from GitHub, so deployments need no inbound access either.

### 8.4 Cloudflare consequences to configure (not code)

- **Cache rules:** bypass cache for `/api/*` and `/oauth2/*`; cache `*.wasm`
  aggressively (hashed filenames). `index.html`, the `*.js` files and `composeResources/` keep their names between
  builds, so they need a short TTL or revalidation, otherwise a deployment mixes old and new files.
- **Bot protection:** the Android app is a non-browser client and has no way around Cloudflare.
  Do not challenge requests to `/api/*` carrying an `Authorization: Bearer` header, nor
  Keycloak's discovery, token, JWKS, userinfo and logout endpoints, which the Android app,
  oauth2-proxy and the server call directly. Keep challenges for everything else. WAF custom
  rules cannot skip the free plan's Bot Fight Mode, so leave that off and use custom rules with
  managed challenges instead; Super Bot Fight Mode (Pro and up) can be skipped by rule.
- **Body size:** Cloudflare's 100 MB limit is irrelevant for JSON sync; matters only if
  attachments are added later (upload in chunks or direct-to-storage).
- **Timeouts:** Cloudflare cuts responses after 100 s; `/sync/pull` is paginated (500 records)
  so it never comes near that.
- **Websockets:** not used; nothing to enable.

### 8.5 Repository artefacts

- `deploy/k8s/base`: namespace, `server` Deployment + Service, `oauth2-proxy` Deployment +
  Service + ConfigMap, `valkey` Deployment + Service, `keycloak` Deployment + Service + realm
  ConfigMap, two CNPG `Cluster`s + `ScheduledBackup`s, Traefik `Middleware` + `IngressRoute`s,
  `ExternalSecret`/`SealedSecret` placeholders for: `gear-web` client secret, oauth2-proxy
  cookie secret, Keycloak admin password, SMTP, Google client ID and secret (optional). Secret tooling follows whatever the cluster
  already uses (decide in M2, one line in the ADR).
- `deploy/k8s/overlays/{staging,prod}`: hostnames, image tag, replica count, resource limits.
  Image tags: CI pins staging on the `deploy/staging` branch (`docs/CI.md` §3); prod is bumped by the promotion PR.
- `deploy/compose`: `docker-compose.yml` with `traefik` (same `forwardAuth` middleware via a
  file-provider config), `oauth2-proxy`, `valkey`, `keycloak` (`start-dev --import-realm`), `mailpit` (catches invite and verification mails),
  `postgres`, and optionally `server` (profile `full`; by default the server runs from Gradle
  on the host and Traefik targets `host.docker.internal`). Hostnames `gear.localhost` and
  `auth.localhost` resolve without `/etc/hosts` edits in the browser; inside the Compose network
  Traefik carries both names as network aliases, so oauth2-proxy and the server reach the same issuer URL. `.env.example` lists every variable.
- Bootstrap doc (`docs/deploy.md`): the admin creates users (invite-only) and grants the first one `gear-admin` in the
  Keycloak admin console; how to rotate the client secret; how to set up Google
  login (§8.2); restore from a CNPG backup; tunnel routes, DNS records and the exposure check from §12.

**Later: public landing page.** When needed, add a Traefik router for `/` and `/landing/*`
without the forwardAuth middleware serving a small static page from the server, and keep
`/app/*` plus `/api/*` behind it. The web app is served under `/app/` from the start so this is
a routing change, not a client change.

### 8.6 Observability pipeline

```
server (OTel Java agent) ──OTLP gRPC :4317──▶ otel-collector
                                                ├─ metrics → Prometheus/Mimir (existing; OTLP receiver or prometheusremotewrite exporter)
                                                ├─ traces  → Tempo   (new, monolithic, PVC or S3)
                                                └─ logs    → Loki    (new, monolithic, PVC or S3)
existing Grafana ◀── datasources: Prometheus/Mimir, Tempo, Loki (provisioned via ConfigMap)
```

- The server knows exactly one endpoint: `OTEL_EXPORTER_OTLP_ENDPOINT=http://otel-collector.<ns>:4317`,
  `OTEL_SERVICE_NAME=gear-server`, `OTEL_RESOURCE_ATTRIBUTES=deployment.environment=<staging|prod>,service.version=<image tag>`,
  `OTEL_LOGS_EXPORTER=otlp`, `OTEL_METRICS_EXPORTER=otlp`, `OTEL_TRACES_EXPORTER=otlp`,
  `OTEL_TRACES_SAMPLER=parentbased_always_on` everywhere: traffic is tiny, and the "last sync id"
  lookup needs every trace.
- Stdout still carries JSON logs (kubectl logs / docker logs stay useful); Loki receives the
  OTLP copy with trace context. If the cluster later gets Alloy log scraping, switch by
  setting `OTEL_LOGS_EXPORTER=none`; nothing else changes.
- `deploy/k8s/observability` is a **separate optional kustomization** (Collector, Tempo, Loki,
  Grafana datasource + dashboard ConfigMaps). The cluster owner can point the collector at
  existing Tempo/Loki instead by editing one ConfigMap. The app overlays never depend on it,
  only on the collector Service name.
- Grafana: provisioned datasources with trace-to-logs (Tempo → Loki by `trace_id`) and
  logs-to-trace links; one "Gear server" dashboard (request rate/latency/errors per route,
  sync push/pull counters, JVM memory/GC, DB pool) and one "Sync health" dashboard
  (`OVERWROTE_NEWER`/`REJECTED` rates, active users). Alert rules: 5xx ratio, p95 latency,
  Postgres pool saturation, no sync in 24 h from any client (staging only as a canary).
- Compose dev: profile `observability` adds `grafana/otel-lgtm` (Collector + Grafana + Tempo +
  Loki + Prometheus in one container, Grafana on `http://localhost:3000`); the server gets the
  same `OTEL_*` variables. Without the profile the agent is still loaded but
  `OTEL_SDK_DISABLED=true`, so dev runs have zero telemetry overhead.
- Cloudflare and Traefik are unaffected; the collector is cluster-internal only.

## 9. Testing strategy (part of every milestone)

| Layer | Tooling | What |
|---|---|---|
| `contract.<slice>` | Kotest `FunSpec` + `withData` tables + `kotest-property`, run on JVM + wasmJs | Table-driven tests for `CheckRules`, `InspectionRules`, `TagIds` (natural sort, normalisation, OCR candidate matching), attribute validation per category; property tests (normalise is idempotent, natural order is a total order, OCR fuzzing); DTO round-trips |
| `client.<slice>` | Kotest + Room on JVM (`BundledSQLiteDriver`, in-memory), kotlinx-coroutines-test, Turbine, Compose UI Test (v2) on the JVM target with fakes for other slices' `api` | Per slice: DAO queries, repository behaviour, sync handler upsert/tombstone, view models, screens (item editor validation, bulk-create ID generation, inspection wizard flow, admin gating) |
| `client.core` | same + Ktor `MockEngine`, real server in `testApplication`, `eventually` for async sync states | Migrations (`MigrationTestHelper` + exported schemas), outbox ordering, `SyncEngine` end-to-end with all registered handlers, EN/DE string completeness |
| Architecture | ArchUnit inside a Kotest spec (`jvmTest` in `contract`, `client`, `server`; common code is analysed through the JVM target) | Slice boundary rules from §3: no cross-slice imports except via `api`, core never imports a slice, contract/core are Compose- and Room-free |
| `server.<slice>` / `server.core` | Kotest + Ktor `testApplication`, Testcontainers Postgres via `kotest-extensions-testcontainers` (one container per test run), JWT test issuer (RSA key pair, in-test JWKS endpoint) | Per slice: routes, tables, sync handler. Core: auth/role gating, CSRF content-type guard (415), sync push/pull semantics (idempotency, tombstones, pagination, OVERWROTE_NEWER), cross-user isolation, Flyway migrations from empty DB |
| `deploy` | Compose-based integration job (Traefik + Keycloak + oauth2-proxy + Valkey + Postgres + server + otel-lgtm) run in CI on `main` and release tags; `kustomize build` + `kubeconform` for every overlay and the observability kustomization on each PR | Browser-style session through the forwardAuth middleware: login redirect, `/api/*` returns 401 without session, bearer token passes through, sign-out clears the session; after one authenticated `/sync/pull`, Tempo's API returns a trace for `gear-server` and Loki returns a log line carrying the same `trace_id`; manifests are valid |
| Logging/telemetry (server) | Kotest with an in-memory OTel SDK (`opentelemetry-sdk-testing`) and a Logback `ListAppender` | `Slf4jLogWriter` maps every Kermit severity to the right SLF4J level, honours `isXxxEnabled` (lambda not evaluated when off) and forwards throwables; sync handlers emit the documented spans/metrics with the right attributes; `traced` keeps a child span's parent across `delay()` and a `withContext(Dispatchers.IO)` switch (regression test for coroutine context loss); log lines for a request contain `callId` and `userId` but never e-mail, notes or payload; MDC is cleared after the call |
| `app/android` | Instrumented smoke test (app launches, list renders), reminders (job, notification, page that opens); scanner `candidatesFromOcr` is pure and tested in `contract.inventory` | |
| `client.shell` | Compose tests of the whole app, on the JVM | Flows across slices, `Navigator`, addresses of all pages, open pages after the end of the process, and the browser history (`wasmJsTest`) |
| `app/web` | wasmJs unit tests for the web `AuthSession` (401 → SignedOut, redirect URL building) live in `client.account`; manual smoke checklist in `docs/testing.md` (Compose canvas is not Playwright-friendly) | |
| CI | GitHub Actions, fully specified in `docs/CI.md`: `quick` profile (lint + all unit tests) on branch pushes, `full` profile (plus Android/web/server builds, Docker image, compose integration with Tempo/Loki checks, emulator tests when Android code changed) on PRs and `main`; `main` publishes `edge`, rolls staging via the overlay and uploads the signed AAB to the Play internal testing track via Gradle Play Publisher authenticated through GCP workload identity (OIDC, no key); `release.yml` on `v*` tags publishes versioned image + signed APK, uploads to Play internal, GitHub Release, rolls staging and opens the prod promotion PR; `nightly.yml` runs the slow suite and dependency audits | |

Definition of done per task: code + tests + docs/ADR if a decision was made + green CI.

**Kotest setup (write it once in M0, copy nowhere else):**

- The convention plugin `gear.kmp-library` applies `io.kotest` 6.x to every multiplatform module; per module:
  `commonTest`: `kotest-framework-engine`, `kotest-assertions-core`, `kotest-property`,
  `kotlinx-coroutines-test`; `jvmTest`: `kotest-runner-junit5`, plus `kotest-extensions-testcontainers`
  and `kotest-extensions-koin` where used. JVM tests run through JUnit Platform
  (`useJUnitPlatform()`), non-JVM targets through the Kotest engine (`wasmJsTest`). Android host tests are JVM tests
  too, so `androidHostTest` also needs `kotest-runner-junit5` and `useJUnitPlatform()`. `client`
  declares `binaries.executable()` for wasmJs, otherwise Compose refuses to run its browser tests.
- Spec style: `FunSpec` everywhere; one spec per production class or use case, named
  `<Subject>Spec`, sentence-style test names (`test("worn items get half the interval")`).
  Tables via `withData`, property tests via `checkAll`/`forAll` with a fixed seed in CI (JVM and Android; not available in the browser).
- No annotation-based configuration (does not work on Wasm). Project-wide config lives in a
  `ProjectConfig : AbstractProjectConfig` in `jvmTest` only (parallelism, timeouts, Testcontainers), added once a module needs one.
- Android instrumented tests (`androidTest` in `app/android`) use JUnit 4 + `createComposeRule`;
  everything else is Kotest.
- Fallback, only if the Wasm engine blocks a test: mark it `.config(enabledIf = { !isWasm })`
  and cover it on JVM; never switch a module back to kotlin-test piecemeal.

## 10. Conventions

- **Logging:** Kermit on every target; lazy messages (`log.i { "sync push applied" }`),
  never string-concatenated ids in eager calls. Server: fields go into MDC (`withMdc(...)`
  helper around handler blocks), tag = class name; client: tag = slice name. Levels as
  defined in §5; no PII, tokens or payloads.
- **Telemetry:** span and metric names are constants in `server.core.telemetry`; new
  metrics need a dashboard panel or alert in the same PR, otherwise they are not added.
- **Commits:** imperative mood, summary ≤ 72 chars (e.g. `Add next-check-date rule for worn items`).
  Body optional, only when it adds value, brief, separated from the summary by a blank line.
  One logical change per commit.
- **Branches:** `main` protected; feature branches `feature/<topic>`, fixes `fix/<topic>`, with names that say what the change is (also in cloud sessions); squash or
  rebase merge via PR with CI green.
- **Linting / formatting:** ktlint with the `ktlint_official` code style.
  - Gradle: `org.jlleitschuh.gradle.ktlint` plugin applied to every module; `ktlintCheck` is
    wired into `check` (so CI fails on violations), `ktlintFormat` for local fixes. Generated sources
    are excluded: Compose resource accessors and Kotest's KSP output for wasmJs violate the
    rules.
  - Single source of truth is the root `.editorconfig` (`ktlint_code_style = ktlint_official`,
    `max_line_length = 120`, indent 4,
    `ktlint_function_naming_ignore_when_annotated_with = Composable`, plus any rule toggles). ktlint reads this file and so
    does IntelliJ, which keeps IDE formatting and linter formatting from clashing.
  - IntelliJ: install the *ktlint* plugin in "distract free" mode (format on save with
    ktlint, IDE inspections for violations); do not enable Kotlin "official style" reformat
    actions that override `.editorconfig`. `.idea/codeStyles` is not committed.
  - Static analysis beyond formatting: detekt (Gradle plugin, `detekt` in `check`) with the
    `detekt-rules-ktlint-wrapper` rule set (formerly `detekt-formatting`) **left out** so
    ktlint stays the only formatter. No baseline file:
    the code starts without findings and stays that way.
  - Alternatives considered: ktfmt (opinionated, no `.editorconfig` alignment) and
    detekt's ktlint wrapper alone (lags ktlint releases). ktlint chosen.
- **Architecture:** Vertical Slice Architecture as described in §3. New behaviour goes into
  the slice that owns the data; if two slices need the same thing, the owner exposes it in
  its `api` sub-package, nothing is moved to core "to share it" unless it is genuinely
  cross-cutting (ids, ownership, sync envelope, HTTP, DB plumbing, theme). The ArchUnit spec
  is part of `check`; a PR that violates a boundary fails CI rather than being discussed.
- **Versioning:** semver tags `v0.x.y`; CHANGELOG.md kept by hand.
- **ADRs:** `docs/adr/NNNN-title.md` for stack, sync model, Room-vs-SQLDelight, auth
  (proxy-enforced web login), deployment (k3s + Traefik + Cloudflare), scanning.

## 11. Milestones

Each milestone is shippable and ends with green CI. Estimated sizes are relative (S/M/L).

### M0 – Repository bootstrap (S)
- `.gitignore`, `README.md`, ADR skeleton.
- Gradle version catalog; modules `core`, `contract`, `client`, `server`, `app/android`,
  `app/web` with targets per §3 (empty "hello" per platform); slice packages created empty
  with a `package-info`-style README line each.
- Root `.editorconfig`, ktlint + detekt Gradle plugins wired into `check` (see §10); Kotest
  plugin and dependencies per §9; ArchUnit boundary spec in place from day one (it passes
  trivially on empty packages).
- GitHub Actions per `docs/CI.md`: `_build.yml` (reusable), `ci.yml` with the `full` and `quick.yml` with the
  `quick` profile and the PR-duplicate gate, `nightly.yml`; `release.yml` can be added in M7 but its
  version plumbing (`-Pversion`, `versionCode` derivation + test) is set up now. Branch
  protection on `main` with the required checks listed there. `renovate.json`.
  CI jobs are phased in with the code they test (`docs/CI.md` §2), so the image, Compose, staging
  and Play jobs are not part of M0.
- Aggregate Gradle tasks `check` (= quick) and `fullCheck` (= full minus Docker) so local and
  CI use the same definition of green.
- Tests: one trivial `FunSpec` per module and target (JVM, wasmJs, Android unit) so the
  pipeline proves each Kotest runner works, plus one JUnit 4 instrumented smoke test.
- Web proof: the wasmJs hello opens Room on the in-memory worker driver and renders data
  from it, so the web storage path is proven before M3.

### M1 – Slice contracts (M)
- `core`: `OwnerRef`, `AccessPolicy`, sync envelope/mutation types, ids/dates.
- `contract.inventory`, `contract.inspections`, `contract.gearconfig`: enums, entities,
  `CheckRules`, `InspectionRules`, `TagIds`, category attribute schemas, DTOs.
- Table-driven tests covering: no dates → null; WORN halves interval; retire-by min of both
  rules; status precedence; YES_NO outcome for `failAnswer` true / false / null; natural
  ordering; OCR candidate fuzzing; DTO round-trips.

### M2 – Server: auth, persistence, REST, sync (L)
- `server.core`: JWT auth with Keycloak JWKS, role gating, `AccessPolicy` wiring, CSRF
  content-type guard, `SyncHandler` registry + `/sync/push` + `/sync/pull`, Flyway, health
  endpoints, static hosting. Slices `inventory`, `inspections`, `gearconfig`, `account`,
  `export`: Flyway migrations per slice (`owner_type`/`owner_id` on every user table, seed
  materials/questions), Exposed tables, REST routes, sync handlers.
- Logging (Kermit + `Slf4jLogWriter`, Logback JSON, CallId/CallLogging MDC) and telemetry (OTel agent in
  the image, custom sync spans/metrics, `OTEL_*` config) per §5 and §8.6.
- Docker image (`server/Dockerfile`, Temurin JRE, non-root, agent jar at `/otel/`);
  `deploy/compose` dev stack (Traefik forwardAuth + oauth2-proxy + Valkey + Keycloak with
  realm import incl. the optional Google identity provider + Postgres, `observability` profile
  with otel-lgtm);
  `deploy/k8s` Kustomize base + overlays (server, oauth2-proxy, Valkey, Keycloak, CNPG
  clusters, Traefik middleware/routes, secret placeholders); `docs/deploy.md` incl. the
  tunnel-only setup from §8.3, the Cloudflare rules from §8.4 and the first-run steps
  (create user, grant `gear-admin`).
- Tests: Testcontainers Postgres, in-test JWKS issuer, route tests, sync semantics tests,
  cross-user isolation tests (B never pulls or edits A's records; forged owner → `REJECTED`),
  migration-from-empty test, compose integration job for the proxy login path.

### M3 – Client slices: data (L)
- `client.core` and `client.shell`: `AppDatabase` + drivers (Android/JVM/wasmJs), outbox, `SyncEngine` + handler
  registry, `HttpClient` (with `traceparent` / `X-Request-Id` headers), Kermit loggers, Koin
  root, navigation contracts, theme skeleton.
- `client.account`: `AuthSession` (Android actual with OIDC library + bearer refresh; web
  actual as a thin wrapper over `/me`, `/oauth2/start`, `/oauth2/sign_out` and 401 handling).
- `client.inventory`, `client.inspections`, `client.gearconfig`: entities, DAOs,
  repositories, sync handlers, `api` sub-packages.
- Tests: per slice DAO/repository/sync-handler tests on JVM; in core: migration tests, sync
  engine vs MockEngine and a client↔server integration test running the Ktor server in
  `testApplication`; ArchUnit green.

### M4 – Client slices: UI for inventory, dashboard, account, export (L)
- Screens 1–5, 7, 10 from §6.4 in their slices; adaptive layout; EN + DE resources;
  `client.export` (JSON export, share sheet on Android, download on web).
- Android app logs in via PKCE and the web app via the Compose dev stack (Traefik +
  oauth2-proxy), both against the local Keycloak, and both sync.
- Tests: Compose UI tests for editor validation, bulk create, list filtering; string
  resource completeness test (every key present in both locales).

### M4b – Club gear, first version (M)
Can be built in parallel to kits, dashboard and export; needs the item list and editor of M4.
- `core`, `contract.clubs`, `server.clubs`: §4.5, `AccessPolicy`, pull per club (§7), admin routes (§5). The migration
  only adds the tables for clubs and memberships.
- `client.clubs` and `client.core`: one cursor per club, joining and leaving, inventory switcher, admin page (§6.4).
- Not included: the permissions listed under "Later", deleting a club, moving gear between inventories, names of
  inspectors.
- Tests: a non-member neither pulls nor changes club gear, also not with a forged owner or after leaving; the
  personal pull never contains club gear; an admin who is no member has no access; client joins, leaves
  with and without unsent changes, and joins again; an update of the local database keeps unsent changes.

### M5 – Client slices: inspections and gearconfig UI (M)
- `client.inspections`: session creation with scope, wizard, answers → outcome → condition,
  resume, a hint about unanswered questions before suggesting PASS, history composable exposed via `api` and embedded in item detail. `client.gearconfig`: admin screens for materials + questions
  (for YES_NO questions the admin picks the failing answer: yes, no or none).
- Tests: wizard flow UI tests, `InspectionRules.apply` integration via repository, admin gating.

### M5a – Reminders on the phone (S)
Moved up from "Later" (decided 2026-12-31), because being told when a check is due is a big part of the app's use. This is
phase R1 of the reminders; the messages of the server (phase R2) stay under "Later". It needs no server and no change of the
synchronised data.
- New slice `reminders` with `client.reminders`. Android only, because the browser cannot schedule anything itself. The web
  app gets no banner of its own: its first page is the dashboard, which already shows what is due.
- It reminds of checks and of the day on which an item has to be replaced, both when they come close and when they have
  passed. An item that must not be used anyway leads to no reminder. An item has one status (§4.4), so a
  replacement that comes close is only mentioned after an overdue check.
- A daily `WorkManager` job asks `ItemStatuses` for the local replica, which respects the due-soon window, and posts a
  notification ("1 check overdue, 3 checks due soon"). It opens the dashboard, filtered if all items have the same status,
  or the item when it is a single one. This needs a status in the route of the dashboard, and addresses that Android can
  open (§6.4).
- The job runs around 9:00 in the time zone of the device and plans the next run itself, because the time of a periodic job
  otherwise moves a little every day. Android may delay it.
- It synchronises first, for at most 30 seconds, because the gear may have been checked on another device. Works
  offline, with what the phone knows. Before the first complete synchronisation of the user's own gear or of a club there
  are no reminders about it, because inspections arrive after the items and everything could look overdue.
- Clubs: every member is reminded of the gear of the club as well, with a separate notification per inventory.
- Everything is mentioned once per status and date: when it comes close, and again when it has passed. A notification lists
  everything that is due, not only what is new, because it replaces the previous one. One that is still visible is
  updated silently by the next daily run, and removed if nothing is due any more.
- Turning reminders off, signing out and a change of the user remove the notifications and forget what was mentioned.
- A touched reminder about several items replaces the dashboard. If another page than a main page is open, it opens above
  that one, because an editor could contain changes that were not saved.
- The notification permission of Android 13 and later is asked for when the user switches reminders on, not at the first
  start. If notifications are off, the account page says so and leads to the system settings, and nothing counts as
  mentioned.
- The switch, and what the user was reminded of, are only stored on the device, not in `UserSettings`. The switch applies
  to the device, whoever is signed in.
- Tests: which items lead to a reminder, and that the same state does not remind every day, as pure functions; the job with
  `WorkManagerTestInitHelper`.

### M5b – Gear made of several parts (S)
Needs only the item editor of M4, so it can be moved forward.
- `contract.inventory`: `GearPart`, validation, `CheckRules` per component (§4.3, §4.4). `server.inventory` and
  `client.inventory`: one new column each, empty for existing items; editor, item detail and dashboard show parts (§6.4).
- A part can have a tag and a serial number, which the search and the warning about double tags know, and it can become
  an item of its own (added 2027-01-01).
- `contract.export`: the export also contains the materials of the parts, not only those of the items.
- Release in two steps, because an older server ignores the field, answers `APPLIED` and the next pull removes the parts
  from the phone: first deploy the server that stores and validates `parts`, and only then merge the editor.
- Raise `minClientVersion` to the first app version that shows parts, before the editor is released on web or Android.
  An app that is too old stops synchronising but still shows its local dates, which can be too late or missing, so its
  "update required" message has to say so. An app checks the version only when it starts.
- Inspection wizard: ask the questions for the parts as well (§4.3). M5 asks only those of the item itself. The
  answers of an identical item are then only offered if both have the same parts by name and category. Answers are
  remembered per part, and forgotten when the part is replaced.
- Not included: a history of replaced parts. A condition or checks per part are ruled out (§4.3). Joining an
  existing item to another one as a part is left out as well, because it would cut the item off from its checks.
- Tests: an item without parts gets the same dates as before; the earliest component wins; a part with a limited
  lifetime and no manufacture date → missing data; a replaced sling moves the date; worn gear with several materials;
  unknown material of a part → missing data; turning the current entry into a part keeps the retire-by date; migrations
  keep existing items and, on the phone, unsent changes; the server refuses a part with an unknown material or a
  malformed id without failing the rest of the push; the wizard asks the questions of every part, also for two parts of
  the same category, and one failing part suggests FAIL.

### M6 – Scanning slice (M)
- `client.scanning`: CameraX + ML Kit text recognition, `TagScanner` expect/actual,
  candidate list, open item via `inventory.api`.
- **Manufacturer codes** (requested 2026-12-31): Petzl and some others mark their gear with a Data Matrix code (looks
  similar to a QR code) that contains the individual serial number, other manufacturers use QR codes. ML Kit Barcode
  Scanning (on-device, supports both) runs next to the OCR in the `TagScanner` Android actual. Scanning a known serial
  opens the item (if several items have it, the user picks one), an unknown one offers to create an item with the serial prefilled. In the item editor, a button next to
  the serial number reads the code into the field. The field itself (`GearItem.manufacturerSerial`, §4.3) exists already.
  A tag or a serial number of a part opens the item that the part belongs to.
  Check during implementation what the manufacturers encode: some codes may contain a link or more than the serial
  number, and only the serial number should be stored. *(Proposed by Claude: this was under "Later" before and can move
  back there or into a milestone of its own if M6 gets too large. It does not depend on the OCR part.)*
- Tests: `candidatesFromOcr` (contract) already covered; instrumented test with a synthetic
  bitmap containing a tag ID through the ML Kit pipeline, and one each with a Data Matrix and a QR code; manual test protocol in docs.

### M7 – Hardening and release v1.0 (M)
- Sync status UX (incl. "last sync id" for trace
  lookup), conflict notice, error reporting, CNPG backup/restore drill, `release.yml` as
  specified in `docs/CI.md` §4 (validate tag, versioned multi-arch image, signed APK/AAB,
  SBOM + cosign, GitHub Release from CHANGELOG, staging rollout, prod promotion PR),
  CHANGELOG, user guide.
- `deploy/k8s/observability` kustomization (Collector, Tempo, Loki, Grafana datasources +
  the two dashboards + alert rules from §8.6) applied to staging; Grafana shows traces, logs
  and metrics for a real sync from the phone.
- Staging overlay deployed through GitOps first; manual end-to-end pass on phone + desktop per
  `docs/testing.md` against staging, then promote the tag to prod.

### Later (design sketch, not scheduled)
- **Club permissions** (requested 2026-12-30, required for the final app; extends M4b):
  - **Who may create a club:** not everybody. The admin grants the right, as a Keycloak realm role such as
    `gear-club-creator` next to `gear-admin`. Whoever creates a club becomes its first manager and no longer needs the
    admin to run it.
  - **What a member may do:** a set of permissions on `ClubMembership`, so the app knows them offline. Every member can
    see the gear. Separate permissions: record checks; add and change gear and kits; delete gear; manage the club
    (name, members, their permissions). The app offers presets instead of single switches at first: *viewer*, *checker*,
    *gear manager*, *club manager*.
  - `AccessPolicy.canWrite(user, owner)` becomes a question about an action (`can(user, action, owner)`) and stays the
    only place that decides. The app hides what is not allowed; the server refuses it with `FORBIDDEN`. A check changes
    the condition of its item on the server (§5), so a checker does not need the permission to change gear.
  - A permission withdrawn while a phone is offline: its changes are refused and shown as rejected changes, as after
    leaving a club.
  - The migration gives existing members the permissions they have in M4b. A club always keeps at least one manager.
  - Older apps show buttons that the server then refuses. Raise `minClientVersion` if that is too confusing.
  - To decide then: whether checks need a qualification or a second person, and whether members see who checked an item.
- **Moving gear between inventories**, for example to hand own gear over to a club. The owner of a record is fixed
  (§7), because a record that changes streams would have to be removed from the old one. This needs its own operation
  on the server that also moves the inspections. Until then, enter the item again in the other inventory and retire the old one.
- **Bundles of independent items** (idea of 2027-01-01, left out of M5b on purpose): a synthetic entry for items that
  are always used together but stay items of their own, for example a dogbone and its two carabiners. It has no
  identity of its own: no tag, condition or checks.
  - The gear list shows the bundle as one entry with its items nested below it and hides them as single entries by
    default. It is found by the tag IDs and serial numbers of all its items. If the sling is retired, the carabiners are
    free again and keep their history.
  - How it differs from a part (§4.3): each piece is checked on its own, and is used again when another one is retired.
  - To decide then:
    - Where the link is stored. On the item ("belongs to bundle X"), an item is in one bundle at most, also if two
      devices change it while offline. A list on the bundle, like that of a kit, cannot guarantee this.
    - What a bundle is: a kit with a flag, which already has an owner, a list of items, sync and a combined status, or
      an entry in the gear list. Either way it has to appear where items do: in the gear list, in kits, in check
      sessions, on the dashboard, in reminders and in the export. For that it probably needs a name and a category.
    - Whether it has questions of its own, and how it is checked. Presumably in one pass with one check per item.
    - What happens to its items when it is taken apart. All of them have the same owner.
    - Whether its items may lack a tag, which every item needs today.
  - Nothing stored has to be converted for it. A quickdraw that was entered as one item stays one until somebody splits
    it. Older apps would probably show the items one by one, so they need no forced update.
- **Attachments/photos**: `Attachment` entity, server disk/S3 storage, upload in outbox.
- **CSV import** with column mapping and preview.
- **Trip planning (multi-user)**: `Trip`, `TripMember`, `Team`, `GearRequirement(scope:
  INDIVIDUAL|TEAM|GROUP, category, constraints: attribute predicates e.g. rope.lengthM ≥ 60,
  quantity)`, `ItemAvailability(itemId, tripId)`. Matching in a new `contract.trips` slice: satisfy INDIVIDUAL per
  member from their own available items, TEAM per team from members' items, GROUP from anyone's
  surplus; output a fulfilment report and suggestions "ask <member> for <category> (has N
  spare)". Requires sharing records across owners → sync pull scope extends to trips the user
  is a member of, and per-record ACL on the server. Item visibility to other members limited to
  category/attributes/condition, never notes.
- Web JS fallback build if analytics/users show non-WasmGC browsers.
- **Push notifications and e-mail** (planned, high priority after v1): extends the slice `reminders` of M5a, whose local
  reminders are phase R1, by `contract.reminders` and `server.reminders`:
  - **Phase R2 – server-sent push + e-mail digest.** A scheduler in `server.reminders` runs
    once per day per user at their local morning (user timezone from `UserSettings`), computes
    due/overdue/retire-soon items with the same contract rules, de-duplicates against a
    `notification_log(userId, itemId, kind, sentAt)` so each transition (due-soon → overdue →
    retire-due) notifies once, and sends through registered channels:
    - **Web Push** (VAPID, standard `Push API`) for the web app; a small service worker
      with a `push` handler is added; server side via a small Java Web Push library. Free, no vendor.
    - **Android**: Firebase Cloud Messaging as the default transport (free, reliable, needs
      `google-services.json` and the FCM SDK in `app/android` only) with an optional
      **UnifiedPush** distributor (e.g. self-hosted ntfy) behind the same `PushTransport`
      interface for users who avoid Google services. The app registers its token/endpoint in
      `push_subscription(userId, kind: FCM|UNIFIEDPUSH|WEBPUSH, endpoint, keys, deviceName, lastSeen)`.
    - **E-mail digest** (weekly or on overdue) via SMTP settings already needed by Keycloak.
    - Push payloads carry only ids and counts; the client renders text from its local replica
      (no PII through third-party push services). Tapping opens the deep link.
    - Preferences per user (`NotificationPreference`: enabled channels, lead time in days,
      digest vs immediate, quiet hours) editable in Settings and synced like any entity.
  - **Prepared in v1** so M5a and R2 are additive: `UserSettings` is a synced entity with
    `dueSoonWindowDays`, `timezone` and `locale` (server needs them for R2); every screen has a
    stable deep-link route (`/app/items/<id>`, `/app/dashboard?status=CHECK_OVERDUE`, Android
    `climbinggear://…`); the due computation is a reusable `api` query
    (`ItemStatuses` in `inventory.api`: every item with its status and dates, for the day and the due-soon window of
    the user) rather than screen-local code.
  - Cost stays zero: FCM, Web Push and self-hosted ntfy are free; e-mail uses the existing SMTP.
  - Tests: due-transition logic and de-duplication are pure functions, which move from `client.reminders` to
    `contract.reminders` with R2
    (property-tested with fake clocks); senders are tested against fake transports.

## 12. Verification (end-to-end, after M7)

1. GitOps has synced the staging overlay: CNPG clusters ready, Keycloak realm imported,
   server pods pass `/readyz`. Opening `https://gear-staging.floribe2000.com/` without a
   session redirects to the Keycloak login; `curl /api/v1/me` without a session answers 401,
   with an Android-style bearer token answers 200 through Cloudflare (proves the bot rule).
   The same checks pass locally with `docker compose -f deploy/compose/docker-compose.yml up`
   on `http://gear.localhost`.
   Exposure check: all public hostnames resolve to Cloudflare addresses only, and a port scan of
   the hosts' internet connection from outside the network (IPv4 and IPv6) finds no
   open port that leads to the cluster.
2. Create two users in the Keycloak admin console (invite-only), log in as user A from the web
   app (desktop browser) and from the Android app; both show an empty inventory and `synced`
   status. User B on another browser sees none of A's data at any point (also covered by a
   server test that pulls as B after A pushed).
   Google login (staging): a Google account whose address matches no existing user is refused on
   web and Android. Signing in with a Google account whose address belongs to user A
   does not open A's inventory until A's ownership is confirmed; afterwards both logins lead to
   the same inventory.
3. On the phone, airplane mode: bulk-create 12 quickdraws `Q01`–`Q12`, create kit *Sport rack*,
   start an inspection session, finish 3 items. Disable airplane mode → sync → desktop browser
   shows the same data after pull-to-refresh.
4. Desktop: edit a rope's manufacture date to 11 years ago → status `RETIRE_DUE` on both
   clients; set condition WORN → next check moves closer.
5. Admin user edits a checklist question → non-admin client receives it on next sync; older
   inspections still show the original wording.
6. Scan a printed tag ID with the phone camera → item opens. The same with a manufacturer's code whose serial number is saved.
7. Export JSON on both platforms; file validates against the `contract.export` schema in a test.
8. `./gradlew check` and `:server:test` are green locally and in CI.
9. In Grafana (staging): open the "Gear server" dashboard, find the trace of step 3's sync by
   the "last sync id" shown on the phone, jump from the trace to its Loki log lines and back;
   confirm no log line contains an e-mail address or item notes.

## 13. Open points to decide during implementation

- Whether to ship the Kotlin/JS fallback for the web target (decide after first wasm build).
- When a public landing page is needed: switch the proxy to gate only `/app/*` and `/api/*`
  (see §8); the web app is served under `/app/` from the start to keep that a config change.
- Whether `NEW` condition is kept after a passed inspection (currently: only if `firstUseDate == null`).
- Due-soon window default (30 days). Decided: per user, stored in the synced `UserSettings`
  entity (needed by the future reminder scheduler). The server creates the record with this default at the first login;
  clients may only update it.
- More attributes per category (rope length/diameter, sling length and carabiner gate type exist; extend by data, not
  code, if it grows).
- Decided 2026-12-29: no iPhone support. The web app targets desktop browsers and is not tested on
  phone screens.
- Raised by the 2026-12-29 review, not decided: gate only `/api/` with the login instead of the
  whole site; drop the REST CRUD routes for items, kits, inspections and sessions in v1 (no client
  uses them); deploy a hello-world server with login to staging at the end of M2 instead of first
  in M7; one CloudNativePG cluster with two databases instead of two clusters; lifetimes in months
  or years instead of days; apply the realm
  declaratively (keycloak-config-cli) instead of a one-time import.

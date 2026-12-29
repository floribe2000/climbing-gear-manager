# Climbing Gear Manager – Implementation Plan

> Status: planning session finished 2026-09-18. This file is the hand-off document for
> implementation (human or AI agent). First implementation step is to copy it into the
> repository as `docs/PLAN.md` (see Milestone 0).

## 1. Context

A multi-user inventory for climbing PPE (personal protective equipment), self-hosted under
`floribe2000.com`. Each user has a private inventory; group/club-owned gear and trip planning
come later. Every physical piece of gear carries a tough tag with a sequential ID (e.g.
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

The repository `climbing-gear` is empty (only `.idea/`). Everything
below is greenfield.

## 2. Decisions made in this session

| Topic | Decision |
|---|---|
| Stack | Kotlin Multiplatform + Compose Multiplatform (Android native app, Compose for Web on Kotlin/Wasm for desktop browsers), Ktor server |
| Data | Server (Postgres) is source of truth; every client keeps a full local replica of the user's data (Room 3) plus an outbox; last-write-wins sync |
| Hosting | Production on the user's existing k3s cluster: Kustomize manifests synced by GitOps (Flux/Argo), Traefik ingress. Reachable from the internet **only** through a Cloudflare Tunnel that forwards straight to Traefik: no public host IP, no port forwarding, no open inbound ports (§8.3). Cloudflare provides TLS and bot/DDoS protection. App at `gear.floribe2000.com`, Keycloak at `auth.floribe2000.com`. Postgres (CloudNativePG) and Keycloak are deployed by this plan. Local development uses Docker Compose with the same Traefik + oauth2-proxy wiring |
| Auth | Multi-user from v1 against a dedicated Keycloak instance; each user has a private inventory. Users sign in with a self-registered Keycloak account or with Google, which is an optional identity provider inside Keycloak (§8.2). The apps, oauth2-proxy and the server only ever trust Keycloak's tokens. Android: OIDC Auth Code + PKCE in the app (bearer tokens). Web: login enforced by oauth2-proxy as a Traefik ForwardAuth middleware (session cookie, whole site behind login), tokens never reach browser JavaScript |
| Ownership | Every record has a polymorphic owner (`ownerType` USER now, GROUP later) so club/group-owned gear can be added without a data migration of item tables |
| Scanning | Android only: camera + on-device OCR (ML Kit Text Recognition), tags are plain printed text, not QR/barcode. Desktop: typed ID / search. Later: manufacturer codes such as Petzl's Data Matrix (see §11, Later) |
| Config | Categories fixed in code. Materials (intervals, lifetimes) and checklist questions are global, admin-editable data with seeded defaults |
| Lifetime | Track manufacture date + per-material max lifetime from v1 |
| Photos | Not in v1; schema keeps room for attachments |
| Languages | English (default) + German via Compose resources |
| Repo / CI | GitHub + GitHub Actions, images to GHCR; every `main` build goes to the Play Store internal testing track (workload identity auth), releases are tagged |
| Export | JSON export of own data in v1; CSV import later |
| Commits | Imperative mood, short summary line, optional brief body separated by a blank line |
| Lint | ktlint (`ktlint_official`) driven by a shared `.editorconfig` so IntelliJ and the linter agree; detekt for static analysis without its formatting rules |
| Architecture | Vertical Slice Architecture: slices as packages (`inventory`, `inspections`, `gearconfig`, `account`, `scanning`, `export`, `dashboard`) inside `core` / `contract` / `client` / `server` modules, boundaries enforced by ArchUnit rules in a Kotest spec; tests live inside the slice |
| Package | `com.floribe2000.climbinggear` |
| Logging | Kermit everywhere. Clients: one logger per slice with Logcat/console writers. Server: Kermit with a custom `Slf4jLogWriter` so records flow through SLF4J → Logback (JSON, MDC, OTel bridge). No PII in logs (no tag notes, no e-mail addresses) |
| Observability | Server instrumented by the OpenTelemetry Java agent; traces, metrics **and logs** exported over OTLP to an OpenTelemetry Collector that fans out to the existing Prometheus/Mimir and to Tempo + Loki (deployed by an optional kustomization, since the cluster has neither yet). Existing Grafana consumes all three. No client-side telemetry in v1 beyond a `traceparent` header |
| Testing | Kotest 6 (framework + assertions + property testing) on all targets, JUnit 4 only for Android instrumented tests; every milestone ships with tests; CI blocks merges on failures |
| Branches | `main` protected; `feature/<topic>` and `fix/<topic>` branches merged via PR |
| Cost | The build and deployment pipeline must be free: public GitHub repo, standard hosted runners only, GHCR, Sigstore, Renovate/Dependabot, no metered SaaS; Docker Hub rate limits avoided via quay.io/ghcr.io/ECR-public images and a free Docker Hub login (see `docs/CI.md` §7). Server hosting is existing infrastructure and out of scope of this rule |

### Verified library versions (29 December 2026)

Latest stable releases on that date, limited by the AGP rule below. These are the starting
values for `gradle/libs.versions.toml` and the image tags; Renovate keeps them current.

**Build toolchain (upgrade as one set):**

| Tool | Version | Notes |
|---|---|---|
| Android Gradle plugin | 9.4.1 | **Must stay on 9.4.x**: IntelliJ does not support newer versions. Needs Gradle ≥ 9.6.0. AGP 9.5 exists and is skipped on purpose |
| Kotlin | 2.5.0 | KMP, Kotlin/Wasm. Officially supports AGP 8.8.2–9.4.1 and Gradle 8.14–9.8.1, so AGP 9.4 needs at least this version (Kotlin 2.4.2x ends at AGP 9.3.1) |
| Gradle | 9.8.x (9.8.2) | Newest line covered by Kotlin 2.5.0 (documented up to 9.8.1; 9.8.2 is a patch on top). 9.9 is out but not covered yet |
| KSP | 2.3.16 | Versioned independently of Kotlin since 2.3; used by Room and Kotest |
| Compose Multiplatform | 1.13.0 | Web target is **Beta**; JS fallback mode exists for browsers without WasmGC. Needs `compileSdk` 37.1, which AGP 9.4 supports. The Compose compiler plugin always has the Kotlin version |
| JVM | 21 (LTS) | Server runtime and Gradle JDK |
| ktlint / ktlint-gradle | 1.8.0 / 15.0.1 | Set the ktlint version explicitly, the Gradle plugin defaults to 1.5.0 |
| detekt | 2.0.0-alpha.8 (`dev.detekt`) | Pre-release on purpose: the last stable release (1.23.8, February 2025) predates Kotlin 2.5, alpha.8 is built against it. Move to 2.0.0 once released |
| Kover | 0.9.9 | Coverage |
| Gradle Play Publisher | 4.1.2 | Play uploads |

**Libraries and services:**

| Library | Version | Notes |
|---|---|---|
| Ktor | 3.6.3 | Server (Netty) + multiplatform client; typed auth and OIDC plugin new in 3.6 |
| Room | 3.0.3 | KMP targets Android/JVM/iOS/JS/WasmJS; `androidx.sqlite:sqlite-web` 2.7.1 Web-Worker driver persists in OPFS; all DAO functions are `suspend` or return `Flow`. 3.1.0 is at rc01 |
| Navigation Compose, Lifecycle, Material 3 adaptive (JetBrains builds) | 2.10.0, 2.11.0, 1.3.0 | Multiplatform navigation, view models and adaptive layouts |
| CameraX | 1.7.0 | Android scanner preview and `ImageAnalysis` |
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
| Logback + logstash-logback-encoder | 1.6.10 / 9.0 | Server log backend and JSON console output; fed by Kermit through `Slf4jLogWriter`. Encoder 9 uses Jackson 3 |
| OpenTelemetry Java agent / API | 2.34.0 / 1.69.1 | `-javaagent` in the server image; instruments Ktor 3/Netty, JDBC, HikariCP, kotlinx-coroutines (context propagation across suspension), Logback appender bridge for OTLP logs; `opentelemetry-api` + `opentelemetry-extension-kotlin` for custom spans in suspend code |
| PostgreSQL | 18.7 | Not 19: Keycloak's documentation lists PostgreSQL 18 as its newest tested version, and app and Keycloak should run the same major |
| CloudNativePG | 1.31.0 | Postgres operator for the app DB and the Keycloak DB, with scheduled backups |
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
Gradle with `"<9.9"` until IntelliJ and Kotlin support more.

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
entities, and the navigation graph must be assembled somewhere; a thin **app shell** does
both. Slices are packages inside a small number of Gradle modules; an ArchUnit test enforces
the boundaries (see §10).

Base package: `com.floribe2000.climbinggear`.

```
climbing-gear/
  settings.gradle.kts, build.gradle.kts, gradle/libs.versions.toml
  docs/PLAN.md, docs/CI.md, docs/adr/, docs/deploy.md, docs/testing.md
  scripts/ci/                   # integration-compose.sh, validate-manifests.sh (same commands CI runs)
  core/                         # KMP (android, jvm, wasmJs). Cross-cutting, Compose-free, tiny:
                                #   ids/dates, OwnerRef + AccessPolicy, sync envelope + mutation types, Result/error types
  contract/                     # KMP (android, jvm, wasmJs). Compose-free. One package per slice:
    …contract.inventory         #   GearItem, Kit, Category, Condition, CheckRules, TagIds, attribute schemas, DTOs
    …contract.inspections       #   Inspection, InspectionSession, InspectionRules, DTOs
    …contract.gearconfig        #   Material, ChecklistQuestion, DTOs
    …contract.account           #   UserInfo, roles, UserSettings (synced: dueSoonWindowDays, timezone, locale)
    …contract.export            #   Export document schema
  client/                       # KMP (android, jvm for tests, wasmJs). Room + Compose. One package per slice:
    …client.inventory           #   Room entities/DAO, repository, sync handler, view models, screens (list, detail, editor, bulk create, kits)
    …client.inspections         #   entities/DAO, repository, sync handler, session + wizard screens, history
    …client.gearconfig          #   entities/DAO, repository, sync handler, admin screens
    …client.account             #   AuthSession expect/actual, Ktor client auth, login/account screen, UserSettings screen + sync handler
    …client.scanning            #   TagScanner expect/actual (Android actual), scan screen
    …client.export              #   JSON export use case + share/download actual
    …client.dashboard           #   due-items home screen (reads inventory + inspections via their public APIs)
    …client.core                #   AppDatabase (@Database listing all slices' entities), drivers, HttpClient, SyncEngine + registry,
                                #   navigation contracts, design system/theme, string resources, Koin root
  server/                       # Ktor 3.6, JVM 21. One package per slice + core:
    …server.inventory           #   Exposed tables, routes, sync handlers, seed data for this slice
    …server.inspections, …server.gearconfig, …server.account, …server.export
    …server.core                #   JWT auth, AccessPolicy wiring, CSRF guard, sync push/pull endpoint + handler registry,
                                #   Flyway, health, static web app hosting
  app/
    android/                    # Android entry point: MainActivity, OIDC redirect activity, CameraX/ML Kit wiring, DI start
    web/                        # wasmJs entry point: index.html, ComposeViewport, service worker; no auth code
  deploy/
    compose/                    # local dev stack: docker-compose.yml, traefik/, oauth2-proxy.cfg, .env.example
    keycloak/realm-export.json  # shared by compose and k8s (ConfigMap)
    k8s/base/, k8s/overlays/{staging,prod}/
    k8s/observability/          # optional kustomization: OTel Collector, Tempo, Loki (monolithic), Grafana datasources + dashboards ConfigMaps
  .github/workflows/_build.yml, ci.yml, release.yml, nightly.yml   # see docs/CI.md
  renovate.json
```

Module dependency direction: `app/*` → `client` → `contract` → `core`; `server` → `contract`
→ `core`. `core` and `contract` depend only on kotlinx-datetime/serialization/coroutines.

Slice rules (enforced by ArchUnit on the JVM target of `client`, `contract` and `server`):

- A slice may import `core`, its own contract package, and `client.core` / `server.core`.
- A slice may import **another slice only through that slice's `api` sub-package**
  (e.g. `client.inventory.api.InventoryQueries` used by `dashboard` and `inspections`);
  never its entities, DAOs, tables or screens.
- Cross-cutting infrastructure (`client.core`, `server.core`) never imports a slice. Slices
  register themselves (sync handlers, navigation entries, Koin modules, routes) through
  registries defined in core and wired in the app shell / server `Application.module()`.
- Adding a slice = new package in `contract`, `client`, `server` + one line each in the
  Koin root, `AppDatabase` entity list, navigation graph and server routing. Nothing else.

ArchUnit expression of the rules (one `ArchitectureSpec` per module, `jvmTest`):
`slices().matching("..client.(*)..").should().notDependOnEachOther().ignoreDependency(alwaysTrue(), resideInAPackage("..api.."))`,
plus `noClasses().that().resideInAPackage("..client.core..").should().dependOnClassesThat().resideInAnyPackage(<slice packages>)`
and, for `contract`/`core`, `noClasses().should().dependOnClassesThat().resideInAnyPackage("androidx.compose..", "androidx.room..")`.
Classes are imported from the module's own JVM `build/classes` so common code is covered.

Tests live inside the slice they test (`commonTest`/`jvmTest` mirror the slice package);
cross-slice flows are tested in `client.core` and `server.core`.

## 4. Domain model (slice contracts)

Types below live in `core` (ownership) and in the `contract.<slice>` packages named per
section. All IDs are UUID strings generated on the client that creates the record, so offline
creation never collides. Every syncable user entity carries an `owner: OwnerRef`, `createdAt`,
`updatedAt`, `deletedAt?` (soft delete) — see §7.

```kotlin
enum class OwnerType { USER, GROUP }          // GROUP is reserved for later club/group-owned gear
data class OwnerRef(val type: OwnerType, val id: String)   // id = Keycloak sub for USER; group UUID later
```

Ownership rules from day one, so groups slot in later without touching item tables:
- `owner` is stored as two columns (`owner_type`, `owner_id`) on every user entity;
  uniqueness of `tagId` is per owner (`owner_type, owner_id, tag_id`).
- Access is decided by one function `AccessPolicy.canRead/canWrite(user, ownerRef)` in
  `core`; v1 implementation: `ownerRef == OwnerRef(USER, user.id)`. Adding groups means
  extending this function plus a `groups`/`group_members` table, not rewriting queries.
- Sync pull scope is "records whose owner is in `user.ownerRefs()`" (v1: exactly one ref).
- `Inspection.inspectorId` is always a user, independent of who owns the item.

### 4.1 Fixed enums (code; `contract.inventory` and `contract.inspections`)

```kotlin
enum class Category { ROPE, SLING, HARNESS, HELMET, CARABINER, QUICKDRAW, BELAY_DEVICE,
  PROTECTION /* cams, nuts */, ICE_SCREW, CRAMPONS, ICE_TOOL, VIA_FERRATA_SET, OTHER }

enum class Condition { NEW, GOOD, WORN, DAMAGED /* do not use until inspected */, RETIRED }

enum class InspectionOutcome { PASS, PASS_WITH_WEAR, FAIL, RETIRE }

enum class QuestionType { YES_NO, CHOICE, NUMBER, TEXT }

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
  type: QuestionType, choices: List<String>?,
  failAnswer: Boolean?,                                    // YES_NO only: the answer that implies FAIL (true = "yes", false = "no"); null = informational, never fails
  failChoices: List<String>?, sortOrder: Int, archived: Boolean)
```

Seeded defaults (Flyway migration on server): materials above; ~5-8 questions per category
(rope: sheath damage, core feel, length measured, fall history; carabiner: gate action, burrs,
corrosion, wear grooves; harness: stitching, buckles, tie-in wear; helmet: shell cracks, foam
dents, straps; etc.). Questions are data, so adding one is an admin action, not a release.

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

### 4.3 User entities (`contract.inventory`: GearItem, Kit, KitItem; `contract.inspections`: the rest)

```kotlin
data class GearItem(
  id, owner: OwnerRef,
  tagId: String,                    // user-visible ID, normalised (trim, uppercase); unique per owner
  category: Category, materialId,
  brand: String?, model: String?,   // used for implicit grouping "12× Petzl Spirit"
  name: String?,                    // optional label
  attributes: Map<String, String>,  // category-specific facts: rope.lengthM, rope.diameterMm, sling.lengthCm, ... (validated by category schema in domain)
  purchaseDate: LocalDate?, manufactureDate: LocalDate?, firstUseDate: LocalDate?,
  condition: Condition,
  lastInspectionDate: LocalDate?,   // denormalised from latest Inspection for fast lists
  notes: String?, retiredAt: LocalDate?, retiredReason: String?,
  createdAt, updatedAt, deletedAt?)

data class Kit(id, owner: OwnerRef, name, description?, sortOrder, createdAt, updatedAt, deletedAt?)
data class KitItem(kitId, itemId, position)              // many-to-many

data class InspectionSession(                              // one "annual check" run
  id, owner: OwnerRef, title, startedAt, finishedAt?, itemIds: List<String> /* scope snapshot */, notes?)

data class Inspection(                                     // one item checked once
  id, owner: OwnerRef /* same as the item's owner */, itemId, sessionId?, inspectedAt: LocalDate, inspectorId,
  outcome: InspectionOutcome, resultingCondition: Condition, notes?,
  answers: List<InspectionAnswer>)
data class InspectionAnswer(questionId, questionTextSnapshot, valueBool?, valueNumber?, valueText?, valueChoice?)

data class UserSettings(                                   // contract.account; one per user, synced
  id /* = userId */, owner: OwnerRef, dueSoonWindowDays: Int = 30, timezone: String /* IANA */,
  locale: String /* "en" | "de" */, createdAt, updatedAt)
```

Answers snapshot the question text so old inspections stay readable after admins edit questions.
`Attachment` (itemId/inspectionId, url, mime) is reserved for a later milestone; do not build
storage now, just don't design against it.

### 4.4 Rules (pure functions in the slice contracts, fully unit-tested)

`CheckRules` and `TagIds` belong to `contract.inventory`; `InspectionRules` to
`contract.inspections` (it takes `Material` from `contract.gearconfig` as a parameter, no
slice-internal import).

```kotlin
object CheckRules {
  fun nextCheckDate(item: GearItem, material: Material): LocalDate? {
    if (item.condition == RETIRED) return null
    val base = item.lastInspectionDate ?: item.firstUseDate ?: item.purchaseDate ?: return null
    val interval = when (item.condition) {
      WORN -> material.wornCheckIntervalDays ?: (material.checkIntervalDays / 2)
      else -> material.checkIntervalDays
    }
    return base.plus(interval, DAY)
  }
  fun retireByDate(item, material): LocalDate? = listOfNotNull(
      material.maxLifetimeFromManufactureDays?.let { d -> item.manufactureDate?.plus(d, DAY) },
      material.maxLifetimeFromFirstUseDays?.let { d -> item.firstUseDate?.plus(d, DAY) }
  ).minOrNull()
  fun status(item, material, today, dueSoonWindowDays = 30): DerivedStatus   // precedence: RETIRED > DO_NOT_USE(DAMAGED) > RETIRE_DUE > CHECK_OVERDUE > RETIRE_DUE_SOON > CHECK_DUE_SOON > MISSING_DATA > OK
}
object InspectionRules {
  fun outcomeFromAnswers(questions, answers): InspectionOutcome   // any failing answer (YES_NO: value == failAnswer; CHOICE: value in failChoices) → FAIL, else PASS (user can override to PASS_WITH_WEAR / RETIRE)
  fun conditionAfter(outcome, previous): Condition                // PASS→GOOD (NEW stays NEW only if no first use), PASS_WITH_WEAR→WORN, FAIL→DAMAGED, RETIRE→RETIRED
  fun apply(item, inspection): GearItem                            // sets condition, lastInspectionDate, retiredAt
}
object TagIds {
  fun normalise(raw: String): String                               // trim, uppercase, collapse inner whitespace
  val naturalOrder: Comparator<String>                             // A2 < A10 < B1
  fun candidatesFromOcr(lines: List<String>, known: Set<String>): List<String>   // exact + fuzzy (O/0, I/1, S/5) matches
}
```

## 5. Server (`server`, Ktor 3.6, JVM 21)

Slice packages (`server.inventory`, `server.inspections`, `server.gearconfig`,
`server.account`, `server.export`) each contain their Exposed tables, Flyway migrations
(prefixed by slice, e.g. `V2_1__inventory_items.sql`), routes, request handlers and a
`SyncHandler` implementation. `server.core` provides what every slice needs and registers the
slices in `Application.module()`.

- **Auth:** bearer JWT validated against Keycloak JWKS (`ktor-server-auth-jwt` with
  `JwkProviderBuilder`, issuer/audience from env). `userId = sub`. Role `gear-admin` from
  `realm_access.roles`. First request upserts a `users` row (sub, preferred_username, email).
  Users self-register on Keycloak (registration enabled in the realm; email verification on
  once SMTP is configured) or sign in with Google through Keycloak (§8.2). Both end in the same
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
  Tables mirror §4 plus `users` (sub, username, e-mail, `timezone`, `locale`), `user_settings`, `sync_mutations` (idempotency), `change_log` (see §7).
  Every syncable table has `server_seq BIGINT` from one global sequence, set on every insert/update/soft-delete.
- **Routes (`/api/v1`)**, DTOs in each slice's `contract` package; the sync endpoint lives in
  `server.core` and dispatches per entity to the slice's `SyncHandler`:
  - `GET  /me` → user + roles
  - `POST /sync/push` `{ mutations: [ { mutationId, entity, op: CREATE|UPDATE|DELETE, payload, baseUpdatedAt? } ] }` → `[ { mutationId, result: APPLIED|ALREADY_APPLIED|OVERWROTE_NEWER|REJECTED, reason? } ]`
  - `GET  /sync/pull?since=<seq>&limit=500` → `{ changes: [ { entity, record | tombstone, serverSeq } ], next: <seq>, hasMore }` (own records + global config)
  - Plain REST for non-sync clients and admin tooling: `GET/POST/PUT/DELETE /items`, `/kits`, `/inspections`, `/sessions`; `GET /config/materials|questions`, admin-only `POST/PUT/DELETE` on those.
  - `GET /export` → JSON of the user's full data (same schema as client-side export).
  - `GET /healthz`, `GET /readyz`.
- Serves the `app/web` distribution as static files under `/app/` (single container), with `/`
  redirecting to `/app/` until a landing page exists. CORS only needed for local dev.
- Config via env vars: `DATABASE_URL`, `OIDC_ISSUER`, `OIDC_AUDIENCE`, `PORT`, `LOG_LEVEL`,
  plus the standard `OTEL_*` variables read by the agent.
- **Logging:** Kermit, same API as the clients. `server.core.logging` provides
  `Slf4jLogWriter : LogWriter` (~20 lines): `isLoggable(tag, severity)` delegates to
  `LoggerFactory.getLogger(tag).isXxxEnabled` so lazy message lambdas are skipped when Logback
  has the level off; `log()` maps Verbose→trace, Debug→debug, Info→info, Warn→warn,
  Error/Assert→error and passes the throwable. Startup sets
  `Logger.setLogWriters(Slf4jLogWriter())` and `Logger.setMinSeverity(Severity.Verbose)`, so
  Logback alone decides levels. Tag = fully qualified class name
  (`Logger.withTag(this::class.qualifiedName!!)` via a small `logger()` helper) so per-package
  levels in Logback keep working. MDC set by Ktor is picked up unchanged because the writer
  logs on the calling coroutine's thread. Logback config
  in `server/src/main/resources/logback.xml` with a stdout appender using the logstash JSON
  encoder (one JSON line per event, MDC included; a `logback-dev.xml` with a plain pattern for
  local runs). Ktor `CallId` (generated per request, echoed as `X-Request-Id`) and
  `CallLogging` put `callId`, `userId` (sub, never e-mail) and route into MDC; the OTel agent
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
1:1). `client.core` owns `AppDatabase` (`@Database` listing every slice's entities), the
`sync_state(cursor)` and `outbox(mutationId, entity, op, payloadJson, createdAt, attempts,
lastError)` tables, drivers (`BundledSQLiteDriver` on Android/JVM, `WebWorkerSQLiteDriver` with
OPFS on wasmJs), schema export and migrations (one schema, versioned centrally; each migration
names the slice it serves). Migrations are tested with `MigrationTestHelper` (JVM). DAOs expose
`Flow` for lists and `suspend` for writes. Derived status is computed by the contract rules
at read time (never stored).

### 6.2 Repositories and sync engine

- Each slice has one repository (`InventoryRepository`, `InspectionRepository`,
  `GearConfigRepository`) that writes locally first, enqueues an outbox mutation and returns
  immediately (UI is always optimistic). Repositories are slice-private; other slices use the
  slice's `api` sub-package (read-only query interfaces such as `InventoryQueries`).
- Each slice contributes a `SyncHandler` (entity name, serializer, upsert/tombstone into its
  DAO) to the registry in `client.core`; the `SyncEngine` knows no slice by name.
- `SyncEngine.sync()`: (1) push outbox in order, remove applied, keep failed with backoff;
  (2) pull since cursor, upsert/tombstone locally, advance cursor. Runs on app start, on
  network regain, debounced 5 s after a local write, and on pull-to-refresh. Single-flight
  (mutex). Reports `SyncStatus` (idle / syncing / offline / error) to the UI.
- Conflict rule: last write wins on the server by arrival; if the server record's `updatedAt`
  is newer than the mutation's `baseUpdatedAt`, the server still applies it but answers
  `OVERWROTE_NEWER`; the client logs it and shows a non-blocking notice. Good enough for one
  owner editing from two devices; revisit for group features.

### 6.3 Auth session (`client.account`)

`AuthSession` (expect/actual) exposes `state: StateFlow<SignedOut | SignedIn(user, roles)>`,
`login()`, `logout()`, `currentUser()` and is published through `client.account.api`. Every
other slice and `client.core` only see this interface.

- **Android actual:** `kotlin-multiplatform-oidc`, Auth Code + PKCE with discovery against
  Keycloak client `gear-app`, custom-scheme redirect `climbinggear://auth`, tokens in
  `EncryptedSharedPreferences`; the Ktor client installs a bearer provider that refreshes on 401.
  Google login needs no app code or Google SDK: the button is on Keycloak's login page, which
  opens in a Custom Tab. Google rejects logins from an embedded WebView, and the library falls
  back to one when no Custom Tabs browser is installed; password login is the way in there.
- **Web actual (proxy-enforced):** no OIDC code and no tokens in the browser. The whole site
  is behind oauth2-proxy, so if the app is running the user is signed in. `currentUser()` calls
  `GET /api/v1/me`; `login()` navigates to `/oauth2/start?rd=<current url>`; `logout()`
  navigates to `/oauth2/sign_out?rd=<keycloak end-session url>`. The Ktor client sends no
  auth header; the browser attaches the proxy's session cookie automatically (same origin).
  A 401 from `/api/*` (expired session, proxy returns 401 for API routes instead of redirecting)
  flips `state` to `SignedOut`; the UI shows a "session expired, sign in again" banner and keeps
  working on the local replica. Sync resumes after re-login. No unsaved work is lost because
  writes are local-first.

### 6.4 UI (Compose Multiplatform, per slice)

Architecture: screen `ViewModel` (androidx lifecycle multiplatform) with `StateFlow<UiState>`
+ one-shot events; Koin for DI (one Koin module per slice, aggregated in `client.core`);
Navigation Compose (multiplatform) with type-safe routes, each slice exposing its route
objects in `api` and a `NavGraphBuilder.<slice>Graph()` extension that the app shell calls;
every route has a stable deep link (`https://gear.floribe2000.com/app/items/<id>`,
`/app/dashboard?status=OVERDUE`, Android intent filter for the same paths plus
`climbinggear://…`) so future notifications and shared links can open a screen directly;
Material 3 adaptive layouts (list-detail on wide screens, single pane on phone) from the
design system in `client.core`.

Screens (v1), grouped by owning slice:

1. **Login / account** (`account`) – Keycloak login (password or Google, chosen on Keycloak's page), sync status, logout; export button
   delegates to the `export` slice.
2. **Items list** (`inventory`) – search (tag ID, brand, model, name), filter by category /
   kit / status, sort by natural tag order or next-check date; group toggle "by model".
   Status chip per row.
3. **Item detail** (`inventory`) – all fields, computed next check / retire-by, kits;
   inspection history is a composable provided by `inspections.api` and embedded here.
4. **Item editor** (`inventory`) – create/edit; **bulk create**: same model, N items, start
   tag ID + increment (`A12`…`A23`), duplicate-ID validation against local data.
5. **Kits** (`inventory`) – list, editor (multi-select items), kit detail.
6. **Inspection session** (`inspections`) – choose scope (all / kit / filter / due items),
   then item-by-item wizard: category questions, outcome (auto from answers, editable),
   resulting condition, notes; "apply same answers to next identical item" shortcut; progress
   bar; resume later. Reads items via `inventory.api`, questions via `gearconfig.api`.
7. **Due dashboard** (`dashboard`, home) – counts + lists: overdue, due in 30 days,
   retire-due, do-not-use. Pure consumer of `inventory.api` and `inspections.api`.
8. **Scan** (`scanning`, Android only) – camera preview, OCR, candidate IDs matched against
   known tags (from `inventory.api`), tap to open item; falls back to typed search.
9. **Admin** (`gearconfig`, role-gated) – materials CRUD, questions CRUD per category,
   archive instead of delete.
10. **Settings** (`account` for the synced `UserSettings`: due-soon window, timezone,
    locale; `client.core` for device-local options and about).

i18n: `composeResources/values/strings.xml` (EN) + `values-de/strings.xml` in `client`,
keys prefixed by slice (`inventory_…`, `inspections_…`); enum display names via string
resources; dates via `kotlinx-datetime` + platform formatter.

### 6.5 Client logging and request correlation

- Kermit in `client.core`: one `Logger.withTag("<slice>")` per slice exposed through Koin;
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
  Latin, on-device, CAMERA permission flow) lives in `client.scanning`'s `androidMain`, not in
  the app module.
- `app/web`: wasmJs `main()` → `ComposeViewport`, `index.html` with loading indicator, service
  worker caching the shell (wasm/js/resources) so the app opens offline. The shell is only
  cached after a successful login because the proxy gates every path; the service worker must
  never cache `/oauth2/*` or `/api/*`. The worker is a small hand-written file (not generated
  by a bundler) with separate `install`/`fetch` handlers so a `push`/`notificationclick`
  pair can be added later for Web Push reminders. Optionally also a Kotlin/JS fallback build
  for old browsers (decide after first web build).

## 7. Sync data contract (summary)

- Syncable entities: `GearItem`, `Kit`, `KitItem`, `InspectionSession`, `Inspection` (answers
  embedded as JSON), `UserSettings`, and read-only `Material`, `ChecklistQuestion`.
- Record envelope fields: `id`, `owner` (`ownerType` + `ownerId`; absent for global config),
  `updatedAt` (server clock), `deletedAt?`, `serverSeq`.
- Client cursor = highest `serverSeq` seen. Pull returns records with `serverSeq > cursor`
  where `owner IN user.ownerRefs() OR owner IS NULL`, ordered by `serverSeq`, paginated.
  When groups arrive, a membership change resets the client's cursor for that group's
  records (server sends `resync: true`), so the local replica picks up pre-existing items.
- Local Room tables are keyed the same way; a user who logs into a different account on the
  same device gets a separate database file (`gear-<sub>.db`) so replicas never mix.
- Mutation idempotency: `mutationId` (UUID) stored in `sync_mutations`; replays answer
  `ALREADY_APPLIED`.
- Deletes are soft everywhere; tombstones are kept (small data set, simplifies sync).

## 8. Deployment (`deploy/`)

### 8.1 Request path (identical in prod and dev)

```
browser / Android
  → Cloudflare edge (TLS, bot + DDoS protection) [prod only]
  → Cloudflare Tunnel (opened outbound by cloudflared in the cluster)   [prod only]
  → Traefik, plain HTTP inside the cluster       [prod]   /   Traefik on localhost   [dev]
  → Traefik router gear.floribe2000.com
      middleware forwardAuth → oauth2-proxy /oauth2/auth
        - session cookie valid   → 202, response header Authorization: Bearer <access token>
        - Android bearer token   → 202 (skip_jwt_bearer_tokens), header passed through
        - no session, path /api/ → 401 (api_routes)
        - no session, other path → 302 to Keycloak login
      Traefik copies Authorization (authResponseHeaders) to the upstream
  → server (Ktor) validates the JWT — the only auth path it knows
```

`/oauth2/*` is routed by Traefik straight to oauth2-proxy (no middleware). Keycloak has its
own router `auth.floribe2000.com` without middleware. In production the tunnel is the only way
in from the internet; there is no direct path to Traefik or to any host.

### 8.2 Components

- **Keycloak 26** (`start --optimized`, realm import from a ConfigMap/`realm-export.json`):
  realm `gear`, self-registration enabled, role `gear-admin`, two clients:
  - `gear-app` – public, PKCE, redirect URI `climbinggear://auth` (Android);
  - `gear-web` – confidential (secret from a k8s Secret / `.env`), redirect URI
    `https://gear.floribe2000.com/oauth2/callback` (dev: `http://gear.localhost/oauth2/callback`),
    used only by oauth2-proxy.
  - Google login: identity provider `google`, off by default, see below.
  - Audience mapper so access tokens carry `aud: gear-api`, validated by the server for both clients.
  - `KC_PROXY_HEADERS=xforwarded`, hostname `auth.floribe2000.com`; Keycloak sits behind
    Cloudflare + Traefik and never terminates TLS itself.
- **Google login (optional, inside Keycloak)**: Keycloak's built-in `google` identity provider in
  realm `gear` adds a Google button to the login page, next to password login and registration.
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
  - Accounts: the first Google login creates a normal Keycloak user with its own `sub`.
    `trustEmail=true`, because Google reports whether the address is verified. If the
    address already belongs to a Keycloak account, the default `first broker login` flow asks the
    user to prove ownership of that account (e-mail link, or its password without SMTP) before
    linking. Never use the auto-link authenticator: with open self-registration it allows account
    takeover. Set up SMTP and e-mail verification before turning Google on in production.
  - Dev and CI: Google only accepts redirect hosts with a public top-level domain (or plain
    `localhost`), so `auth.localhost` cannot complete a real Google login. It stays off in dev, CI
    checks the button and the redirect with dummy credentials, and real logins are tested on
    staging.
  - Keycloak needs outbound HTTPS to `accounts.google.com` and `*.googleapis.com`. If Google is
    unavailable, password login still works, but only for users who have set a password.
- **oauth2-proxy 7.x**: provider `keycloak-oidc`, client `gear-web`, `reverse_proxy=true`,
  `cookie_secure=true`, `cookie_samesite=lax`, `cookie_domains=gear.floribe2000.com`,
  `session_store_type=redis` with `redis_connection_url=redis://valkey:6379` (oauth2-proxy speaks the Redis protocol; Valkey is a drop-in), `set_authorization_header=true`, `skip_jwt_bearer_tokens=true`
  with `extra_jwt_issuers=<keycloak issuer>=gear-api`, `api_routes=^/api/`,
  `skip_auth_routes=^/healthz$`, `cookie_refresh` shorter than the access-token lifetime
  (transparent refresh), `whitelist_domains` limited to the app host.
- **Valkey 9** for oauth2-proxy sessions (no persistence; a restart only signs web users out). Chosen over Redis for its BSD-3 license; wire-compatible, so the oauth2-proxy config is unchanged except the hostname.
- **Postgres** via **CloudNativePG**: one `Cluster` for the app (`gear`), one for Keycloak, each
  with a `ScheduledBackup` to an S3-compatible bucket (or a PVC target if none exists).
  Dev: plain `postgres:18` container.
- **server**: Deployment with 1–2 replicas (stateless), readiness `/readyz`, liveness `/healthz`,
  resources set, non-root image. Connection secret produced by CNPG.
- **Traefik**: k3s' bundled Traefik v3. Resources: `IngressRoute` (or `Ingress` + annotations)
  for `gear.floribe2000.com` with the `forwardAuth` `Middleware`
  (`address: http://oauth2-proxy:4180/oauth2/auth`, `trustForwardHeader: true`,
  `authResponseHeaders: [Authorization]`), a second router for `/oauth2` to oauth2-proxy without
  middleware, and one for `auth.floribe2000.com` to Keycloak.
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

- **Cache rules:** bypass cache for `/api/*` and `/oauth2/*`; cache wasm/js/resources
  aggressively (hashed filenames from the Compose build; `index.html` short TTL).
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
  Image tags are bumped by CI (commit to the overlay or Flux/Argo image automation).
- `deploy/compose`: `docker-compose.yml` with `traefik` (same `forwardAuth` middleware via a
  file-provider config), `oauth2-proxy`, `valkey`, `keycloak` (`start-dev --import-realm`),
  `postgres`, and optionally `server` (profile `full`; by default the server runs from Gradle
  on the host and Traefik targets `host.docker.internal`). Hostnames `gear.localhost` and
  `auth.localhost` resolve without `/etc/hosts` edits. `.env.example` lists every variable.
- Bootstrap doc (`docs/deploy.md`): first registered user is granted `gear-admin` in the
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
  `OTEL_TRACES_SAMPLER=parentbased_traceidratio` with ratio 1.0 on staging and 0.2 on prod
  (errors are always kept via the collector's tail sampling if traffic ever warrants it).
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
| `client.<slice>` | Kotest + Room on JVM (`BundledSQLiteDriver`, in-memory), kotlinx-coroutines-test, Turbine, Compose UI Test (v2 `runComposeUiTest`) on the JVM target with fakes for other slices' `api` | Per slice: DAO queries, repository behaviour, sync handler upsert/tombstone, view models, screens (item editor validation, bulk-create ID generation, inspection wizard flow, admin gating) |
| `client.core` | same + Ktor `MockEngine`, real server in `testApplication`, `eventually` for async sync states | Migrations (`MigrationTestHelper` + exported schemas), outbox ordering, `SyncEngine` end-to-end with all registered handlers, navigation graph assembles, EN/DE string completeness |
| Architecture | ArchUnit inside a Kotest spec (`jvmTest` in `contract`, `client`, `server`; common code is analysed through the JVM target) | Slice boundary rules from §3: no cross-slice imports except via `api`, core never imports a slice, contract/core are Compose- and Room-free |
| `server.<slice>` / `server.core` | Kotest + Ktor `testApplication`, Testcontainers Postgres via `kotest-extensions-testcontainers` (one container per test run), JWT test issuer (RSA key pair, in-test JWKS endpoint) | Per slice: routes, tables, sync handler. Core: auth/role gating, CSRF content-type guard (415), sync push/pull semantics (idempotency, tombstones, pagination, OVERWROTE_NEWER), cross-user isolation, Flyway migrations from empty DB |
| `deploy` | Compose-based integration job (Traefik + Keycloak + oauth2-proxy + Valkey + Postgres + server + otel-lgtm) run in CI on `main` and release tags; `kustomize build` + `kubeconform` for every overlay and the observability kustomization on each PR | Browser-style session through the forwardAuth middleware: login redirect, `/api/*` returns 401 without session, bearer token passes through, sign-out clears the session; after one authenticated `/sync/pull`, Tempo's API returns a trace for `gear-server` and Loki returns a log line carrying the same `trace_id`; manifests are valid |
| Logging/telemetry (server) | Kotest with an in-memory OTel SDK (`opentelemetry-sdk-testing`) and a Logback `ListAppender` | `Slf4jLogWriter` maps every Kermit severity to the right SLF4J level, honours `isXxxEnabled` (lambda not evaluated when off) and forwards throwables; sync handlers emit the documented spans/metrics with the right attributes; `traced` keeps a child span's parent across `delay()` and a `withContext(Dispatchers.IO)` switch (regression test for coroutine context loss); log lines for a request contain `callId` and `userId` but never e-mail, notes or payload; MDC is cleared after the call |
| `app/android` | Instrumented smoke test (app launches, list renders); scanner `candidatesFromOcr` is pure and tested in `contract.inventory` | |
| `app/web` | wasmJs unit tests for the web `AuthSession` (401 → SignedOut, redirect URL building) live in `client.account`; manual smoke checklist in `docs/testing.md` (Compose canvas is not Playwright-friendly) | |
| CI | GitHub Actions, fully specified in `docs/CI.md`: `quick` profile (lint + all unit tests) on branch pushes, `full` profile (plus Android/web/server builds, Docker image, compose integration with Tempo/Loki checks, emulator tests when Android code changed) on PRs and `main`; `main` publishes `edge`, rolls staging via the overlay and uploads the signed AAB to the Play internal testing track via Gradle Play Publisher authenticated through GCP workload identity (OIDC, no key); `release.yml` on `v*` tags publishes versioned image + signed APK, uploads to Play internal, GitHub Release, rolls staging and opens the prod promotion PR; `nightly.yml` runs the slow suite and dependency audits | |

Definition of done per task: code + tests + docs/ADR if a decision was made + green CI.

**Kotest setup (write it once in M0, copy nowhere else):**

- Root `build.gradle.kts` applies `io.kotest` 6.x to every module with tests; per module:
  `commonTest`: `kotest-framework-engine`, `kotest-assertions-core`, `kotest-property`,
  `kotlinx-coroutines-test`; `jvmTest`: `kotest-runner-junit5`, plus `kotest-extensions-testcontainers`
  and `kotest-extensions-koin` where used. JVM tests run through JUnit Platform
  (`useJUnitPlatform()`), non-JVM targets through the Kotest engine (`wasmJsTest`). Android host tests are JVM tests
  too, so `androidHostTest` also needs `kotest-runner-junit5` and `useJUnitPlatform()`. `client`
  declares `binaries.executable()` for wasmJs, otherwise Compose refuses to run its browser tests.
- Spec style: `FunSpec` everywhere; one spec per production class or use case, named
  `<Subject>Spec`, sentence-style test names (`test("worn items get half the interval")`).
  Tables via `withData`, property tests via `checkAll`/`forAll` with a fixed seed in CI.
- No annotation-based configuration (does not work on Wasm). Project-wide config lives in a
  `ProjectConfig : AbstractProjectConfig` in `jvmTest` only (parallelism, timeouts, Testcontainers).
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
- **Branches:** `main` protected; feature branches `feature/<topic>`, fixes `fix/<topic>`; squash or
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
    ktlint stays the only formatter. Baseline file
    committed so existing warnings never block CI unexpectedly.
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
- `git init`, copy this plan to `docs/PLAN.md`, `.gitignore`, `README.md`, ADR skeleton.
- Gradle version catalog; modules `core`, `contract`, `client`, `server`, `app/android`,
  `app/web` with targets per §3 (empty "hello" per platform); slice packages created empty
  with a `package-info`-style README line each.
- Root `.editorconfig`, ktlint + detekt Gradle plugins wired into `check` (see §10); Kotest
  plugin and dependencies per §9; ArchUnit boundary spec in place from day one (it passes
  trivially on empty packages).
- GitHub Actions per `docs/CI.md`: `_build.yml` (reusable), `ci.yml` with the `quick`/`full`
  profiles and the PR-duplicate gate, `nightly.yml`; `release.yml` can be added in M7 but its
  version plumbing (`-Pversion`, `versionCode` derivation + test) is set up now. Branch
  protection on `main` with the required checks listed there. `renovate.json`.
- Aggregate Gradle tasks `check` (= quick) and `fullCheck` (= full minus Docker) so local and
  CI use the same definition of green.
- Tests: one trivial `FunSpec` per module and target (JVM, wasmJs, Android unit) so the
  pipeline proves each Kotest runner works, plus one JUnit 4 instrumented smoke test.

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
- Docker image (`server/Dockerfile`, jlink or distroless JRE, agent jar at `/otel/`);
  `deploy/compose` dev stack (Traefik forwardAuth + oauth2-proxy + Valkey + Keycloak with
  realm import incl. the optional Google identity provider + Postgres, `observability` profile
  with otel-lgtm);
  `deploy/k8s` Kustomize base + overlays (server, oauth2-proxy, Valkey, Keycloak, CNPG
  clusters, Traefik middleware/routes, secret placeholders); `docs/deploy.md` incl. the
  tunnel-only setup from §8.3, the Cloudflare rules from §8.4 and the first-run steps
  (register user, grant `gear-admin`).
- Tests: Testcontainers Postgres, in-test JWKS issuer, route tests, sync semantics tests,
  cross-user isolation tests (B never pulls or edits A's records; forged owner → `REJECTED`),
  migration-from-empty test, compose integration job for the proxy login path.

### M3 – Client slices: data (L)
- `client.core`: `AppDatabase` + drivers (Android/JVM/wasmJs), outbox, `SyncEngine` + handler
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

### M5 – Client slices: inspections and gearconfig UI (M)
- `client.inspections`: session creation with scope, wizard, answers → outcome → condition,
  resume, history composable exposed via `api` and embedded in item detail; dashboard counts
  driven by real data. `client.gearconfig`: admin screens for materials + questions
  (for YES_NO questions the admin picks the failing answer: yes, no or none).
- Tests: wizard flow UI tests, `InspectionRules.apply` integration via repository, admin gating.

### M6 – Scanning slice (M)
- `client.scanning`: CameraX + ML Kit text recognition, `TagScanner` expect/actual,
  candidate list, open item via `inventory.api`.
- Tests: `candidatesFromOcr` (contract) already covered; instrumented test with a synthetic
  bitmap containing a tag ID through the ML Kit pipeline; manual test protocol in docs.

### M7 – Hardening and release v1.0 (M)
- Offline shell for web (service worker), sync status UX (incl. "last sync id" for trace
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
- **Clubs / group-owned gear**: `Group(id, name)`, `GroupMember(groupId, userId, role:
  MEMBER|MANAGER)`. Items, kits and sessions with `owner = (GROUP, groupId)`; `AccessPolicy`
  grants read to members and write to managers (or members, configurable); pull scope adds the
  user's groups; tag IDs stay unique per owner so a club can have its own `A1`. No change to
  item tables is required because `owner_type`/`owner_id` exist from v1.
- **Attachments/photos**: `Attachment` entity, server disk/S3 storage, upload in outbox.
- **CSV import** with column mapping and preview.
- **Manufacturer code scanning**: Petzl marks its PPE with a Data Matrix code (looks similar to
  a QR code) that contains the individual serial number. Add ML Kit Barcode Scanning
  (on-device, supports Data Matrix and QR) next to the OCR in the `TagScanner` Android actual,
  and a nullable `manufacturerSerial` on `GearItem`. Scanning a known serial opens the item, an
  unknown one offers to create an item with the serial prefilled. The serial is stored in
  addition to the user's own `tagId` and does not replace it. Check during implementation what
  other manufacturers encode. Purely additive, so nothing needs to be prepared in v1.
- **Trip planning (multi-user)**: `Trip`, `TripMember`, `Team`, `GearRequirement(scope:
  INDIVIDUAL|TEAM|GROUP, category, constraints: attribute predicates e.g. rope.lengthM ≥ 60,
  quantity)`, `ItemAvailability(itemId, tripId)`. Matching in a new `contract.trips` slice: satisfy INDIVIDUAL per
  member from their own available items, TEAM per team from members' items, GROUP from anyone's
  surplus; output a fulfilment report and suggestions "ask <member> for <category> (has N
  spare)". Requires sharing records across owners → sync pull scope extends to trips the user
  is a member of, and per-record ACL on the server. Item visibility to other members limited to
  category/attributes/condition, never notes.
- Web JS fallback build if analytics/users show non-WasmGC browsers.
- **Reminders and push notifications** (planned, high priority after v1): notify users of
  inspections that are due soon, overdue, and items approaching their retire-by date.
  Designed as a new slice `reminders` (`contract.reminders`, `client.reminders`,
  `server.reminders`) in two phases:
  - **Phase R1 – local reminders on Android (no server involvement).** A daily `WorkManager`
    job runs `CheckRules.status()` over the local replica and posts a grouped notification
    ("3 items due for inspection, 1 overdue") that deep-links to the dashboard filtered by
    status, or to the item when it is a single one. Works offline, needs no new backend, and
    covers the primary use case (phone in the pocket). Web gets an in-app banner only, since a
    service worker cannot schedule anything itself.
  - **Phase R2 – server-sent push + e-mail digest.** A scheduler in `server.reminders` runs
    once per day per user at their local morning (user timezone from `UserSettings`), computes
    due/overdue/retire-soon items with the same contract rules, de-duplicates against a
    `notification_log(userId, itemId, kind, sentAt)` so each transition (due-soon → overdue →
    retire-due) notifies once, and sends through registered channels:
    - **Web Push** (VAPID, standard `Push API`) for the web app; the existing service worker
      gets a `push` handler; server side via a small Java Web Push library. Free, no vendor.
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
  - **Prepared in v1** so R1/R2 are additive: `UserSettings` is a synced entity with
    `dueSoonWindowDays`, `timezone` and `locale` (server needs them for R2); every screen has a
    stable deep-link route (`/app/items/<id>`, `/app/dashboard?status=OVERDUE`, Android
    `climbinggear://…`); the dashboard's due computation is a reusable `api` query
    (`InventoryQueries.dueItems(window)`) rather than screen-local code; the web service worker
    is written so a `push` event handler can be added without restructuring; `users` table
    keeps `timezone`/`locale` columns from the first migration.
  - Cost stays zero: FCM, Web Push and self-hosted ntfy are free; e-mail uses the existing SMTP.
  - Tests: due-transition logic and de-duplication are pure functions in `contract.reminders`
    (property-tested with fake clocks); senders are tested against fake transports; the
    Android WorkManager job with `WorkManagerTestInitHelper`.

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
2. Self-register two users via the Keycloak registration page, log in as user A from the web
   app (desktop browser) and from the Android app; both show an empty inventory and `synced`
   status. User B on another browser sees none of A's data at any point (also covered by a
   server test that pulls as B after A pushed).
   Google login (staging): a new user signs in with Google on web and Android and gets the same
   empty inventory on both. Signing in with a Google account whose address belongs to user A
   does not open A's inventory until A's ownership is confirmed; afterwards both logins lead to
   the same inventory.
3. On the phone, airplane mode: bulk-create 12 quickdraws `Q01`–`Q12`, create kit *Sport rack*,
   start an inspection session, finish 3 items. Disable airplane mode → sync → desktop browser
   shows the same data after pull-to-refresh.
4. Desktop: edit a rope's manufacture date to 11 years ago → status `RETIRE_DUE` on both
   clients; set condition WORN → next check moves closer.
5. Admin user edits a checklist question → non-admin client receives it on next sync; older
   inspections still show the original wording.
6. Scan a printed tag ID with the phone camera → item opens.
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
  entity (needed by the future reminder scheduler); the server default applies until set.
- Exact attribute schema per category (start with rope length/diameter, sling length, carabiner
  gate type, and extend by data, not code, if it grows).

# Climbing Gear Manager

An inventory for climbing gear. Every item carries a tag with a number. The app knows what each item is made of, when it
was last checked, when the next check is due and when it has to be retired. It runs on Android (also offline) and in
desktop browsers. The server is self-hosted.

The project is in early development. The plan is in [docs/PLAN.md](docs/PLAN.md), the build pipeline is described in
[docs/CI.md](docs/CI.md), and decisions are recorded in [docs/adr](docs/adr).

## Modules

| Module | Content |
|---|---|
| `core` | Ownership, sync messages, ids. No frameworks. |
| `contract` | Records and rules of every slice, shared by the apps and the server. |
| `client` | Local database, sync and user interface of the apps. |
| `server` | API and database, with Ktor and PostgreSQL. |
| `app/android`, `app/web` | Entry points of the two apps. |
| `build-logic` | Gradle setup shared by the modules. |

The code is split by feature ("slice") and not by technical layer. The README of each module lists its slices.

## Build

You need Java 21 and the Android SDK (`ANDROID_HOME`). Browser tests need Chrome.

```
./gradlew check          # linters and all unit tests
./gradlew fullCheck      # the same plus the Android, web and server builds
./gradlew ktlintFormat   # fix the formatting
scripts/ci/emulator-tests.sh   # tests on an Android emulator, needs KVM
```

```
./gradlew :server:run                             # server on http://localhost:8080
./gradlew :app:web:wasmJsBrowserDevelopmentRun    # web app with live reload
./gradlew :app:android:installDebug               # Android app on a connected device
```

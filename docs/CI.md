# CI and Release Workflows

Companion to `docs/PLAN.md` §9–§11. Describes exactly what GitHub Actions runs for each
event and how a release is cut and promoted. All workflows live in `.github/workflows/`.

> Decided 2026-12-29: the Kubernetes files live in the owner's own Flux repository. The jobs that
> validate or change `deploy/k8s` (`kustomize build`, `roll-staging`, `promote-prod`) therefore do not
> apply here until it is decided how that repository picks up new images.

## 1. Overview

| Event | Workflow | Purpose | Typical duration |
|---|---|---|---|
| Push to `feature/**`, `fix/**` (no PR yet) | `ci.yml` (`quick` profile) | Fast feedback: lint + all unit tests, no Docker, no emulator | ~6–8 min |
| Pull request → `main` | `ci.yml` (`full` profile) | Everything that must be green before merge (required checks) | ~15–20 min |
| Push to `main` (merge) | `ci.yml` (`full`) + `roll-staging` + `play-internal` jobs | Full validation, then publish `edge` image, roll staging, and upload the signed AAB to the Play **internal testing** track | ~22 min |
| Push to `main` or `feature/alpha-app` | `android-alpha.yml` | Signed APK and Play bundle (AAB) for the alpha test as artifacts, until the automatic Play upload exists | ~20 min |
| Tag `v*.*.*` | `release.yml` | Versioned image + APK, GitHub Release, staging rollout, prod promotion PR | ~25 min |
| Nightly 03:00 UTC | `nightly.yml` | Slow/flaky-prone jobs: Android emulator suite, full compose integration, dependency audit | ~30 min |
| Manual | `workflow_dispatch` on any of the above | Re-run with chosen profile | |

Principles:

- One reusable workflow `_build.yml` (`workflow_call`) contains all build/test jobs; `ci.yml`,
  `release.yml` and `nightly.yml` only decide *which* jobs run and what happens afterwards.
- Least-privilege `permissions:` per job; `GITHUB_TOKEN` only, except the Android signing
  keystore and a bot token for opening the prod promotion PR.
- The repository only allows actions from GitHub and `gradle/actions/*`. A workflow that uses any
  other action does not start at all (`startup_failure`), so test reports, the emulator and the
  check for Android changes are scripts in `scripts/ci/`, and so is publishing the image. The
  `play-internal` and release jobs below need the actions of Google and others: allow them in the repository settings
  when those jobs are added, or replace them with scripts.
- Actions are pinned to a commit SHA (Renovate updates the pins); the snippets below
  show version tags for readability. Write permissions go to the single job that needs them, not
  to the whole reusable workflow.
- `concurrency: { group: ci-${{ github.ref }}, cancel-in-progress: true }` for branches and
  PRs; never cancel on `main` or tags.
- Every job has `timeout-minutes`; Gradle uses `gradle/actions/setup-gradle` with the
  read-only cache on PRs and write on `main`; the image build needs no
  cache, because it only copies files.
- Tests publish JUnit XML; `scripts/ci/report-tests.py` turns failures into annotations on the PR
  and a job summary. Kover coverage XML is uploaded as an artifact and summarised
  in the job summary; no external coverage service.

## 2. Jobs in `_build.yml`

Inputs: `profile: quick | full`, `force_emulator: boolean`. Publishing the image is not part of this
workflow, so that only one job in `ci.yml` needs write access to packages (§3).

| Job | Runs on | quick | full | What it does |
|---|---|---|---|---|
| `lint` | ubuntu | ✓ | ✓ | `./gradlew ktlintCheck detekt` on all modules; also `kustomize build` for every overlay + `deploy/k8s/observability` piped through `kubeconform -strict`; `yamllint` on `deploy/`; `actionlint` on the workflows themselves |
| `test-jvm` | ubuntu | ✓ | ✓ | `./gradlew :core:jvmTest :contract:jvmTest :client:jvmTest :server:test -PexcludeTags=integration` — Kotest on JVM incl. ArchUnit specs, Room JVM tests, Compose UI tests on the JVM target; Testcontainers **is** available on ubuntu runners, so server tests that need Postgres run here too (they are fast, ~1 min) |
| `test-wasm` | ubuntu | ✓ | ✓ | `./gradlew :core:wasmJsTest :contract:wasmJsTest :client:wasmJsTest` in headless Chromium (Kotlin's Karma setup) |
| `test-android-unit` | ubuntu | ✓ | ✓ | `./gradlew :core:testAndroidHostTest :contract:testAndroidHostTest :client:testAndroidHostTest :app:android:testDebugUnitTest` |
| `build-android` | ubuntu | – | ✓ | `./gradlew :app:android:assembleDebug :app:android:lintDebug`; uploads the debug APK as artifact (14 days) |
| `build-web` | ubuntu | – | ✓ | `./gradlew :app:web:wasmJsBrowserDistribution`; fails if the wasm bundle exceeds the budget in `app/web/bundle-budget.json` (15.5 MB uncompressed, about 5.5 MB as a compressed download); uploads the distribution |
| `build-server` | ubuntu | – | ✓ | `./gradlew :server:installDist`; uploads the distribution. The web app is not part of it, the image adds it |
| `image` | ubuntu | – | ✓ | Packs the results of `build-server` and `build-web` with `server/Dockerfile` (`linux/amd64`, not pushed) and runs `scripts/ci/smoke-test-image.sh`: the image starts with an empty Postgres, answers on `/healthz` and `/readyz`, serves the web app under `/app/`, does not run as root and stops cleanly. The Dockerfile only copies files, so the arm64 image needs no emulation. The OTel agent jar is added with the observability work |
| `integration-compose` | ubuntu | – | ✓ | Starts `deploy/compose` with profile `ci` (Traefik, Keycloak with realm import, oauth2-proxy, Valkey, Postgres, otel-lgtm, and the just-built server image), adds `gear.localhost`/`auth.localhost` to `/etc/hosts`, waits for `/healthz`, then runs `./gradlew :server:test -PincludeTags=integration`: registers a user through Keycloak's admin API, asserts that a page request without a session is redirected to the Keycloak login (302, not 401), walks the browser login (HTTP client with cookie jar), asserts that `/api/v1/me` with the session cookie returns the user's roles (proves that the access token and not the ID token reaches the server), asserts 401 on `/api/v1/me` without session, 200 with an Android-style bearer token, does one `/sync/push` + `/sync/pull`, checks that the Keycloak login page offers Google and that the button redirects to `accounts.google.com` with the right redirect URI (dummy credentials, `GOOGLE_IDP_ENABLED=true` in profile `ci`; the redirect is not followed), then queries Tempo and Loki inside otel-lgtm for the trace and a log line with the same `trace_id`. Uploads compose logs on failure |
| `test-android-instrumented` | ubuntu (KVM) | – | PR: only when Android code, the database schema, the library versions or the build logic changed (`scripts/ci/android-changed.sh`); main: always | `scripts/ci/emulator-tests.sh` (API 34, x86_64) running `connectedDebugAndroidTest`: launch smoke test, scanner pipeline test with the synthetic bitmap |

Required status checks for the `main` branch protection rule: `lint`, `test-jvm`,
`test-wasm`, `test-android-unit`, `build-android`, `build-web`, `image`,
`integration-compose`. GitHub shows them with the name of the calling job in front, so the names to
enter are `build / lint`, `build / test-jvm` and so on. `test-android-instrumented` is required only when it ran (GitHub
treats a skipped job as passing when the check is listed by name and the job used `if:`).

Jobs are added with the code they test: `lint` and the test jobs in M0, the `build-*` jobs once
the modules build, `image` and `integration-compose` in M2, `play-internal` and `roll-staging`
once the Play app and the staging environment exist. A job becomes a required check when it is added.

## 3. `ci.yml`

```yaml
name: CI
on:
  push:
    branches: [main, 'feature/**', 'fix/**']
    paths-ignore: ['docs/**', '*.md', 'deploy/k8s/overlays/**']   # overlay bumps by CI must not retrigger
  pull_request:
    branches: [main]
  workflow_dispatch:
    inputs: { profile: { type: choice, options: [quick, full], default: full } }

concurrency:
  group: ci-${{ github.event.pull_request.number || github.ref }}
  cancel-in-progress: ${{ github.ref != 'refs/heads/main' }}

jobs:
  gate:
    # A branch push that already has an open PR is covered by the pull_request run; skip the
    # duplicate quick run. main and workflow_dispatch always proceed.
    runs-on: ubuntu-latest
    outputs: { run: ${{ steps.check.outputs.run }} }
    steps:
      - id: check
        env: { GH_TOKEN: ${{ github.token }} }
        run: |
          if [ "${{ github.event_name }}" != "push" ] || [ "${{ github.ref }}" = "refs/heads/main" ]; then
            echo run=true >> "$GITHUB_OUTPUT"; exit 0; fi
          n=$(gh pr list --repo "$GITHUB_REPOSITORY" --head "${GITHUB_REF_NAME}" --state open --json number --jq length)
          [ "$n" = "0" ] && echo run=true >> "$GITHUB_OUTPUT" || echo run=false >> "$GITHUB_OUTPUT"

  build:
    needs: gate
    if: needs.gate.outputs.run == 'true'
    uses: ./.github/workflows/_build.yml
    with:
      profile: ${{ inputs.profile || ((github.event_name == 'pull_request' || github.ref == 'refs/heads/main') && 'full') || 'quick' }}
    permissions: { contents: read }

  publish-image:                       # scripts/ci/publish-image.sh packs the same build results for amd64 and arm64 and pushes them
    needs: build
    if: github.ref == 'refs/heads/main' && github.event_name == 'push'
    permissions: { contents: read, packages: write }
    # tags: ghcr.io/${{ github.repository }}/server:edge and :main-${{ github.sha }}

  roll-staging:
    needs: publish-image
    if: github.ref == 'refs/heads/main' && github.event_name == 'push'
    runs-on: ubuntu-latest
    permissions: { contents: write }
    steps:
      - uses: actions/checkout@v7
      - run: |
          cd deploy/k8s/overlays/staging
          kustomize edit set image ghcr.io/${{ github.repository }}/server=ghcr.io/${{ github.repository }}/server:main-${{ github.sha }}
          git config user.name "github-actions[bot]"
          git config user.email "41898282+github-actions[bot]@users.noreply.github.com"
          git commit -am "Roll staging to main-${{ github.sha }}"
          git push --force origin HEAD:deploy/staging   # always main + one commit; main itself is never pushed to

  play-internal:
    needs: build
    if: github.ref == 'refs/heads/main' && github.event_name == 'push'
    runs-on: ubuntu-latest
    timeout-minutes: 20
    permissions: { contents: read, id-token: write }     # id-token for GCP workload identity
    environment: play-internal                            # holds the keystore secrets + WIF variables
    steps:
      - uses: actions/checkout@v7
        with: { fetch-depth: 0 }                          # versionCode/versionName need git history
      - uses: actions/setup-java@v6
        with: { distribution: temurin, java-version: 21 }
      - uses: gradle/actions/setup-gradle@v6
      - id: auth
        uses: google-github-actions/auth@v3
        with:
          workload_identity_provider: ${{ vars.GCP_WIF_PROVIDER }}   # projects/…/locations/global/workloadIdentityPools/…/providers/…
          service_account: ${{ vars.PLAY_PUBLISHER_SA }}            # SA with "Release manager" on the Play app
      - run: echo "$ANDROID_KEYSTORE_B64" | base64 -d > "$RUNNER_TEMP/upload.jks"
        env: { ANDROID_KEYSTORE_B64: ${{ secrets.ANDROID_KEYSTORE_B64 }} }
      - run: ./gradlew :app:android:publishBundle --track internal
        env:
          ANDROID_KEYSTORE_PATH: ${{ runner.temp }}/upload.jks
          ANDROID_KEYSTORE_PASSWORD: ${{ secrets.ANDROID_KEYSTORE_PASSWORD }}
          # GOOGLE_APPLICATION_CREDENTIALS is exported by the auth step; GPP picks it up as ADC
```

`play-internal` details:

- **Tooling:** Gradle Play Publisher (`com.github.triplet.play`) configured in `app/android`
  with `useApplicationDefaultCredentials = true`, `defaultToAppBundles = true`,
  `track = "internal"`, `releaseStatus = COMPLETED`, `releaseName` = the build's
  `versionName`. No service-account key exists anywhere: `google-github-actions/auth`
  exchanges the workflow's OIDC token through workload identity federation and writes an
  external-account credential file that Google's Java auth library reads as Application
  Default Credentials. Impersonation is done by the auth step, so GPP needs no
  `impersonateServiceAccount`.
- **Versioning (shared with releases):** `versionCode = 2 × git rev-list --count HEAD` on
  `main`, plus 1 for a build from a release tag (strictly increasing, which Play requires; the tag
  build of a commit must not reuse the code that its `main` build already uploaded, Play rejects that), `versionName = git describe --tags --always`
  (e.g. `v0.3.0-14-gabc123` on main, exactly `1.2.0` on a release tag). Both come from the
  `versioning.gradle.kts` convention plugin; the same commit always yields the same numbers,
  and a release tagged on `main` naturally gets a higher code than every earlier internal build.
- **Alpha test:** until this job exists, `android-alpha.yml` builds a signed APK and a signed AAB in the same
  `play-internal` environment, after the full build including the emulator tests. Both have the same key and the same
  numbers, so each build updates the one before and keeps its data. Android refuses a lower `versionCode`: merge the
  alpha branch with a merge commit, because a squash merge makes the commit count of `main` smaller than that of the
  branch. The AAB is for uploading to the Play Console by hand. Enrol this key as the app signing key before the first
  upload; otherwise Play builds cannot update the alpha app.
- **Runs after** the `full` build succeeded, in parallel with `roll-staging`. It builds
  `bundleRelease` again with release signing rather than reusing the debug APK from CI.
- **Internal track only.** Testers on the internal list get the build within minutes with no
  Play review. Promotion to closed/open testing or production is a manual Play Console action
  (or, later, `./gradlew promoteArtifact --from-track internal --promote-track production`
  in the release workflow, once that is wanted).
- **Failure isolation:** a Play upload failure (API outage, duplicate versionCode after a
  history rewrite) does not fail the CI run's required checks and does not block
  `roll-staging`; it surfaces as a failed job on `main` and the tracking issue from
  `nightly.yml` picks it up if it persists.
- **One-time bootstrap (manual, documented in `docs/deploy.md`):** create the app in the Play
  Console with the existing verified developer account, enrol the existing key in Play App Signing, upload the
  very first AAB by hand (the Publisher API cannot create the first release of a new app),
  create the internal tester list, grant the workload-identity service account access to the
  app in *Users and permissions* (Release to testing tracks), and set the `GCP_WIF_PROVIDER`
  and `PLAY_PUBLISHER_SA` repository variables. The GCP side (pool, provider, attribute
  conditions on repository and ref) is already set up by the owner and is not described here.

Behaviour per event:

- **Push to a `feature/**` or `fix/**` branch without an open PR**: `quick` profile. Lint and
  every unit-test target, roughly 6–8 minutes. No image, no emulator, no compose. A second push
  cancels the running one. Once a PR is open, the `gate` job skips the push run so each commit
  is tested exactly once (by the PR run).
- **Pull request to `main`**: `full` profile. Everything in §2. The image is built and
  tested but not pushed; the compose job will build it again from the same artifacts. The debug APK and web distribution are
  attached as artifacts so a reviewer can install/try the branch. Emulator tests only when
  Android code changed.
- **Push to `main`** (merge commit): `full` profile again on the merge commit (the PR ran on
  the merge-preview ref; this catches merge skew), image pushed as `edge` and `main-<sha>`
  for both architectures, then `roll-staging` pins the new image tag in the staging
  overlay and force-pushes the result to the unprotected branch `deploy/staging`, which is always
  `main` plus one commit. GitOps (Flux or Argo) watches that branch for staging. CI never pushes
  to the protected `main`, so its tip is always a commit that ran CI and release tags pass `validate`.
- **Docs-only changes** skip CI entirely (`paths-ignore`); a PR that touches only docs still
  gets the required checks satisfied through the normal PR run, which has no path
  filter.

## 4. `release.yml`

Trigger: push of a tag matching `v[0-9]+.[0-9]+.[0-9]+` or `v…-rc.[0-9]+`. Tags are created
by a maintainer on a `main` commit that already passed CI (`git tag -a v1.2.0 -m "Release 1.2.0"`).

Jobs, in order:

1. **`validate`** – tag is on `main`'s history (`git merge-base --is-ancestor`), `CHANGELOG.md`
   has a `## [1.2.0]` section, the tag's commit has a successful `CI` run (queried via
   `gh run list --commit`). It also fails if the commit already
   has another release tag: both would get the same `versionCode`, so a release needs a commit after its last release
   candidate (the changelog entry provides one). Fails fast otherwise; nothing is published.
2. **`build`** – `_build.yml` with `profile: full`, then a publish job as in §3 with the tags
   `server:v1.2.0`, `server:1.2`, and `server:latest` (the `latest` and `1.2` moving tags only
   for non-rc releases). Gradle gets `-Pversion=1.2.0`; the version is baked into
   `service.version` for OTLP resource attributes, the `/healthz` payload and the web app's
   about screen.
3. **`android-release`** – `./gradlew :app:android:assembleRelease :app:android:publishBundle --track internal`
   with the upload keystore from secrets (`ANDROID_KEYSTORE_B64`, `ANDROID_KEYSTORE_PASSWORD`) and the same workload-identity auth step as
   `play-internal`. `versionName = 1.2.0` (from the tag via `git describe`),
   `versionCode = 2 × commit count + 1` (see the versioning note in §3). Produces
   `climbing-gear-1.2.0.apk` (attached to the GitHub Release) and the AAB, which is uploaded to
   the Play internal track with release name `1.2.0`; promotion to production in Play is a
   manual console step for now. Release candidates (`-rc`) upload to internal as well.
4. **`sbom-and-sign`** – `anchore/sbom-action` generates an SPDX SBOM for the image;
   `cosign sign` (keyless, GitHub OIDC) signs the image and attaches the SBOM as an
   attestation. Optional but cheap; the k8s overlays can later enforce signatures with
   Kyverno/policy-controller if the cluster gets one.
5. **`github-release`** – `softprops/action-gh-release` creates the release from the
   `CHANGELOG.md` section, attaches the APK, `SHA256SUMS`, and the web distribution as a
   zip (useful for hosting the app elsewhere). `prerelease: true` for `-rc` tags.
6. **`roll-staging`** – same as in `ci.yml` but with the `v1.2.0` image tag.
7. **`promote-prod`** – for non-rc tags only: opens a pull request that updates
   `deploy/k8s/overlays/prod/kustomization.yaml` to `server:v1.2.0`, titled
   `Promote v1.2.0 to prod`, body = changelog section + link to the staging rollout run.
   Merging that PR is the production deployment (GitOps sync). This keeps prod changes
   reviewable and gives a natural place to wait for a staging smoke test. Uses
   `peter-evans/create-pull-request` with a fine-grained bot token (`RELEASE_BOT_TOKEN`) so
   the PR triggers CI (PRs opened with `GITHUB_TOKEN` do not).

Rollback: revert the promotion PR (GitOps rolls back the image) or re-run `promote-prod` via
`workflow_dispatch` with an older tag. Database migrations are forward-only (Flyway); a
release that ships a migration documents in the changelog whether the previous image is
still compatible with the new schema (expand/contract pattern is the default for column
changes).

Versioning: the Android `versionCode`/`versionName` derivation and the Gradle `-Pversion`
flow live in the convention plugin `versioning.gradle.kts`, with a unit test covering: the
code of a tag build (the tag name comes from `GITHUB_REF_NAME`) is exactly one higher than the code of the `main` build of the same commit, `git describe` on a tag yields the bare version, on a
non-tagged commit yields `<tag>-<n>-g<sha>`, and a shallow checkout fails fast with a clear
message (CI uses `fetch-depth: 0`).

## 5. `nightly.yml`

Runs at 03:00 UTC on `main` and on `workflow_dispatch`:

- `_build.yml` with `profile: full` plus the emulator job forced on, against the current
  `main`; failures open (or update) a single issue labelled `nightly-failure` so flakiness is visible without blocking PRs.
- Dependency audit: `gradle/actions/dependency-submission` feeds the Gradle dependency graph
  to GitHub so Dependabot alerts cover the JVM/KMP dependencies (free for public repos);
  CodeQL (Kotlin) as a separate weekly `codeql.yml`, also free on public repos, follows once it supports the Kotlin
  version in use.
- Docker base image freshness (later): the base image is pinned by digest. Renovate raises the
  digest, and merging that change publishes an image with the OS patches.

Dependency updates themselves come from **Renovate** (`renovate.json` in the repo, GitHub
app), grouped: Kotlin/Compose/KSP as one group, AndroidX as one, OpenTelemetry as one,
GitHub Actions weekly. AGP is held at 9.4.x and Gradle at 9.8.x (`docs/PLAN.md` §2).
Renovate PRs run the normal PR profile.

## 6. Secrets and permissions

| Secret | Used by | Notes |
|---|---|---|
| `GITHUB_TOKEN` (automatic) | all | GHCR push, release creation, artifacts, check annotations |
| `ANDROID_KEYSTORE_B64`, `ANDROID_KEYSTORE_PASSWORD` | `android-alpha`, `play-internal`, `android-release` | PKCS12 keystore with one key, alias `upload`, same password for both; also the app signing key of the alpha builds; generated once, backed up outside GitHub; stored in the `play-internal` environment |
| `GCP_WIF_PROVIDER`, `PLAY_PUBLISHER_SA` (repository **variables**, not secrets) | `play-internal`, `android-release` | Workload identity provider resource name and the service account to impersonate; the job's OIDC token (`id-token: write`) is exchanged at runtime, no key material |
| `RELEASE_BOT_TOKEN` | `promote-prod` | Fine-grained PAT (contents + pull-requests on this repo) so the promotion PR triggers CI |
| `CACHE_ENCRYPTION_KEY` | all build jobs | Encrypts Gradle's configuration cache; without it only that part is not cached. Passed to `_build.yml` by name, so later secrets do not reach the build jobs |
| none | `roll-staging` | Pushes to the unprotected `deploy/staging` branch with `GITHUB_TOKEN`, never to `main` |

No cluster credentials exist in GitHub. Deployment is pull-based through GitOps; CI only
edits kustomization files.

## 7. Cost: zero, and how it stays that way

Hard requirement: the build and deployment pipeline must not cost anything. This assumes the
repository is **public** (open source). Everything below is free for public repos; the
"private" column shows what would break the requirement if the repo were ever made private.

| Service | Used for | Public repo | Private repo |
|---|---|---|---|
| GitHub Actions, standard hosted runners (`ubuntu-latest`, `ubuntu-24.04-arm`) | all jobs | Unlimited minutes | 2 000 min/month, then paid |
| KVM on Linux hosted runners | Android emulator job | Free (nested virtualisation is enabled on standard runners) | same |
| GitHub arm64 hosted runners | not used yet; the arm64 image is only packed, not run | Free for public repos | paid |
| GitHub Container Registry (GHCR) | server images | Free storage + bandwidth for public packages | 500 MB / 1 GB quota, then paid |
| Actions artifacts + cache | APKs, distributions, Gradle/Docker cache | Free for public repos; cache capped at 10 GB per repo (eviction, not billing) | storage quota |
| `gradle/actions` v6 caching | Gradle cache | Free for public repos (closed-source component; `cache-provider: basic` is the open-source option) | Free preview; `basic` stays free |
| Sigstore / cosign keyless | image signing | Free | free |
| anchore sbom-action (syft) | SBOM | Free | free |
| Renovate (Mend GitHub app) or Dependabot | dependency PRs | Free for open source | Renovate free; Dependabot free |
| GitHub dependency submission + Dependabot alerts, CodeQL | vulnerability alerts | Free for public repos | CodeQL requires GHAS (paid) |
| Testcontainers | Postgres in server tests | Free (Docker on the runner) | free |
| GitHub Releases | APK/web distribution download | Free, unlimited for public repos | free |
| Branch protection / rulesets with required checks | merge gate | Free on public repos | requires Team/Pro plan |

Rules that keep it free:

- **No larger runners, no paid runner labels** anywhere in the workflows (`actionlint` plus a
  small workflow-lint script fail the build if a `runs-on` is not in the allow-list
  `ubuntu-latest`, `ubuntu-24.04-arm`).
- **Docker Hub rate limits** are the one realistic way CI breaks for free: anonymous pulls are
  limited per IP and hosted runners share IPs. Amazon's mirror of the official images
  (`public.ecr.aws/docker/library`) limits downloads per address too, which failed a build on
  `main` on 2026-12-29. Mitigations, all free:
  1. The image scripts try Amazon, Google's mirror and Docker Hub in turn
     (`scripts/ci/registries.sh`). This covers Postgres and the server's base image.
  2. The server tests run without Testcontainers' cleanup container
     (`TESTCONTAINERS_RYUK_DISABLED`), which exists only on Docker Hub. The runner is thrown
     away after the job, so nothing needs cleaning up.
  3. Images with their own registry come from there: Keycloak and oauth2-proxy from `quay.io`,
     Valkey from `ghcr.io/valkey-io/valkey`.
  4. Not set up yet: a free Docker Hub login (`DOCKERHUB_USERNAME`/`DOCKERHUB_TOKEN`), needed
     once a job uses something that is only on Docker Hub (`grafana/otel-lgtm`).

  One pull has no fallback: `docker buildx create` fetches BuildKit from Docker Hub once for
  each publish.
- **No third-party SaaS with metered tiers** (no Codecov, no Sonar, no Sentry in CI, no
  Grafana Cloud). Coverage and test reports stay in job summaries and artifacts.
- **Artifact retention** is 14 days for PR artifacts and 90 days for release artifacts, so
  storage never becomes a reason to reconsider (it is free for public repos regardless).
- **Fallback if GitHub ever changes free limits**: `actions-runner-controller` in the existing
  k3s cluster provides self-hosted runners at no extra cost; the workflows only need
  `runs-on` changed, which is why it is centralised in one `_build.yml` and the allow-list.

Explicitly out of scope of this rule, as agreed: the server hosting itself (k3s, Cloudflare,
Grafana), which exists already. The Play developer account already exists and is verified;
the Play Developer API, workload identity federation and the STS token exchange are free, so
Play uploads add no cost. The APK is additionally attached to GitHub Releases for users who
do not use Play.

## 8. Local equivalents

Everything CI runs is a Gradle task or a script under `scripts/` so it can be run locally:

```
./gradlew check                      # lint + JVM + wasm + Android unit tests (= quick profile)
./gradlew fullCheck                   # + assembleDebug, lint, wasm distribution, installDist (= full minus Docker/compose)
scripts/ci/integration-compose.sh     # builds the image, starts deploy/compose --profile ci, runs the integration tag
scripts/ci/smoke-test-image.sh IMAGE  # starts a built server image with an empty database
scripts/ci/validate-manifests.sh      # kustomize build + kubeconform for all overlays
```

`fullCheck` is an aggregate task defined in the root build; CI calls the same task names so
there is one definition of "green".

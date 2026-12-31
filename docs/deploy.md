# Deployment guide

For whoever writes the Kubernetes and Flux files for the alpha. Those files live in the cluster's
own GitOps repository, not here. This repository supplies the server image and the Keycloak
realm file. The background is in `docs/PLAN.md` §8. §8 of this guide lists where the alpha differs.

Markers: **[tested]** ran locally on 2026-12-29 with the versions below, with Traefik's file
provider instead of Kubernetes objects and a stand-in for Cloudflare.

The alpha must do three things: log in on the web and on Android, add gear, mark it as checked.
The data must survive restarts and updates. It is meant to be kept, so treat it as real data.

## 1. Placeholders

| Placeholder | Meaning |
|---|---|
| `APP_HOST` | Public host of the app: `gear.floribe2000.com` |
| `AUTH_HOST` | Public host of Keycloak: `auth.floribe2000.com`. Check first that nothing else uses it |
| `ISSUER` | `https://AUTH_HOST/realms/gear` |

The Android app has both hosts built in. Changing them later means a new app build. **Never change
`ISSUER` once there is real data:** the server ties accounts to it, so every user would get a new, empty
account.

## 2. Request flow

```
browser / Android → Cloudflare (TLS) → tunnel → Traefik (plain HTTP)
  APP_HOST   /oauth2/{start,callback,sign_in,sign_out}  → oauth2-proxy:4180   no forwardAuth
  APP_HOST   everything else                            → server:8080         forwardAuth → oauth2-proxy
  AUTH_HOST  /realms/gear/*, /resources/*               → keycloak:8080       no forwardAuth
  AUTH_HOST  /realms/gear/account*, everything else     → no route (404)
```

Traefik rules that do this:

```
Host(`APP_HOST`) && PathRegexp(`^/oauth2/(start|callback|sign_in|sign_out)$`)
Host(`APP_HOST`)                                     # lower priority than the rule above
Host(`AUTH_HOST`) && (PathPrefix(`/realms/gear/`) || PathPrefix(`/resources/`)) && !PathPrefix(`/realms/gear/account`)
```

- The server only accepts `Authorization: Bearer <access token>`. oauth2-proxy turns the browser's
  session cookie into that header, and Traefik copies it to the request. Android sends its own token.
- Do not publish the rest of `/oauth2/`: `/oauth2/auth` answers with the access token in a header,
  which would hand it to JavaScript in the browser.
- Never route `/admin` or `/realms/master` of `AUTH_HOST` publicly. The account pages stay closed
  while there is no mail server, because a user who changes the mail address there is locked out.
- The tunnel must be the only way in. Every Service here is `ClusterIP`, but k3s publishes its Traefik
  on ports 80 and 443 of every node by default: make that Service `ClusterIP`, or LAN-only if other
  workloads need it. No DNS record may contain a host address (`docs/PLAN.md` §8.3).

## 3. Components

| Component | Image | Port | Storage |
|---|---|---|---|
| server | `ghcr.io/floribe2000/climbing-gear-manager/server`, see §9 | 8080 **[tested]** | none |
| oauth2-proxy | `quay.io/oauth2-proxy/oauth2-proxy:v7.15.6` | 4180 | none |
| Valkey | `ghcr.io/valkey-io/valkey:9.2.2` | 6379 | none; a restart signs web users out |
| Keycloak | `quay.io/keycloak/keycloak:26.8.4` | 8080, health on 9000 | its database |
| Postgres for the app | PostgreSQL 18, database `gear` | 5432 | persistent volume |
| Postgres for Keycloak | PostgreSQL 18, database `keycloak` | 5432 | persistent volume |

The plan uses CloudNativePG (1.31) with one `Cluster` per database. One instance each is enough for
the alpha. Without the operator, one plain PostgreSQL 18 StatefulSet with two databases also works;
the official `postgres:18` image needs its volume at `/var/lib/postgresql`, not at `…/data`.

Protect the data: annotate the database objects and the namespace with
`kustomize.toolkit.fluxcd.io/prune: disabled`, and use a volume with reclaim policy `Retain`.
Back up both databases to S3-compatible storage on hardware outside the cluster (CloudNativePG: Barman
Cloud plugin plus `ScheduledBackup`) and try one restore. If that is not ready in time, take a
`pg_dump` of both databases before every update and keep it off the cluster.

One replica of everything is enough. Keycloak used about 0.8 GiB of memory in the local test, so
give it a limit of at least 1.25 GiB. The server used about 0.2 GiB; a limit of 768 MiB is enough.

## 4. Configuration

**S** marks secrets. Create them in the cluster with the tooling it already uses, never in a public
repository.

### server **[tested]**

| Variable | Value |
|---|---|
| `DATABASE_URL` **S** | JDBC URL with credentials: `jdbc:postgresql://HOST:5432/gear?user=…&password=…`. CloudNativePG provides it as key `jdbc-uri` in the Secret `<cluster>-app` |
| `OIDC_ISSUER` | `ISSUER`, exactly, without a trailing slash |
| `OIDC_AUDIENCE` | `gear-api` |
| `PORT` | `8080` |
| `LOG_LEVEL` | `INFO` |

The server migrates its database at startup, and exits if it cannot reach the database, so that Kubernetes
restarts it. It runs as user 10001 and works with a read-only root file system plus an `emptyDir` at
`/tmp`. The alpha image contains no OpenTelemetry agent, so the
`OTEL_*` variables from the plan are not needed.

### Keycloak **[tested]**

Arguments: `start --import-realm`. Mount `deploy/keycloak/realm-export.json` from this repository as
`/opt/keycloak/data/import/gear-realm.json` from a ConfigMap. Copy the file into the GitOps repository;
it is only read once, so the copy cannot go stale. It contains no secrets, Keycloak fills the `${…}`
placeholders from the variables below.

**Flux must not touch these placeholders.** If the Flux `Kustomization` uses `postBuild` substitution,
it fails on this file or replaces the placeholders itself. Annotate the ConfigMap with
`kustomize.toolkit.fluxcd.io/substitute: disabled`.

| Variable | Value |
|---|---|
| `KC_DB` | `postgres` |
| `KC_DB_URL` | `jdbc:postgresql://HOST:5432/keycloak` |
| `KC_DB_USERNAME`, `KC_DB_PASSWORD` **S** | database login |
| `KC_HOSTNAME` | `https://AUTH_HOST` |
| `KC_HTTP_ENABLED` | `true` |
| `KC_PROXY_HEADERS` | `xforwarded` |
| `KC_HEALTH_ENABLED` | `true` |
| `KC_BOOTSTRAP_ADMIN_USERNAME`, `KC_BOOTSTRAP_ADMIN_PASSWORD` **S** | first admin, only read when the database is empty |
| `GEAR_APP_URL` | `https://APP_HOST` |
| `GEAR_WEB_CLIENT_SECRET` **S** | random, the same value as in oauth2-proxy |
| `GEAR_SMTP_ENABLED` | optional, `true` once there is a mail server that needs a login. Then also set `GEAR_SMTP_HOST`, `GEAR_SMTP_PORT` (587), `GEAR_SMTP_FROM`, `GEAR_SMTP_USER`, `GEAR_SMTP_PASSWORD` **S**, `GEAR_SMTP_STARTTLS` (true), `GEAR_SMTP_SSL` (false) |

The import runs only while the realm `gear` does not exist. Later changes to the file or to the
`GEAR_*` variables, including a new client secret or mail settings, have **no effect** on an existing
realm and must be made with `kcadm.sh` (§6). Set `GEAR_WEB_CLIENT_SECRET` and `GEAR_APP_URL` before
the first start: Keycloak does not start without the URL, and without the secret it silently uses the
placeholder text itself as the secret, which is public.

To change the client secret later, log in as in §6, run the commands below, update both Secrets and
restart oauth2-proxy.

```bash
ID=$($K get clients $C -r gear -q clientId=gear-web --fields id --format csv --noquotes)
$K update clients/$ID $C -r gear -s secret=NEW
```

### oauth2-proxy **[tested]**

It must forward the *access token*. The usual `--set-authorization-header` sends the ID token, which
the server rejects, so the header needs the structured "alpha" config file. Its format can change
between minor releases, so pin the version.

`--alpha-config` file (ConfigMap):

```yaml
server:
  bindAddress: 0.0.0.0:4180
upstreamConfig:
  upstreams:
    - id: static
      path: /
      static: true
      staticCode: 202
injectResponseHeaders:
  - name: Authorization
    values:
      - claimSource:
          claim: access_token
          prefix: "Bearer "
providers:
  - id: keycloak
    provider: keycloak-oidc
    clientID: gear-web
    clientSecretFile: /secrets/client-secret   # same value as GEAR_WEB_CLIENT_SECRET, no trailing newline
    code_challenge_method: S256
    scope: openid profile email
    oidcConfig:
      issuerURL: ISSUER
      emailClaim: email
      groupsClaim: groups
      userIDClaim: sub
      audienceClaims: [aud]
      insecureSkipNonce: false
```

Arguments:

```
--alpha-config=/config/oauth2-proxy.yaml
--reverse-proxy=true
--trusted-proxy-ip=TRAEFIK_POD_CIDR
--request-logging=false
--redirect-url=https://APP_HOST/oauth2/callback
--email-domain=*
--api-route=^/api/
--skip-jwt-bearer-tokens=true
--extra-jwt-issuers=ISSUER=gear-api
--session-store-type=redis
--redis-connection-url=redis://valkey:6379
--cookie-secure=true
--cookie-samesite=lax
--cookie-refresh=4m
--cookie-expire=720h
--whitelist-domain=APP_HOST
--whitelist-domain=AUTH_HOST
--skip-provider-button=true
```

`OAUTH2_PROXY_COOKIE_SECRET` **S**: 32 random characters (`openssl rand -hex 16`).
`--request-logging=false` keeps mail addresses out of the logs. `--email-domain=*` is safe here because
only accounts created by the admin exist. A NetworkPolicy that lets only oauth2-proxy reach Valkey is
worthwhile, because Valkey has no password and holds the sessions.

### Traefik **[tested]**

- forwardAuth middleware for the server route: address `http://oauth2-proxy:4180/` (the root, **not**
  `/oauth2/auth`, which never redirects to the login), `trustForwardHeader: true`,
  `authResponseHeaders: [Authorization]`.
- `X-Forwarded-Proto` must be `https` when requests reach oauth2-proxy and Keycloak, but Traefik
  drops this header from senders it doesn't trust. Either add the cloudflared pod network to
  `forwardedHeaders.trustedIPs` of the entrypoint, or put a `headers` middleware with
  `customRequestHeaders: {X-Forwarded-Proto: https}` **first** on all three routes. The second way
  leaves the shared Traefik configuration alone, but logs show the tunnel's address instead of the
  visitor's.
- The entrypoint that the tunnel uses must not redirect to HTTPS, that would loop.

### Cloudflare

- Two public hostnames on the existing tunnel, `APP_HOST` and `AUTH_HOST`, both to Traefik's
  in-cluster Service over HTTP.
- Turn on "Always Use HTTPS" for both hosts. Nothing behind Cloudflare can notice a plain-HTTP visitor.
- No challenge for `/api/*` on `APP_HOST`, and on `AUTH_HOST` none for `/realms/gear/.well-known/*` and
  `/realms/gear/protocol/openid-connect/{token,certs,userinfo,logout}`: Android, oauth2-proxy and the
  server call them without a browser. Bot Fight Mode on the free plan has no exceptions, so turn it off.
- No caching for `/api/*` and `/oauth2/*`.

oauth2-proxy fetches `ISSUER/.well-known/openid-configuration` and the signing keys through the public
address, and the server fetches `ISSUER/protocol/openid-connect/certs`, so their pods need DNS and
outbound HTTPS to it.

## 5. Health checks

| Component | Readiness | Liveness |
|---|---|---|
| server **[tested]** | `GET /readyz` on 8080 (checks the database) | `GET /healthz` on 8080 |
| oauth2-proxy | `GET /ready` on 4180 | `GET /ping` on 4180 |
| Keycloak | `GET /health/ready` on 9000 | `GET /health/live` on 9000; allow several minutes with a startup probe |
| Valkey | TCP 6379 | TCP 6379 |

**Start order:** databases → Keycloak → its public route works → oauth2-proxy and server.
oauth2-proxy exits while the issuer is unreachable and recovers through restarts, so a crash loop
before Keycloak is reachable from outside is normal.

## 6. Users **[tested]**

Self-registration is off. The admin console cannot be used with the routes above, because its login
page is on the blocked `/realms/master` path. Create accounts inside the Keycloak pod, which has the
admin login in its environment (use the pod's shell, so that no password ends up in your history):

```bash
K=/opt/keycloak/bin/kcadm.sh; C="--config /tmp/kcadm"
KC_CLI_PASSWORD="$KC_BOOTSTRAP_ADMIN_PASSWORD" $K config credentials $C \
  --server http://localhost:8080 --realm master --user "$KC_BOOTSTRAP_ADMIN_USERNAME"
$K create users $C -r gear -s username=NAME -s email=MAIL -s firstName=FIRST -s lastName=LAST \
  -s emailVerified=true -s enabled=true
$K set-password $C -r gear --username NAME --temporary      # asks for the password
$K add-roles $C -r gear --uusername NAME --rolename gear-admin   # only for admins
rm /tmp/kcadm
```

`emailVerified=true` is required: without it Keycloak wants to send a verification mail at the login,
which fails with an error page while there is no mail server. The user picks an own password at the first
login, with at least 12 characters. The temporary one must follow the same rule.

## 7. Check that it works

```bash
curl -sI https://APP_HOST/ | grep -i ^location        # → https://AUTH_HOST/realms/gear/protocol/openid-connect/auth?…
curl -so /dev/null -w '%{http_code}\n' https://APP_HOST/api/v1/me       # 401
curl -s https://AUTH_HOST/realms/gear/.well-known/openid-configuration | grep -o '"issuer":"[^"]*"'   # ISSUER
curl -so /dev/null -w '%{http_code}\n' https://AUTH_HOST/admin/         # 404
curl -so /dev/null -w '%{http_code}\n' https://AUTH_HOST/realms/master/ # 404
curl -so /dev/null -w '%{http_code}\n' https://AUTH_HOST/realms/gear/account/ # 404
```

From outside the network, also scan the internet connection of the hosts (IPv4 and IPv6): no open
port may lead to the cluster.

Signing out on the web shows Keycloak's page "Do you want to log out?". That is expected, one click there
finishes it.

Then in a browser: log in, open `https://APP_HOST/api/v1/me` (shows the user), add an item, mark it
as checked. Wait six minutes and reload, which proves the token refresh. Log in on Android with the
same account and look for the item. Finally delete the server, database and Keycloak pods, wait until
they are back, and check that the item and the login still work.

| Symptom | Likely cause |
|---|---|
| Flux reports a substitution error | the realm ConfigMap lacks the `substitute: disabled` annotation (§4) |
| `/api/` answers 503 to a signed-in user | the server cannot reach `ISSUER/protocol/openid-connect/certs` |
| Endless redirects | HTTPS redirect on the tunnel's entrypoint, or `X-Forwarded-Proto` is `http` |
| "Invalid parameter: redirect_uri" | `GEAR_APP_URL` was wrong at the first import |
| Keycloak shows an error page right after the password | the user was created without `emailVerified=true` |
| oauth2-proxy answers 500 after the login | client secrets differ, for example by a trailing newline |
| Login works, `/api/` answers 401 | the ID token is forwarded instead of the access token, or `OIDC_ISSUER` / `OIDC_AUDIENCE` differ |
| Android gets HTML or 403 | a Cloudflare challenge |

## 8. Differences from the plan

- **No mail server at first.** The plan wants one from the first deployment. Until then the admin vouches
  for each address and sets passwords. Verify the addresses before Google login is switched on, because
  linking accounts relies on them.
- **Accounts are managed with `kcadm.sh`**, not in the admin console.
- **`/oauth2/` is only partly public**, and the account pages are closed (§2).
- **oauth2-proxy** also allows redirects to `AUTH_HOST`, which logging out needs, and has neither
  `cookie_domains` (a cookie for exactly `APP_HOST` is stricter) nor a `/healthz` exception (probes
  reach the server directly).
- **Left out:** Google login, Android App Links (`assetlinks.json`), OpenTelemetry, a
  staging copy, and automatic promotion. Google login must later be added to the running realm with
  `kcadm.sh`, because the import runs only once.

## 9. Server image

`ghcr.io/floribe2000/climbing-gear-manager/server`, for amd64 and arm64. GitHub Actions publishes it after
every push to `main` whose checks are green, tagged `main-<commit sha>` and `edge`. Pushes that only change
documentation publish nothing.

Deploy the `main-<commit sha>` tag, so that Flux sees each update and you always know which version runs.
The sha says nothing about the order of builds, so Flux image automation cannot sort these tags. Update the
tag by hand for the alpha.

Each image carries a list of its packages and libraries (SBOM), for example to look up a vulnerable version:
`docker buildx imagetools inspect <image> --format '{{json .SBOM}}'`.

The package is public, so the cluster needs no pull secret. The first published version is
`main-0507188e911e47d14a1ad5c0bb1b4ffabf762db2` (2026-12-29).

**Updates:** update the server before the Android app, because an older server drops fields it does not
know. Going back to an older image is only safe if the newer one brought no database migration and no new
kinds of values (`server/README.md`), so take a backup before each update.

**After restoring a database backup,** delete the app's data on every phone and sign in again. Changes that
were not synchronised yet are lost. The web app needs nothing.

The image contains the web app, served under `/app/`, with `/` redirecting there.

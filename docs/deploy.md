# Deployment guide

For whoever writes the Kubernetes and Flux files for the alpha. Those files live in the cluster's
own GitOps repository, not here. This repository supplies the server image and the Keycloak
realm file. The background is in `docs/PLAN.md` §8; where the two differ, this guide wins for the
alpha.

Markers: **[tested]** ran locally on 2026-12-29 with the versions below, with Traefik's file
provider instead of Kubernetes objects and a stand-in for the server and for Cloudflare.
**[may change]** depends on server code that is not finished.

The alpha must do three things: log in on the web and on Android, add gear, mark it as checked.
The data must survive restarts and updates. It is meant to be kept, so treat it as real data.

## 1. Placeholders

| Placeholder | Meaning |
|---|---|
| `APP_HOST` | Public host of the app: `gear.floribe2000.com` |
| `AUTH_HOST` | Public host of Keycloak: `auth.floribe2000.com`. Check first that nothing else uses it |
| `ISSUER` | `https://AUTH_HOST/realms/gear` |

The Android app has both hosts built in. Changing them later means a new app build.

## 2. Request flow

```
browser / Android → Cloudflare (TLS) → tunnel → Traefik (plain HTTP)
  APP_HOST   /oauth2/*                     → oauth2-proxy:4180   no middleware
  APP_HOST   everything else               → server:8080         forwardAuth → oauth2-proxy
  AUTH_HOST  /realms/gear/*, /resources/*  → keycloak:8080       no middleware
  AUTH_HOST  everything else               → no route (404)
```

- The server only accepts `Authorization: Bearer <access token>`. oauth2-proxy turns the browser's
  session cookie into that header, and Traefik copies it to the request. Android sends its own token.
- Never route `/admin` or `/realms/master` of `AUTH_HOST` publicly.
- Every Service is `ClusterIP`. The tunnel is the only way in (`docs/PLAN.md` §8.3).

## 3. Components

| Component | Image | Port | Storage |
|---|---|---|---|
| server | `ghcr.io/floribe2000/climbing-gear-manager/server`, see §9 | 8080 **[may change]** | none |
| oauth2-proxy | `quay.io/oauth2-proxy/oauth2-proxy:v7.15.6` | 4180 | none |
| Valkey | `ghcr.io/valkey-io/valkey:9.2.2` | 6379 | none; a restart signs web users out |
| Keycloak | `quay.io/keycloak/keycloak:26.8.4` | 8080, health on 9000 | its database |
| Postgres for the app | PostgreSQL 18, database `gear` | 5432 | persistent volume |
| Postgres for Keycloak | PostgreSQL 18, database `keycloak` | 5432 | persistent volume |

The plan uses CloudNativePG (1.31) with one `Cluster` per database. One instance each is enough for
the alpha. Without the operator, one plain PostgreSQL 18 StatefulSet with two databases also works.
In both cases, make sure that Flux pruning or deleting the namespace cannot delete the volumes, and
set up a backup to storage outside the cluster. If scheduled backups are not ready in time, take a
`pg_dump` of both databases before every update.

One replica of everything is enough. Keycloak used about 0.8 GiB of memory in the local test, so
give it a limit of at least 1.25 GiB.

## 4. Configuration

**S** marks secrets. Create them in the cluster with the tooling it already uses, never in a public
repository.

### server **[may change]**

| Variable | Value |
|---|---|
| `DATABASE_URL` **S** | JDBC URL with credentials: `jdbc:postgresql://HOST:5432/gear?user=…&password=…`. CloudNativePG provides it as key `jdbc-uri` in the Secret `<cluster>-app` |
| `OIDC_ISSUER` | `ISSUER`, exactly, without a trailing slash |
| `OIDC_AUDIENCE` | `gear-api` |
| `PORT` | `8080` |
| `LOG_LEVEL` | `INFO` |

The server migrates its database at startup. The OpenTelemetry variables from the plan are not
needed for the alpha.

### Keycloak **[tested]**

Arguments: `start --import-realm`. Mount `deploy/keycloak/realm-export.json` from this repository as
`/opt/keycloak/data/import/gear-realm.json`, for example from a ConfigMap. It contains no secrets,
Keycloak fills the `${…}` placeholders from these variables:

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
the first start: Keycloak does not start without the URL, and
without the secret it silently uses the placeholder text itself as the secret, which is public.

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
`--email-domain=*` is safe here because only accounts created by the admin exist.

### Traefik **[tested]**

- forwardAuth middleware for the server route: address `http://oauth2-proxy:4180/` (the root, **not**
  `/oauth2/auth`, which never redirects to the login), `trustForwardHeader: true`,
  `authResponseHeaders: [Authorization]`.
- `X-Forwarded-Proto` must be `https` when requests reach oauth2-proxy and Keycloak, but Traefik
  drops this header from senders it doesn't trust. Either add the cloudflared pod network to
  `forwardedHeaders.trustedIPs` of the entrypoint, or put a `headers` middleware with
  `customRequestHeaders: {X-Forwarded-Proto: https}` **first** on all three routes. The second way
  leaves the shared Traefik configuration alone.
- The entrypoint that the tunnel uses must not redirect to HTTPS, that would loop.

### Cloudflare

- Two public hostnames on the existing tunnel, `APP_HOST` and `AUTH_HOST`, both to Traefik's
  in-cluster Service over HTTP.
- No challenge for `/api/*` on `APP_HOST` and for `/realms/gear/.well-known/*` and
  `/realms/gear/protocol/openid-connect/*` on `AUTH_HOST`: Android, oauth2-proxy and the server call
  them without a browser. Bot Fight Mode on the free plan has no exceptions, so turn it off.
- No caching for `/api/*` and `/oauth2/*`.

oauth2-proxy and the server fetch `ISSUER/.well-known/openid-configuration` and the signing keys
through the public address, so their pods need DNS and outbound HTTPS to it.

## 5. Health checks

| Component | Readiness | Liveness |
|---|---|---|
| server **[may change]** | `GET /readyz` on 8080 | `GET /healthz` on 8080 |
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
which fails with an error page while there is no mail server. The user picks an own password at the first login.

## 7. Check that it works

```bash
curl -sI https://APP_HOST/ | grep -i ^location        # → https://AUTH_HOST/realms/gear/protocol/openid-connect/auth?…
curl -so /dev/null -w '%{http_code}\n' https://APP_HOST/api/v1/me       # 401
curl -s https://AUTH_HOST/realms/gear/.well-known/openid-configuration | grep -o '"issuer":"[^"]*"'   # ISSUER
curl -so /dev/null -w '%{http_code}\n' https://AUTH_HOST/admin/         # 404
curl -so /dev/null -w '%{http_code}\n' https://AUTH_HOST/realms/master/ # 404
```

Then in a browser: log in, open `https://APP_HOST/api/v1/me` (shows the user), add an item, mark it
as checked. Wait six minutes and reload, which proves the token refresh. Log in on Android with the
same account and look for the item. Finally delete the server, database and Keycloak pods, wait until
they are back, and check that the item and the login still work.

| Symptom | Likely cause |
|---|---|
| Endless redirects | HTTPS redirect on the tunnel's entrypoint, or `X-Forwarded-Proto` is `http` |
| "Invalid parameter: redirect_uri" | `GEAR_APP_URL` was wrong at the first import |
| Keycloak shows an error page right after the password | the user was created without `emailVerified=true` |
| oauth2-proxy answers 500 after the login | client secrets differ, for example by a trailing newline |
| Login works, `/api/` answers 401 | the ID token is forwarded instead of the access token, or `OIDC_ISSUER` / `OIDC_AUDIENCE` differ |
| Android gets HTML or 403 | a Cloudflare challenge |

## 8. Not part of the alpha

Google login, Android App Links (`assetlinks.json`), OpenTelemetry, a staging copy and automatic
promotion. The plan describes them; nothing above blocks adding them later.

## 9. Server image **[may change]**

GitHub Actions will publish the image for amd64 and arm64 on every push to `main`, tagged
`main-<commit sha>` and `edge`. Deploy the `main-<commit sha>` tag, so that Flux sees each update and
a rollback is a one-line change. **The image does not exist yet.** Everything else can be set up and
checked before it does; use any small HTTP server in its place. After the first publish, make the
package public in its GitHub settings, or give the cluster a pull secret.

The image will contain the web app, served under `/app/`, with `/` redirecting there.

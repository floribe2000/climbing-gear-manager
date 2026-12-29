#!/usr/bin/env bash
# Starts a server image with an empty database, and checks that it answers, serves the web app and does not run as root.
# Usage: scripts/ci/smoke-test-image.sh IMAGE
set -euo pipefail

image=$1
name="gear-smoke-$$"

cleanup() {
    local status=$?
    if [ "$status" -ne 0 ]; then
        docker logs --tail 50 "$name-db" || true
        docker logs --tail 200 "$name-server" || true
    fi
    docker rm --force --volumes "$name-server" "$name-db" >/dev/null 2>&1 || true
    docker network rm "$name" >/dev/null 2>&1 || true
    exit "$status"
}
trap cleanup EXIT

docker network create "$name" >/dev/null
docker run --detach --name "$name-db" --network "$name" --network-alias db \
    --env POSTGRES_DB=gear --env POSTGRES_USER=gear --env POSTGRES_PASSWORD=smoke-test \
    public.ecr.aws/docker/library/postgres:18.7 >/dev/null

# Over TCP, because the database already answers on its local socket while it is still being set up.
for _ in $(seq 60); do
    if docker exec "$name-db" pg_isready --quiet --host 127.0.0.1 --username gear; then
        database_ready=true
        break
    fi
    sleep 1
done
if [ "${database_ready:-false}" != true ]; then
    echo "The database did not start." >&2
    exit 1
fi

docker run --detach --name "$name-server" --network "$name" --read-only --tmpfs /tmp --publish 127.0.0.1::8080 \
    --env "DATABASE_URL=jdbc:postgresql://db:5432/gear?user=gear&password=smoke-test" \
    --env OIDC_ISSUER=https://auth.invalid/realms/gear \
    --env OIDC_AUDIENCE=gear-api \
    "$image" >/dev/null
address=$(docker port "$name-server" 8080/tcp)

for _ in $(seq 60); do
    if curl --noproxy 127.0.0.1 --fail --silent --max-time 2 --output /dev/null "http://$address/healthz"; then
        healthy=true
        break
    fi
    if [ "$(docker inspect --format '{{.State.Running}}' "$name-server")" != true ]; then break; fi
    sleep 1
done
if [ "${healthy:-false}" != true ]; then
    echo "The server does not answer on /healthz." >&2
    exit 1
fi

# Fails if the migrations did not run, or if the web app is missing.
for path in /readyz /app/; do
    if ! curl --noproxy 127.0.0.1 --fail --silent --show-error --max-time 5 --output /dev/null "http://$address$path"; then
        echo "The server does not answer on $path." >&2
        exit 1
    fi
done

if [ "$(docker exec "$name-server" id -u)" = 0 ]; then
    echo "The server runs as root." >&2
    exit 1
fi
if ! docker exec "$name-server" sh -c 'test -s /opt/gear/web/index.html && ls /opt/gear/web/*.wasm >/dev/null'; then
    echo "The image does not contain the web app." >&2
    exit 1
fi

docker stop --time 10 "$name-server" >/dev/null
# 143 is a normal stop on request. 137 would mean that the server ignored it and was killed.
status=$(docker inspect --format '{{.State.ExitCode}}' "$name-server")
if [ "$status" != 143 ] && [ "$status" != 0 ]; then
    echo "The server did not stop cleanly (exit code $status)." >&2
    exit 1
fi
echo "The image works."

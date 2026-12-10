#!/usr/bin/env bash
# Runs the image exactly the way VM Patcher does, then checks it.
# Usage: bash scripts/smoke-test.sh <image> <expected-version> <expected-source-url>
set -euo pipefail

IMAGE="$1"
EXPECTED_VERSION="$2"
EXPECTED_SOURCE="$3"
NAME="demo-user-portal-smoke"
VOLUME="portal-smoke-data-$$"
BASE="http://127.0.0.1:8090"
JAR_COOKIES="$(mktemp)"

cleanup() {
    docker logs "$NAME" > smoke-container.log 2>&1 || true
    docker rm -f "$NAME" > /dev/null 2>&1 || true
    docker volume rm "$VOLUME" > /dev/null 2>&1 || true
    rm -f "$JAR_COOKIES"
}
trap cleanup EXIT

fail() { echo "SMOKE FAIL: $*" >&2; exit 1; }

label="$(docker inspect --format '{{ index .Config.Labels "org.opencontainers.image.source" }}' "$IMAGE")"
[ "$label" = "$EXPECTED_SOURCE" ] || fail "image source label is '$label', expected '$EXPECTED_SOURCE'"

docker volume create "$VOLUME" > /dev/null
docker run -d --name "$NAME" --restart unless-stopped --network host \
    -v "$VOLUME:/data" -e SERVER_ADDRESS=127.0.0.1 -e SERVER_PORT=8090 \
    "$IMAGE" > /dev/null

for _ in $(seq 1 60); do
    curl -fsS -m 3 "$BASE/health" > /dev/null 2>&1 && break
    sleep 2
done
health="$(curl -fsS -m 5 "$BASE/health")" || fail "/health did not answer within 120 s"
[ "$health" = '{"status":"ok"}' ] || fail "/health returned $health"
echo "ok   /health"

version="$(curl -fsS -m 5 "$BASE/version")"
[ "$version" = "{\"version\":\"$EXPECTED_VERSION\"}" ] || fail "/version returned $version, expected $EXPECTED_VERSION"
echo "ok   /version = $EXPECTED_VERSION"

user="$(docker exec "$NAME" id -un)"
[ "$user" != "root" ] || fail "container runs as root"
echo "ok   runs as '$user'"

code="$(curl -sS -m 5 -o /dev/null -w '%{http_code}' -X POST "$BASE/register" \
    -d username=smoke_user -d password=smoke-pass-1)"
[ "$code" = "201" ] || fail "register returned HTTP $code"
code="$(curl -sS -m 5 -o /dev/null -w '%{http_code}' -c "$JAR_COOKIES" -X POST "$BASE/login" \
    -d username=admin -d password=demo-admin-2026)"
[ "$code" = "302" ] || fail "admin login returned HTTP $code"
curl -fsS -m 5 -b "$JAR_COOKIES" "$BASE/admin" | grep -q 'smoke_user' || fail "admin page does not list the new user"
echo "ok   register -> admin round trip"

docker exec "$NAME" sh -c 'ls /data | grep -q "^portal"' || fail "database is not in /data"
echo "ok   database is in /data"

echo "SMOKE PASS"

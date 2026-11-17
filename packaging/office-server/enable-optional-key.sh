#!/bin/bash
set -euo pipefail
umask 077
[[ $EUID -eq 0 ]] || { echo 'Run: sudo bash apply.sh'; exit 1; }
BASE=$(cd -- "$(dirname -- "$0")" && pwd)
TARGET=/opt/codewise-office
[[ -f $TARGET/.env && -f $TARGET/compose.yaml && -f $TARGET/gateway.py ]] || { echo 'Existing /opt/codewise-office installation not found.'; exit 1; }
if [[ -x /opt/codewise-runtime/docker-compose ]]; then
 COMPOSE=(/opt/codewise-runtime/docker-compose)
elif docker compose version >/dev/null 2>&1; then
 COMPOSE=(docker compose)
elif command -v docker-compose >/dev/null; then
 COMPOSE=(docker-compose)
else echo 'Compose not found'; exit 1; fi
if command -v docker >/dev/null; then DOCKER=$(command -v docker); else DOCKER=/opt/codewise-runtime/docker/docker; fi
export DOCKER_HOST=unix:///var/run/docker.sock
unset DOCKER_CONTEXT
(cd "$BASE" && sha256sum -c SHA256SUMS)
"$DOCKER" run --rm --pull never --network none --entrypoint python3 -v "$BASE/gateway.py:/patch.py:ro,Z" codewise/onlyoffice:10.0.0.1-pinned -c 'import ast; ast.parse(open("/patch.py").read()); print("Gateway syntax OK")'
BACKUP=$TARGET/backup-optional-key-$(date +%Y%m%d-%H%M%S)
install -d -m700 "$BACKUP"
cp -a "$TARGET/.env" "$TARGET/compose.yaml" "$TARGET/gateway.py" "$BACKUP/"
install -m644 "$BASE/gateway.py" "$TARGET/gateway.py"
sed -i 's/API_KEY: .*/API_KEY: ${API_KEY:-}/' "$TARGET/compose.yaml"
if grep -q '^API_KEY=' "$TARGET/.env"; then sed -i 's/^API_KEY=.*/API_KEY=/' "$TARGET/.env"; else printf '\nAPI_KEY=\n' >>"$TARGET/.env"; fi
cd "$TARGET"
if ! "${COMPOSE[@]}" -p codewise-office up -d --no-deps --force-recreate --pull never gateway; then
 cp -a "$BACKUP/.env" "$BACKUP/compose.yaml" "$BACKUP/gateway.py" "$TARGET/"
 "${COMPOSE[@]}" -p codewise-office up -d --no-deps --force-recreate --pull never gateway || true
 echo 'Patch failed; previous files restored.'; exit 1
fi
echo 'Gateway updated. API_KEY is empty; compatible clients can leave the key blank.'
echo 'JWT_SECRET, account passwords and document data were retained.'
echo "Backup: $BACKUP"

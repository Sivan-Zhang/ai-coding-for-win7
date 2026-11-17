#!/bin/bash
set -euo pipefail
umask 077
[[ $EUID -eq 0 ]] || { echo 'Run: sudo bash apply.sh'; exit 1; }
BASE=$(cd -- "$(dirname -- "$0")" && pwd)
(cd "$BASE" && sha256sum -c SHA256SUMS)
for file in /opt/codewise-account/codewise-account-server.jar /etc/codewise-account.env /opt/codewise-office/.env /opt/codewise-office/compose.yaml /opt/codewise-office/gateway.py; do
 [[ -f $file ]] || { echo "Existing installation not found: $file. This is a patch, not a fresh deployment."; exit 1; }
done
systemctl cat codewise-account.service >/dev/null
[[ -x /opt/codewise-runtime/java8/bin/java ]] || { echo 'Existing bundled Linux Java was not found.'; exit 1; }
if command -v docker >/dev/null; then DOCKER=$(command -v docker); else DOCKER=/opt/codewise-runtime/docker/docker; fi
export DOCKER_HOST=unix:///var/run/docker.sock
unset DOCKER_CONTEXT
"$DOCKER" info >/dev/null || { echo 'Docker is not running. Start the existing Docker service before applying the combined patch.'; exit 1; }
"$DOCKER" image inspect codewise/onlyoffice:10.0.0.1-pinned >/dev/null
echo '[1/2] Updating account/publish feedback; current database and passwords are retained...'
bash "$BASE/account/apply.sh"
echo '[2/2] Enabling empty Office API key; document volumes and JWT secret are retained...'
bash "$BASE/office/apply.sh"
echo 'Combined patch completed. Refresh admin page with Ctrl+F5 and log in again.'
echo 'Client Office URL stays unchanged. Compatible clients can leave the access key empty.'
echo 'This patch does not publish a new client version automatically. Choose either the full OR light client release pair.'

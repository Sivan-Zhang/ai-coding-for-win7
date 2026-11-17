#!/bin/bash
set -euo pipefail
umask 077
[[ $EUID -eq 0 ]] || { echo 'Run: sudo bash apply.sh'; exit 1; }
BASE=$(cd -- "$(dirname -- "$0")" && pwd)
TARGET=/opt/codewise-account/codewise-account-server.jar
[[ -f $TARGET && -f /etc/codewise-account.env ]] || { echo 'Existing offline-bundle account service not found; do not deploy as a new empty account database.'; exit 1; }
systemctl cat codewise-account.service >/dev/null
(cd "$BASE" && sha256sum -c SHA256SUMS)
JAVA=/opt/codewise-runtime/java8/bin/java
[[ -x $JAVA ]] || { echo 'Bundled Linux Java not found. Keep your original service and replace its JAR manually.'; exit 1; }
PORT=$(sed -n 's/^CODEWISE_PORT=//p' /etc/codewise-account.env | tr -d '\r"')
BIND=$(sed -n 's/^CODEWISE_BIND=//p' /etc/codewise-account.env | tr -d '\r"')
PORT=${PORT:-12138}; BIND=${BIND:-127.0.0.1}
[[ $PORT =~ ^[0-9]+$ ]] || { echo 'Invalid configured port'; exit 1; }
[[ $BIND != 0.0.0.0 ]] || BIND=127.0.0.1
if [[ $BIND == :: ]]; then BIND='[::1]'; fi
BACKUP=/opt/codewise-account/codewise-account-server.before-publish-fix-$(date +%Y%m%d-%H%M%S).jar
systemctl stop codewise-account.service
cp -a "$TARGET" "$BACKUP"
restore(){
 trap - ERR
 cp -a "$BACKUP" "$TARGET"
 systemctl restart codewise-account.service || true
 echo "Patch failed; previous backend JAR restored. Backup: $BACKUP" >&2
 exit 1
}
trap restore ERR
install -m644 "$BASE/codewise-account-server.jar" "$TARGET"
systemctl start codewise-account.service
ready=false
for attempt in {1..30}; do
 if "$JAVA" -Djava.awt.headless=true -cp "$TARGET" com.company.aicoding.account.BackendPublishCheck "http://$BIND:$PORT" >/dev/null 2>&1; then ready=true; break; fi
 sleep 1
done
if ! $ready; then journalctl -u codewise-account -n 40 --no-pager; restore; fi
trap - ERR
echo 'Backend updated. Account database, passwords, configuration, published releases and Office were retained.'
echo 'Refresh the admin page with Ctrl+F5, then sign in again.'
echo "Previous JAR backup: $BACKUP"

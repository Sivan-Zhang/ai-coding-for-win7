#!/bin/bash
set -euo pipefail
umask 077
BASE=$(cd -- "$(dirname -- "$0")" && pwd)
HOST=20.14.2.81
IMPORT=''
CHECK=false
while [[ $# -gt 0 ]]; do
 case $1 in
  --check-only) CHECK=true; shift;;
  --import-data) [[ $# -ge 2 ]] || { echo 'Missing import path'; exit 2; }; IMPORT=$2; shift 2;;
  --*) echo "Unknown option: $1"; exit 2;;
  *) HOST=$1; shift;;
 esac
done
[[ $HOST =~ ^[a-zA-Z0-9][a-zA-Z0-9.-]*$ ]] || { echo 'Supply a server IPv4 address or DNS hostname, without http:// or a port.'; exit 2; }
trap 'echo "Installation stopped at line $LINENO. Existing account/document data was not deleted. See the error above and journalctl -u docker -u codewise-account -n 60 --no-pager." >&2' ERR
bash "$BASE/preflight.sh"
if $CHECK; then exit 0; fi
export DOCKER_HOST=unix:///var/run/docker.sock
unset DOCKER_CONTEXT
if [[ -n $IMPORT ]]; then
 IMPORT=$(readlink -f -- "$IMPORT")
 [[ -f $IMPORT/accounts.mv.db ]] || { echo 'No accounts.mv.db in import directory'; exit 1; }
 if [[ -f /var/lib/codewise-account/accounts.mv.db && $IMPORT != /var/lib/codewise-account ]]; then echo 'A target database already exists; import will not overwrite it.'; exit 1; fi
fi
if [[ -f /etc/codewise-account.env ]]; then
 old_data=$(sed -n 's/^CODEWISE_DATA=//p' /etc/codewise-account.env | tr -d '\r"')
 [[ -z $old_data || $old_data == /var/lib/codewise-account ]] || { echo 'Existing CODEWISE_DATA uses a custom path; migrate it explicitly before running this installer.'; exit 1; }
fi
if ss -ltnH '( sport = :12138 )' | grep -q .; then
 systemctl is-active --quiet codewise-account || { echo 'Port 12138 has an unmanaged server. Stop that process, then rerun with --import-data /old/CODEWISE_DATA to preserve users.'; exit 1; }
fi
RUNTIME=/opt/codewise-runtime
install -d -m755 "$RUNTIME"
if [[ ! -x $RUNTIME/java8/bin/java ]]; then
 install -d -m755 "$RUNTIME/java8"
 tar -xzf "$BASE/runtime/temurin-jre8-linux-x64.tar.gz" -C "$RUNTIME/java8" --strip-components=1
 chmod -R a+rX "$RUNTIME/java8"
fi
JAVA=$RUNTIME/java8/bin/java
"$JAVA" -version
install -m755 "$BASE/runtime/docker-compose-linux-x86_64" "$RUNTIME/docker-compose"
NEW_DOCKER=false
if command -v docker >/dev/null; then
 DOCKER=$(command -v docker)
elif [[ -x $RUNTIME/docker/docker ]]; then
 DOCKER=$RUNTIME/docker/docker
else
 if systemctl cat docker.service >/dev/null 2>&1; then echo 'A Docker service already exists but its CLI was not found; ask the administrator to repair it. No service was overwritten.'; exit 1; fi
 NEW_DOCKER=true
 if [[ -d /var/lib/docker && -n $(find /var/lib/docker -mindepth 1 -maxdepth 1 -print -quit) ]]; then echo 'Existing /var/lib/docker data found without a Docker CLI. Ask the administrator to restore the matching Docker installation; data was not changed.'; exit 1; fi
 tar -xzf "$BASE/runtime/docker-29.9.3.tgz" -C "$RUNTIME"
 DOCKER=$RUNTIME/docker/docker
 cat >"$RUNTIME/docker-daemon.json" <<'JSON'
{"hosts":["unix:///var/run/docker.sock"],"data-root":"/var/lib/docker","exec-root":"/run/codewise-docker","pidfile":"/run/codewise-docker.pid","storage-driver":"overlay2","features":{"containerd-snapshotter":false},"log-driver":"json-file","log-opts":{"max-size":"20m","max-file":"3"}}
JSON
 if command -v getenforce >/dev/null && [[ $(getenforce) == Enforcing ]]; then
  sed -i 's/^{/{"selinux-enabled":true,/' "$RUNTIME/docker-daemon.json"
 fi
 install -m644 "$BASE/services/docker.service" /etc/systemd/system/docker.service
fi
systemctl daemon-reload
if ! "$DOCKER" info >/dev/null 2>&1; then systemctl start docker; fi
"$DOCKER" info >/dev/null || { echo 'Docker failed to start. Check journalctl -u docker; do not disable SELinux as a workaround.'; exit 1; }
systemctl enable docker
api=$("$DOCKER" version --format '{{.Server.APIVersion}}')
[[ $(printf '%s\n1.44\n' "$api" | sort -V | head -n1) == 1.44 ]] || { echo "Existing Docker API $api is too old; Docker 25 or newer is required."; exit 1; }
printf 'DOCKER=%s\n' "$DOCKER" >"$RUNTIME/tools.env"
chmod 644 "$RUNTIME/tools.env"
for port in 12580 12581; do
 if ss -ltnH "( sport = :$port )" | grep -q .; then
  if [[ ! -f /opt/codewise-office/compose.yaml ]] || ! "$DOCKER" ps --filter label=com.docker.compose.project=codewise-office --format '{{.ID}}' | grep -q .; then
   echo "Port $port is occupied by another service. It was not stopped."; exit 1
  fi
 fi
done
IMAGE=codewise/onlyoffice:10.0.0.1-pinned
EXPECTED_IMAGE=sha256:82ba611d7112e642a06c900d6a6ba652f852a21db90ba6524516ed85ebdf655d
if [[ $("$DOCKER" image inspect --format '{{.Id}}' "$IMAGE" 2>/dev/null || true) != "$EXPECTED_IMAGE" ]]; then
 echo 'Loading the bundled Office image (no Internet required)...'
 "$DOCKER" load -i "$BASE/images/onlyoffice.tar"
fi
[[ $("$DOCKER" image inspect --format '{{.Id}}' "$IMAGE") == "$EXPECTED_IMAGE" ]] || { echo 'Office image ID mismatch'; exit 1; }
"$DOCKER" run --rm --pull never --network none --entrypoint /bin/true "$IMAGE"
STAMP=$(date +%Y%m%d-%H%M%S)
if [[ -f /opt/codewise-office/compose.yaml ]]; then
 backup=/opt/codewise-office/backup-$STAMP
 install -d -m700 "$backup"
 for f in compose.yaml gateway.py .env; do [[ ! -f /opt/codewise-office/$f ]] || cp -a "/opt/codewise-office/$f" "$backup/"; done
fi
install -d -m755 /opt/codewise-office /opt/codewise-office/fonts /opt/codewise-account
install -m644 "$BASE/office/compose.yaml" "$BASE/office/gateway.py" /opt/codewise-office/
for font in "$BASE/office/fonts/"*.ttc; do install -m644 "$font" /opt/codewise-office/fonts/; done
if [[ ! -f /opt/codewise-office/.env ]]; then
 JWT=$(od -An -N32 -tx1 /dev/urandom | tr -d ' \n'); KEY=''
 printf 'JWT_SECRET=%s\nAPI_KEY=%s\nPUBLIC_URL=http://%s:12581\nDOCS_PUBLIC_URL=http://%s:12580\n' "$JWT" "$KEY" "$HOST" "$HOST" >/opt/codewise-office/.env
 chmod 600 /opt/codewise-office/.env
else
 # Preserve JWT/API keys and sessions. Change public addresses only when explicitly deploying this host.
 sed -i "s|^PUBLIC_URL=.*|PUBLIC_URL=http://$HOST:12581|;s|^DOCS_PUBLIC_URL=.*|DOCS_PUBLIC_URL=http://$HOST:12580|" /opt/codewise-office/.env
fi
(cd /opt/codewise-office && "$RUNTIME/docker-compose" -p codewise-office up -d --pull never)
id codewise >/dev/null 2>&1 || useradd --system --home /var/lib/codewise-account --shell /sbin/nologin codewise
install -d -o codewise -g codewise -m700 /var/lib/codewise-account /var/lib/codewise-account/updates
if systemctl is-active --quiet codewise-account; then systemctl stop codewise-account; fi
install -d -m700 "/var/backups/codewise-account/$STAMP"
for f in /opt/codewise-account/codewise-account-server.jar /etc/codewise-account.env /var/lib/codewise-account/accounts.mv.db; do
 [[ ! -f $f ]] || cp -a "$f" "/var/backups/codewise-account/$STAMP/"
done
if [[ -n $IMPORT && $IMPORT != /var/lib/codewise-account ]]; then install -o codewise -g codewise -m600 "$IMPORT/accounts.mv.db" /var/lib/codewise-account/accounts.mv.db; fi
install -m644 "$BASE/account/codewise-account-server.jar" "$BASE/account/deploy-tools.jar" /opt/codewise-account/
if [[ ! -f /etc/codewise-account.env ]]; then
 PASSWORD=$(od -An -N24 -tx1 /dev/urandom | tr -d ' \n')
 printf 'CODEWISE_BIND=0.0.0.0\nCODEWISE_PORT=12138\nCODEWISE_DATA=/var/lib/codewise-account\nCODEWISE_UPDATE_DIR=/var/lib/codewise-account/updates\nCODEWISE_ADMIN_PASSWORD=%s\n' "$PASSWORD" >/etc/codewise-account.env
 chmod 600 /etc/codewise-account.env
fi
CP=/opt/codewise-account/deploy-tools.jar:/opt/codewise-account/codewise-account-server.jar
"$JAVA" -cp "$CP" DeploymentTools seed /var/lib/codewise-account/updates "$BASE/release-files/latest.json" "$BASE/release-files/codewise-2026111202.exe"
chown -R codewise:codewise /var/lib/codewise-account
install -m644 "$BASE/services/account.service" /etc/systemd/system/codewise-account.service
systemctl daemon-reload
systemctl enable --now codewise-account
if command -v firewall-cmd >/dev/null && firewall-cmd --state >/dev/null 2>&1; then
 for p in 12138 12580 12581; do firewall-cmd --permanent --add-port="$p/tcp"; firewall-cmd --add-port="$p/tcp"; done
else
 echo 'If a host/network firewall is enabled, allow client TCP access to 12138, 12580 and 12581.'
fi
install -m755 "$BASE/check.sh" /opt/codewise-runtime/check.sh
echo 'Waiting for account service (Office first initialization can take several minutes)...'
ready=false
for attempt in {1..30}; do
 if "$JAVA" -cp "$CP" DeploymentTools http http://127.0.0.1:12138/health >/dev/null 2>&1; then ready=true; break; fi
 sleep 1
done
$ready || { journalctl -u codewise-account -n 50 --no-pager; exit 1; }
printf '\nAccount/admin/update: http://%s:12138/\nOffice gateway: http://%s:12581\nOffice engine: http://%s:12580\n' "$HOST" "$HOST" "$HOST"
echo 'Admin username: admin; initial password: sudo grep ^CODEWISE_ADMIN_PASSWORD= /etc/codewise-account.env'
echo 'Existing/imported databases retain their original administrator password.'
echo 'Office client key: sudo grep ^API_KEY= /opt/codewise-office/.env'
echo 'Check all services: sudo bash /opt/codewise-runtime/check.sh'
echo 'Install clients/DongAn-CodeWise-1.10.6-Win7-x64-Setup.exe on the client, then test the 1.10.7 update.'

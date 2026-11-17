#!/bin/bash
set -euo pipefail
umask 077
export DEBIAN_FRONTEND=noninteractive NEEDRESTART_MODE=l
BASE=$(cd -- "$(dirname -- "$0")" && pwd)
IMPORT=''
if [[ $# -gt 0 ]]; then
  [[ $# -eq 2 && $1 == --import-data ]] || { echo 'Usage: sudo bash install.sh [--import-data /path/to/old-data]'; exit 2; }
  IMPORT=$(realpath "$2")
  [[ -f "$IMPORT/accounts.mv.db" ]] || { echo 'accounts.mv.db was not found in the supplied data directory.'; exit 1; }
fi
[[ $EUID -eq 0 ]] || { echo 'Run: sudo bash install.sh'; exit 1; }
source /etc/os-release
[[ ${ID:-} == ubuntu && ${VERSION_ID:-} == 24.04 && $(dpkg --print-architecture) == amd64 ]] || { echo 'Requires Ubuntu 24.04 amd64.'; exit 1; }
cd "$BASE"
sha256sum -c SHA256SUMS >/dev/null
if ss -ltnH '( sport = :12138 )' | grep -q .; then
  systemctl is-active --quiet codewise-account || { echo 'Existing unmanaged account server occupies port 12138. Stop that process first, then use --import-data with its CODEWISE_DATA directory to preserve users.'; exit 1; }
fi
if [[ -n $IMPORT && -f /var/lib/codewise-account/accounts.mv.db && $IMPORT != /var/lib/codewise-account ]]; then
  echo 'A database already exists in /var/lib/codewise-account; import will not overwrite it.'; exit 1
fi
if [[ -f /etc/codewise-account.env ]]; then
  existing=$(sed -n 's/^CODEWISE_DATA=//p' /etc/codewise-account.env | tr -d '\r"')
  [[ -z $existing || $existing == /var/lib/codewise-account ]] || { echo 'Existing CODEWISE_DATA uses a custom directory. Keep your existing service configuration and replace only its JAR, or migrate the stopped database as described in README.txt.'; exit 1; }
fi
WORK=$(mktemp -d)
trap 'rm -rf -- "$WORK"' EXIT
printf 'deb [trusted=yes] file:%s/repo ./\n' "$BASE" >"$WORK/sources.list"
mkdir -p "$WORK/lists/partial" "$WORK/cache/archives/partial"
APT=(apt-get -o "Dir::Etc::sourcelist=$WORK/sources.list" -o Dir::Etc::sourceparts=- -o "Dir::State::lists=$WORK/lists" -o "Dir::Cache=$WORK/cache" -o APT::Get::List-Cleanup=0 -o APT::Sandbox::User=root)
"${APT[@]}" update
"${APT[@]}" install -y --no-install-recommends openjdk-17-jre-headless curl
id codewise >/dev/null 2>&1 || useradd --system --home /var/lib/codewise-account --shell /usr/sbin/nologin codewise
install -d -m755 /opt/codewise-account
install -d -o codewise -g codewise -m700 /var/lib/codewise-account /var/lib/codewise-account/updates
if systemctl is-active --quiet codewise-account; then systemctl stop codewise-account; fi
STAMP=$(date +%Y%m%d-%H%M%S)
install -d -m700 "/var/backups/codewise-account/$STAMP"
for item in /opt/codewise-account/codewise-account-server.jar /etc/codewise-account.env /var/lib/codewise-account/accounts.mv.db; do
  if [[ -f $item ]]; then cp -a "$item" "/var/backups/codewise-account/$STAMP/"; fi
done
if [[ -n $IMPORT && $IMPORT != /var/lib/codewise-account ]]; then
  install -o codewise -g codewise -m600 "$IMPORT/accounts.mv.db" /var/lib/codewise-account/accounts.mv.db
fi
install -m644 "$BASE/account/codewise-account-server.jar" /opt/codewise-account/
if [[ ! -f /etc/codewise-account.env ]]; then
  PASSWORD=$(od -An -N32 -tx1 /dev/urandom | tr -d ' \n')
  printf 'CODEWISE_BIND=0.0.0.0\nCODEWISE_PORT=12138\nCODEWISE_DATA=/var/lib/codewise-account\nCODEWISE_UPDATE_DIR=/var/lib/codewise-account/updates\nCODEWISE_ADMIN_PASSWORD=%s\n' "$PASSWORD" >/etc/codewise-account.env
  chmod 600 /etc/codewise-account.env
fi
if [[ ! -f /var/lib/codewise-account/updates/latest.json ]]; then
  install -o codewise -g codewise -m600 "$BASE/release-files/"*.exe /var/lib/codewise-account/updates/
  install -o codewise -g codewise -m600 "$BASE/release-files/latest.json" /var/lib/codewise-account/updates/latest.json
fi
install -m644 "$BASE/account/codewise-account.service" /etc/systemd/system/codewise-account.service
systemctl daemon-reload
systemctl enable --now codewise-account
ready=false
for attempt in {1..30}; do
  if curl -fsS http://127.0.0.1:12138/health >"$WORK/health"; then ready=true; break; fi
  sleep 1
done
if [[ $ready != true ]]; then journalctl -u codewise-account -n 40 --no-pager; exit 1; fi
cat "$WORK/health"
printf '\nReady: http://20.14.2.81:12138/\nAdministrator username: admin\n'
echo 'Initial password: sudo grep ^CODEWISE_ADMIN_PASSWORD= /etc/codewise-account.env'
echo 'Imported/existing databases retain their original administrator password.'
echo 'Run: sudo bash check.sh'

#!/bin/bash
set -euo pipefail
umask 077
export DEBIAN_FRONTEND=noninteractive
export NEEDRESTART_MODE=l
BASE=$(cd -- "$(dirname -- "$0")" && pwd)
MODE=${1:-all}
case "$MODE" in all|--office-only|--account-only) ;; *) echo 'Usage: sudo bash install.sh [--office-only|--account-only]'; exit 2;; esac
[[ $EUID -eq 0 ]] || { echo 'Please run with sudo.'; exit 1; }
source /etc/os-release
[[ ${ID:-} == ubuntu && ${VERSION_ID:-} == 24.04 && $(dpkg --print-architecture) == amd64 ]] || { echo 'This package requires Ubuntu 24.04 amd64.'; exit 1; }
cd "$BASE"
sha256sum -c SHA256SUMS >/dev/null
if [[ $MODE != --office-only ]] && ss -ltnH '( sport = :12138 )' | grep -q .; then
  if ! systemctl is-active --quiet codewise-account; then
    echo 'Port 12138 is already occupied by an existing account server. Stop that process and migrate its accounts.mv.db before running the account installer. See README.txt; office can be installed with --office-only.'
    exit 1
  fi
fi
if [[ $MODE != --account-only ]]; then
  if ! docker info >/dev/null 2>&1; then
    if dpkg-query -W -f='${Status}' docker.io podman-docker containerd runc 2>/dev/null | grep -q 'install ok installed'; then
      echo 'Existing distribution Docker/containerd packages detected. Resolve package conflicts with the administrator before installing Docker CE.'; exit 1
    fi
  fi
  for port in 12580 12581; do
    if ss -ltnH "( sport = :$port )" | grep -q .; then
      if [[ ! -f /opt/codewise-office/compose.yaml ]]; then echo "Port $port is occupied; no existing managed office installation found."; exit 1; fi
    fi
  done
fi
APT_TMP=$(mktemp -d)
trap 'rm -rf -- "$APT_TMP"' EXIT
chmod 755 "$BASE" "$BASE/repo" "$BASE/repo/debs"
printf 'deb [trusted=yes] file:%s/repo ./\n' "$BASE" >"$APT_TMP/sources.list"
mkdir -p "$APT_TMP/lists/partial" "$APT_TMP/cache/archives/partial"
APT=(apt-get -o "Dir::Etc::sourcelist=$APT_TMP/sources.list" -o Dir::Etc::sourceparts=- -o "Dir::State::lists=$APT_TMP/lists" -o "Dir::Cache=$APT_TMP/cache" -o APT::Get::List-Cleanup=0 -o APT::Sandbox::User=root)
"${APT[@]}" update
packages=(curl)
if [[ $MODE != --office-only ]]; then packages+=(openjdk-17-jre-headless); fi
if [[ $MODE != --account-only ]]; then
  if ! docker info >/dev/null 2>&1; then packages+=(docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin); fi
fi
if ((${#packages[@]})); then "${APT[@]}" install -y --no-install-recommends "${packages[@]}"; fi
random_hex(){ od -An -N32 -tx1 /dev/urandom | tr -d ' \n'; }
if [[ $MODE != --account-only ]]; then
  docker compose version >/dev/null 2>&1 || { echo 'Docker is installed but docker compose is unavailable; ask the administrator to install the bundled docker-compose-plugin.'; exit 1; }
  systemctl enable --now docker
  docker load -i "$BASE/images/onlyoffice.tar"
  install -d -m755 /opt/codewise-office /opt/codewise-office/fonts
  cp "$BASE/office/compose.yaml" "$BASE/office/gateway.py" /opt/codewise-office/
  if [[ -d "$BASE/office/fonts" ]]; then cp -a "$BASE/office/fonts/." /opt/codewise-office/fonts/; fi
  if [[ ! -e /opt/codewise-office/.env ]]; then
    JWT=$(random_hex); KEY=$(random_hex)
    printf 'JWT_SECRET=%s\nAPI_KEY=%s\nPUBLIC_URL=http://20.14.2.81:12581\nDOCS_PUBLIC_URL=http://20.14.2.81:12580\n' "$JWT" "$KEY" >/opt/codewise-office/.env
    chmod 600 /opt/codewise-office/.env
  fi
  (cd /opt/codewise-office && docker compose -p codewise-intranet up -d --pull never)
  echo 'Office gateway: http://20.14.2.81:12581 ; editor engine: http://20.14.2.81:12580'
  echo 'Client access key: sudo grep ^API_KEY= /opt/codewise-office/.env'
fi
if [[ $MODE != --office-only ]]; then
  id codewise >/dev/null 2>&1 || useradd --system --home /var/lib/codewise-account --shell /usr/sbin/nologin codewise
  install -d -m755 /opt/codewise-account
  install -d -o codewise -g codewise -m700 /var/lib/codewise-account /var/lib/codewise-account/updates
  if systemctl is-active --quiet codewise-account; then systemctl stop codewise-account; fi
  if [[ -f /var/lib/codewise-account/accounts.mv.db ]]; then
    install -d -m700 /var/backups/codewise-account
    cp -a /var/lib/codewise-account/accounts.mv.db "/var/backups/codewise-account/accounts-$(date +%Y%m%d-%H%M%S).mv.db"
  fi
  cp "$BASE/account/codewise-account-server.jar" /opt/codewise-account/
  if [[ ! -e /etc/codewise-account.env ]]; then
    PASSWORD=$(random_hex)
    printf 'CODEWISE_BIND=0.0.0.0\nCODEWISE_PORT=12138\nCODEWISE_DATA=/var/lib/codewise-account\nCODEWISE_UPDATE_DIR=/var/lib/codewise-account/updates\nCODEWISE_ADMIN_PASSWORD=%s\n' "$PASSWORD" >/etc/codewise-account.env
    chmod 600 /etc/codewise-account.env
  fi
  install -m644 "$BASE/account/codewise-account.service" /etc/systemd/system/codewise-account.service
  systemctl daemon-reload
  systemctl enable --now codewise-account
  echo 'Account administration: http://20.14.2.81:12138 ; username: admin'
  echo 'Initial password (existing accounts keep their password): sudo grep ^CODEWISE_ADMIN_PASSWORD= /etc/codewise-account.env'
fi
echo 'Installation finished. Run: sudo bash check.sh'

#!/bin/bash
set -euo pipefail
umask 077
export DEBIAN_FRONTEND=noninteractive NEEDRESTART_MODE=l
BASE=$(cd -- "$(dirname -- "$0")" && pwd)
[[ $EUID -eq 0 ]] || { echo 'Run: sudo bash install.sh'; exit 1; }
source /etc/os-release
[[ ${ID:-} == ubuntu && ${VERSION_ID:-} == 24.04 && $(dpkg --print-architecture) == amd64 ]] || { echo 'This package requires Ubuntu 24.04 amd64.'; exit 1; }
[[ $BASE != *' '* ]] || { echo 'Please extract the package into a path without spaces.'; exit 1; }
cd "$BASE"
echo 'Verifying offline files...'
sha256sum -c SHA256SUMS >/dev/null
NEW_DOCKER=false
if command -v docker >/dev/null; then
  if ! docker info >/dev/null 2>&1; then systemctl start docker; fi
  docker info >/dev/null || { echo 'Existing Docker is unavailable. Resolve it before installing.'; exit 1; }
else
  for conflict in docker.io podman-docker containerd runc; do
    if [[ $(dpkg-query -W -f='${Status}' "$conflict" 2>/dev/null || true) == 'install ok installed' ]]; then
      echo "Conflicting package $conflict found. Ask the administrator to resolve the existing container environment; this installer will not remove it."; exit 1
    fi
  done
  NEW_DOCKER=true
fi
for port in 12580 12581; do
  if ss -ltnH "( sport = :$port )" | grep -q .; then
    if [[ ! -f /opt/codewise-office/compose.yaml ]] || ! docker ps --filter label=com.docker.compose.project=codewise-office --format '{{.ID}}' | grep -q .; then
      echo "Port $port is occupied by another service. Free this port before installing."; exit 1
    fi
  fi
done
WORK=$(mktemp -d)
trap 'rm -rf -- "$WORK"' EXIT
printf 'deb [trusted=yes] file:%s/repo ./\n' "$BASE" >"$WORK/sources.list"
mkdir -p "$WORK/lists/partial" "$WORK/cache/archives/partial"
APT=(apt-get -o "Dir::Etc::sourcelist=$WORK/sources.list" -o Dir::Etc::sourceparts=- -o "Dir::State::lists=$WORK/lists" -o "Dir::Cache=$WORK/cache" -o APT::Get::List-Cleanup=0 -o APT::Sandbox::User=root)
"${APT[@]}" update
PACKAGES=(curl)
if [[ $NEW_DOCKER == true ]]; then
  PACKAGES+=(docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin apparmor ca-certificates)
elif ! docker compose version >/dev/null 2>&1; then
  PACKAGES+=(docker-compose-plugin)
fi
"${APT[@]}" install -y --no-remove --no-install-recommends "${PACKAGES[@]}"
systemctl enable --now docker
docker compose version
echo 'Importing bundled ONLYOFFICE image...'
docker load -i "$BASE/images/onlyoffice.tar"
install -d -m755 /opt/codewise-office /opt/codewise-office/fonts
if [[ -f /opt/codewise-office/compose.yaml ]]; then
  backup="/opt/codewise-office/backup-$(date +%Y%m%d-%H%M%S)"
  install -d -m700 "$backup"
  cp -a /opt/codewise-office/compose.yaml "$backup/"
  if [[ -f /opt/codewise-office/gateway.py ]]; then cp -a /opt/codewise-office/gateway.py "$backup/"; fi
  if [[ -f /opt/codewise-office/.env ]]; then cp -a /opt/codewise-office/.env "$backup/"; fi
fi
install -m644 "$BASE/office/compose.yaml" "$BASE/office/gateway.py" /opt/codewise-office/
for font in "$BASE/office/fonts/"*.ttc; do install -m644 "$font" /opt/codewise-office/fonts/; done
if [[ ! -f /opt/codewise-office/.env ]]; then
  JWT=$(od -An -N32 -tx1 /dev/urandom | tr -d ' \n')
  KEY=$(od -An -N32 -tx1 /dev/urandom | tr -d ' \n')
  printf 'JWT_SECRET=%s\nAPI_KEY=%s\nPUBLIC_URL=http://20.14.2.81:12581\nDOCS_PUBLIC_URL=http://20.14.2.81:12580\n' "$JWT" "$KEY" >/opt/codewise-office/.env
  chmod 600 /opt/codewise-office/.env
fi
(cd /opt/codewise-office && docker compose -p codewise-office up -d --pull never)
echo 'Services started. First initialization may take several minutes.'
echo 'Gateway: http://20.14.2.81:12581 ; editor engine: http://20.14.2.81:12580'
echo 'Client access key: sudo grep ^API_KEY= /opt/codewise-office/.env'
echo 'Check: sudo bash check.sh'

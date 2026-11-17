#!/bin/bash
set -euo pipefail
export DEBIAN_FRONTEND=noninteractive
printf '#!/bin/sh\nexit 101\n' >/usr/sbin/policy-rc.d
chmod +x /usr/sbin/policy-rc.d
rm -f /etc/apt/sources.list.d/ubuntu.sources
echo 'deb [trusted=yes] file:/bundle/repo ./' >/etc/apt/sources.list
apt-get -o APT::Sandbox::User=root update
apt-get -o APT::Sandbox::User=root -y --no-install-recommends install docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin openjdk-17-jre-headless curl
java -version
docker --version
docker compose version
export CODEWISE_ADMIN_PASSWORD=OfflineValidationRandomPasswordOnly
export CODEWISE_BIND=127.0.0.1 CODEWISE_PORT=12138 CODEWISE_DATA=/tmp/account-test CODEWISE_UPDATE_DIR=/tmp/account-test/updates
java -Djava.awt.headless=true -cp /bundle/account/codewise-account-server.jar com.company.aicoding.account.UsageServer >/tmp/account.log 2>&1 &
pid=$!
trap 'kill "$pid" 2>/dev/null || true' EXIT
for attempt in {1..30}; do if curl -fsS http://127.0.0.1:12138/health >/tmp/health.json; then break; fi; sleep 1; done
curl -fsS http://127.0.0.1:12138/health
curl -fsS http://127.0.0.1:12138/ >/tmp/admin.html
grep -q '<html' /tmp/admin.html
curl -fsS -H 'Content-Type: application/json' -d '{"username":"admin","password":"OfflineValidationRandomPasswordOnly"}' http://127.0.0.1:12138/api/login >/tmp/login.json
grep -q 'token' /tmp/login.json
echo 'PASS: all Docker/Compose/Java packages installed with network disabled; Java account server starts, admin webpage and login work.'

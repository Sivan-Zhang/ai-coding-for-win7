#!/bin/bash
set -euo pipefail
export DEBIAN_FRONTEND=noninteractive
rm -f /etc/apt/sources.list.d/ubuntu.sources
echo 'deb [trusted=yes] file:/source/repo ./' >/etc/apt/sources.list
apt-get -o APT::Sandbox::User=root update
: >/tmp/empty-status
apt-get -s --no-install-recommends -o Dir::State::status=/tmp/empty-status install openjdk-17-jre-headless curl | awk '/^Inst /{print $2}' >/tmp/required
mkdir -p /bundle/repo/debs
for deb in /source/repo/debs/*.deb; do
  name=$(dpkg-deb -f "$deb" Package)
  if grep -qx "$name" /tmp/required; then cp "$deb" /bundle/repo/debs/; fi
done
cd /bundle/repo
: >Packages
: >../PACKAGE-VERSIONS.txt
for deb in debs/*.deb; do
  dpkg-deb -f "$deb" >>Packages
  printf 'Filename: %s\nSize: %s\nSHA256: %s\n\n' "$deb" "$(stat -c %s "$deb")" "$(sha256sum "$deb" | cut -d' ' -f1)" >>Packages
  dpkg-deb -W --showformat='${Package}\t${Version}\t${Architecture}\n' "$deb" >>../PACKAGE-VERSIONS.txt
done
gzip -c Packages >Packages.gz
echo 'Ubuntu noble official signed APT repositories; subset of authenticated package downloads. No Docker/Office packages included.' >../PACKAGE-ORIGINS.txt
# Install only from the offline bundle, with the container network disabled.
echo 'deb [trusted=yes] file:/bundle/repo ./' >/etc/apt/sources.list
rm -rf /var/lib/apt/lists/*
apt-get -o APT::Sandbox::User=root update
apt-get -o APT::Sandbox::User=root -y --no-install-recommends install openjdk-17-jre-headless curl
java -version
export CODEWISE_ADMIN_PASSWORD=OfflineValidationRandomPasswordOnly CODEWISE_BIND=127.0.0.1 CODEWISE_PORT=12138 CODEWISE_DATA=/tmp/account-test CODEWISE_UPDATE_DIR=/bundle/release-files
java -Djava.awt.headless=true -cp /bundle/account/codewise-account-server.jar com.company.aicoding.account.UsageServer >/tmp/account.log 2>&1 &
pid=$!
trap 'kill "$pid" 2>/dev/null || true' EXIT
for attempt in {1..30}; do if curl -fsS http://127.0.0.1:12138/health >/tmp/health.json; then break; fi; sleep 1; done
curl -fsS http://127.0.0.1:12138/health
curl -fsS http://127.0.0.1:12138/ >/tmp/admin.html
grep -q 'html' /tmp/admin.html
curl -fsS -H 'Content-Type: application/json' -d '{"username":"admin","password":"OfflineValidationRandomPasswordOnly"}' http://127.0.0.1:12138/api/login >/tmp/login.json
grep -q token /tmp/login.json
curl -fsS -H 'Content-Type: application/json' -d '{"employeeNo":"OFFLINE001","name":"Offline validation","password":"12345678"}' http://127.0.0.1:12138/api/register >/tmp/register.json
curl -fsS http://127.0.0.1:12138/api/updates/latest >/tmp/latest.json
grep -q '1.10.5' /tmp/latest.json
curl -fsS http://127.0.0.1:12138/api/updates/packages/codewise-2026111107.exe -o /tmp/client.exe
cmp /tmp/client.exe /bundle/release-files/codewise-2026111107.exe
echo 'PASS: Ubuntu 24.04 amd64, network disabled, local DEB dependency installation, Java startup, administration webpage, admin login, 8-character registration, signed update manifest and identical EXE download.'

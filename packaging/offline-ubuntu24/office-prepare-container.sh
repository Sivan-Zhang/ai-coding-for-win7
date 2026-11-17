#!/bin/bash
set -euo pipefail
export DEBIAN_FRONTEND=noninteractive
printf '#!/bin/sh\nexit 101\n' >/usr/sbin/policy-rc.d
chmod +x /usr/sbin/policy-rc.d
rm -f /etc/apt/sources.list.d/ubuntu.sources
echo 'deb [trusted=yes] file:/source/repo ./' >/etc/apt/sources.list
apt-get -o APT::Sandbox::User=root update
: >/tmp/empty-status
apt-get -s --no-install-recommends -o Dir::State::status=/tmp/empty-status install docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin apparmor ca-certificates curl | awk '/^Inst /{print $2}' >/tmp/required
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
echo 'Docker official noble stable and Ubuntu noble signed APT repositories; subset of previously authenticated downloads.' >../PACKAGE-ORIGINS.txt
echo 'deb [trusted=yes] file:/bundle/repo ./' >/etc/apt/sources.list
rm -rf /var/lib/apt/lists/*
apt-get -o APT::Sandbox::User=root update
apt-get -o APT::Sandbox::User=root -y --no-install-recommends install docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin apparmor ca-certificates curl
dockerd --version
docker --version
docker compose version
echo 'PASS: Ubuntu 24.04 amd64 with network disabled; Docker/Compose/curl and dependencies installed from bundled DEBs.'

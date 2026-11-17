#!/bin/bash
set -euo pipefail
sed -i 's/^Components: .*/Components: main/' /etc/apt/sources.list.d/ubuntu.sources
apt-get -o Acquire::Retries=2 -o Acquire::http::Timeout=20 update
: >/tmp/empty-status
apt-get -y --download-only --no-install-recommends -o Dir::State::status=/tmp/empty-status -o Dir::Cache::archives=/source/repo/debs install apparmor ca-certificates
cd /source/repo
: >Packages
for deb in debs/*.deb; do
  dpkg-deb -f "$deb" >>Packages
  printf 'Filename: %s\nSize: %s\nSHA256: %s\n\n' "$deb" "$(stat -c %s "$deb")" "$(sha256sum "$deb" | cut -d' ' -f1)" >>Packages
done
gzip -c Packages >Packages.gz

#!/bin/bash
set -euo pipefail
B=$1
W=/tmp/cw-nfs-runtime-test
mkdir -p "$W/java" "$W/docker"
tar -xzf "$B/runtime/temurin-jre8-linux-x64.tar.gz" -C "$W/java" --strip-components=1
tar -xzf "$B/runtime/docker-29.9.3.tgz" -C "$W/docker"
"$W/java/bin/java" -version
"$W/docker/docker/docker" --version
"$W/docker/docker/dockerd" --version
install -m755 "$B/runtime/docker-compose-linux-x86_64" "$W/compose"
"$W/compose" version
tar -xf "$B/images/onlyoffice.tar" -O manifest.json >"$W/image-manifest.json"
head -c 600 "$W/image-manifest.json"; echo
for script in "$B/"*.sh; do bash -n "$script"; done
getconf GNU_LIBC_VERSION
iptables --version
df -Pk /var/lib
echo 'PASS: bundled Linux executables and shell syntax'

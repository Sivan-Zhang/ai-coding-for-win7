#!/bin/bash
set -euo pipefail
export DEBIAN_FRONTEND=noninteractive
apt-get update
apt-get install -y --no-install-recommends ca-certificates curl dpkg-dev
install -d /etc/apt/keyrings /bundle/repo/debs/partial
curl -fsSL --retry 3 https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
echo 'deb [arch=amd64 signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu noble stable' >/etc/apt/sources.list.d/docker.list
apt-get update
: >/tmp/empty-status
apt-get -y --download-only --no-install-recommends -o Dir::State::status=/tmp/empty-status -o Dir::Cache::archives=/bundle/repo/debs install docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin openjdk-17-jre-headless fonts-noto-cjk curl
cd /bundle/repo
dpkg-scanpackages -m debs /dev/null >Packages
gzip -c Packages >Packages.gz
dpkg-deb -W --showformat='${Package}\t${Version}\t${Architecture}\n' debs/*.deb >../PACKAGE-VERSIONS.txt
cp /etc/apt/keyrings/docker.asc ../DOCKER-REPOSITORY-KEY.asc
printf 'All DEB files downloaded and authenticated using Ubuntu noble and Docker official signed APT repositories.\n' >../PACKAGE-ORIGINS.txt
dpkg-deb -x debs/fonts-noto-cjk_*.deb /tmp/noto
mkdir -p /bundle/office/fonts /bundle/licenses
cp /tmp/noto/usr/share/fonts/opentype/noto/* /bundle/office/fonts/
cp /tmp/noto/usr/share/doc/fonts-noto-cjk/copyright /bundle/licenses/Noto-CJK-copyright.txt

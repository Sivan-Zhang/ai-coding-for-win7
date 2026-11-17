#!/bin/bash
set -euo pipefail
BASE=$(cd -- "$(dirname -- "$0")" && pwd)
fail(){ echo "ERROR: $*" >&2; exit 1; }
[[ $(uname -m) == x86_64 ]] || fail 'Requires Linux x86_64.'
[[ $EUID -eq 0 ]] || fail 'Run as root: sudo bash install.sh'
for tool in tar sha256sum install systemctl ss awk sed grep find ps iptables mountpoint timeout useradd chown; do
 command -v "$tool" >/dev/null || fail "Missing system command: $tool. Ask the NFS administrator to supply the matching OS package; Ubuntu DEBs must not be used."
done
[[ $(ps -p 1 -o comm=) == systemd ]] || fail 'Requires systemd running as PID 1.'
mountpoint -q /sys/fs/cgroup || fail '/sys/fs/cgroup is not mounted.'
[[ -e /sys/fs/cgroup/cgroup.controllers || -d /sys/fs/cgroup/memory ]] || fail 'Missing cgroup memory controller.'
[[ -e /sys/fs/cgroup/cgroup.controllers || -d /sys/fs/cgroup/cpu || -d /sys/fs/cgroup/cpu,cpuacct ]] || fail 'Missing cgroup CPU controller.'
iptables --version
kernel=$(uname -r); echo "Kernel: $kernel"
major=${kernel%%.*}; rest=${kernel#*.}; minor=${rest%%.*}
(( major>4 || (major==4 && minor>=18) )) || fail 'This bundle requires kernel 4.18 or later.'
available=$(df -Pk /var/lib | awk 'NR==2{print $4}')
(( available>=15*1024*1024 )) || fail 'At least 15 GiB free in /var/lib is required; 20 GiB or more recommended.'
memory=$(awk '/MemTotal:/{print $2}' /proc/meminfo)
(( memory>=4*1024*1024 )) || fail 'At least 4 GiB RAM required; 8 GiB or more recommended.'
if command -v getenforce >/dev/null && [[ $(getenforce) == Enforcing ]]; then
 if ! command -v rpm >/dev/null || ! rpm -q container-selinux >/dev/null 2>&1; then
  fail 'SELinux is Enforcing but container-selinux policy is absent. Obtain the NFS-matching policy package from your administrator; this installer will not disable SELinux.'
 fi
fi
echo 'Verifying bundled files (including image and installers)...'
(cd "$BASE" && sha256sum -c SHA256SUMS >/dev/null)
work=$(mktemp -d /tmp/codewise-preflight.XXXXXX)
trap 'rm -rf -- "$work"' EXIT
mkdir "$work/java"; tar -xzf "$BASE/runtime/temurin-jre8-linux-x64.tar.gz" -C "$work/java" --strip-components=1
"$work/java/bin/java" -version || fail 'Bundled Java cannot run. Inspect missing glibc/system-library errors above.'
"$work/java/bin/java" -Djava.awt.headless=true -cp "$BASE/account/deploy-tools.jar:$BASE/account/codewise-account-server.jar" DeploymentTools verify-release "$BASE/release-files/latest.json" "$BASE/release-files/codewise-2026111202.exe"
install -m755 "$BASE/runtime/docker-compose-linux-x86_64" "$work/docker-compose"
"$work/docker-compose" version
echo 'Preflight passed. Actual Docker startup and NFS policy compatibility will be checked during installation.'

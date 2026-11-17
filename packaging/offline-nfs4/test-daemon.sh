#!/bin/bash
set -euo pipefail
BIN=/tmp/cw-nfs-runtime-test/docker/docker
WORK=$(mktemp -d /tmp/cw-nfs-daemon-test.XXXXXX)
export PATH="$BIN:$PATH"
printf '{"features":{"containerd-snapshotter":false}}\n' >"$WORK/config.json"
"$BIN/dockerd" --config-file "$WORK/config.json" --host "unix://$WORK/docker.sock" --data-root "$WORK/data" --exec-root "$WORK/run" --pidfile "$WORK/daemon.pid" --iptables=false --bridge=none --ip-forward=false --ip-masq=false --storage-driver=vfs >"$WORK/daemon.log" 2>&1 &
pid=$!
trap 'kill "$pid" 2>/dev/null || true; wait "$pid" 2>/dev/null || true' EXIT
ready=false
for i in {1..30}; do
 if "$BIN/docker" -H "unix://$WORK/docker.sock" info >/dev/null 2>&1; then ready=true; break; fi
 kill -0 "$pid" 2>/dev/null || { tail -n 60 "$WORK/daemon.log"; exit 1; }
 sleep 1
done
$ready || { tail -n 60 "$WORK/daemon.log"; exit 1; }
"$BIN/docker" -H "unix://$WORK/docker.sock" version --format 'PASS: isolated bundled Docker daemon {{.Server.Version}} started with API {{.Server.APIVersion}}'

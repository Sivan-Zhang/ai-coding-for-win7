#!/bin/bash
set -euo pipefail
B=$(realpath "$1")
PARENT=$(dirname "$B")
NAME=$(basename "$B")
OUT=$PARENT/$NAME.tar.gz
if command -v pigz >/dev/null; then COMPRESS='pigz -1 -p 4'; else COMPRESS='gzip -1'; fi
tar --owner=0 --group=0 --numeric-owner --mode='u=rwX,go=rX' -I "$COMPRESS" -cf "$OUT" -C "$PARENT" "$NAME"
gzip -t "$OUT"
tar -tzf "$OUT" >"$OUT.contents.txt"
(cd "$PARENT" && sha256sum "$NAME.tar.gz" >"$NAME.tar.gz.sha256")
ls -lh "$OUT"
echo 'PASS: final archive compressed-stream test, content listing and SHA256 generated'

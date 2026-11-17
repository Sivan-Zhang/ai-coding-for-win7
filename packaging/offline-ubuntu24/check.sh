#!/bin/bash
set -u
for url in http://127.0.0.1:12138/health http://127.0.0.1:12581/health http://127.0.0.1:12580/web-apps/apps/api/documents/api.js; do
  if curl -fsS --max-time 10 -o /dev/null "$url"; then echo "OK: $url"; else echo "NOT READY: $url"; fi
done
systemctl --no-pager status codewise-account || true
if command -v docker >/dev/null; then (cd /opt/codewise-office && docker compose -p codewise-intranet ps) || true; fi

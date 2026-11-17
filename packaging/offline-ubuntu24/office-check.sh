#!/bin/bash
set -u
for url in http://127.0.0.1:12581/health http://127.0.0.1:12580/web-apps/apps/api/documents/api.js; do
  if curl -fsS --max-time 15 -o /dev/null "$url"; then echo "OK: $url"; else echo "NOT READY: $url"; fi
done
cd /opt/codewise-office || exit 1
docker compose -p codewise-office ps
echo 'Logs: cd /opt/codewise-office && sudo docker compose -p codewise-office logs --tail=80'

#!/bin/bash
set -uo pipefail
JAVA=/opt/codewise-runtime/java8/bin/java
CP=/opt/codewise-account/deploy-tools.jar:/opt/codewise-account/codewise-account-server.jar
result=0
for url in http://127.0.0.1:12138/health http://127.0.0.1:12581/health http://127.0.0.1:12580/healthcheck http://127.0.0.1:12580/web-apps/apps/api/documents/api.js; do
 if ! "$JAVA" -cp "$CP" DeploymentTools http "$url"; then result=1; fi
done
if ! "$JAVA" -cp "$CP" DeploymentTools check-update http://127.0.0.1:12138; then result=1; fi
if [[ -f /opt/codewise-runtime/tools.env ]]; then source /opt/codewise-runtime/tools.env; "$DOCKER" ps --filter label=com.docker.compose.project=codewise-office; fi
if (( result )); then
 echo 'Some checks failed. After first install wait 2-5 minutes, then rerun this script.'
 echo 'Account logs: journalctl -u codewise-account -n 60 --no-pager'
 echo 'Docker logs: journalctl -u docker -n 60 --no-pager'
 echo 'Office logs: cd /opt/codewise-office && /opt/codewise-runtime/docker-compose -p codewise-office logs --tail=60'
fi
exit "$result"

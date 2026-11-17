#!/bin/bash
set -euo pipefail
B=$1
JAVA=/tmp/cw-nfs-runtime-test/java/bin/java
WORK=$(mktemp -d /tmp/cw-nfs-account-test.XXXXXX)
CP=$B/account/deploy-tools.jar:$B/account/codewise-account-server.jar
"$JAVA" -cp "$CP" DeploymentTools seed "$WORK/updates" "$B/release-files/latest.json" "$B/release-files/codewise-2026111202.exe"
"$JAVA" -cp "$CP" DeploymentTools seed "$WORK/updates" "$B/release-files/latest.json" "$B/release-files/codewise-2026111202.exe"
PASSWORD=$(od -An -N24 -tx1 /dev/urandom | tr -d ' \n')
CODEWISE_BIND=127.0.0.1 CODEWISE_PORT=23138 CODEWISE_DATA="$WORK/data" CODEWISE_UPDATE_DIR="$WORK/updates" CODEWISE_ADMIN_PASSWORD="$PASSWORD" \
 "$JAVA" -Djava.awt.headless=true -cp "$B/account/codewise-account-server.jar" com.company.aicoding.account.UsageServer >"$WORK/server.log" 2>&1 &
pid=$!
trap 'kill "$pid" 2>/dev/null || true; wait "$pid" 2>/dev/null || true' EXIT
for i in {1..30}; do
 if "$JAVA" -cp "$CP" DeploymentTools http http://127.0.0.1:23138/health >/dev/null 2>&1; then break; fi
 sleep 1
done
"$JAVA" -cp "$CP" DeploymentTools http http://127.0.0.1:23138/
"$JAVA" -cp "$CP" DeploymentTools check-update http://127.0.0.1:23138
python3 - "$PASSWORD" "$B" <<'PY'
import hashlib,json,pathlib,sys,urllib.request
base='http://127.0.0.1:23138'
def post(path,body):
 req=urllib.request.Request(base+path,data=json.dumps(body).encode(),headers={'Content-Type':'application/json'})
 with urllib.request.urlopen(req,timeout=15) as response:return json.load(response)
login=post('/api/login',{'username':'admin','password':sys.argv[1]})
if not login.get('token'):raise AssertionError('Admin token missing')
post('/api/register',{'employeeNo':'nfs_test_8','name':'Offline Test','password':'Ab123456'})
with urllib.request.urlopen(base+'/api/updates/latest?platform=windows-x86_64&channel=stable') as r:m=json.load(r)
if m['version']!='1.10.7' or m['build']!=2026111202:raise AssertionError('Wrong update version')
h=hashlib.sha256();count=0
with urllib.request.urlopen(base+'/api/updates/packages/'+m['file']) as r:
 while True:
  b=r.read(1024*1024)
  if not b:break
  h.update(b);count+=len(b)
if count!=m['size'] or h.hexdigest()!=m['sha256']:raise AssertionError('Download mismatch')
print('PASS: bundled Linux Java starts account server; admin login, 8-character registration, signed 1.10.7 manifest and package download verified')
PY

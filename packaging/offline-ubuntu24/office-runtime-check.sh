#!/bin/bash
set -euo pipefail
BASE=$(cd -- "$(dirname -- "$0")/../.." && pwd)
BUNDLE="$BASE/release/CodeWise-Office-Server-1.10.5-Ubuntu24.04-amd64-offline"
WORK="$BASE/tmp/office-offline-runtime-check"
mkdir -p "$WORK"
python3 - "$BUNDLE" "$WORK" <<'PY'
import pathlib,secrets,sys
b,w=map(pathlib.Path,sys.argv[1:])
s=(b/'office/compose.yaml').read_text().replace('"12580:80"','"127.0.0.1:12680:80"').replace('"12581:8081"','"127.0.0.1:12681:8081"').replace('./fonts:',str(b/'office/fonts')+':').replace('./gateway.py:',str(b/'office/gateway.py')+':')
s=s.replace('- gateway-data:/data','- gateway-data:/data\n      - '+str(b.parent.parent.parent/'本机预览测试/样例文档')+':/samples:ro\n      - '+str(w)+':/validation')
s+='\nnetworks:\n  default:\n    internal: true\n'
(w/'compose.yaml').write_text(s)
(w/'.env').write_text('JWT_SECRET='+secrets.token_hex(32)+'\nAPI_KEY='+secrets.token_hex(32)+'\nPUBLIC_URL=http://127.0.0.1:12681\nDOCS_PUBLIC_URL=http://127.0.0.1:12680\n')
PY
cd "$WORK"
docker compose -p codewise-office-offline-check up -d --pull never
trap 'docker compose -p codewise-office-offline-check down' EXIT
docker compose -p codewise-office-offline-check exec -T gateway python3 - <<'PY'
import json,os,pathlib,time,urllib.request,urllib.parse
key=os.environ['API_KEY']
ready=False
for attempt in range(90):
    try:
        with urllib.request.urlopen('http://docs/healthcheck',timeout=5) as r: ready=r.read().strip()==b'true'
        if ready: break
    except Exception: pass
    if attempt%15==0: print('Waiting for isolated ONLYOFFICE startup...',flush=True)
    time.sleep(2)
if not ready: raise RuntimeError('ONLYOFFICE failed its startup health check')
sample=pathlib.Path('/samples')
for ext in ('docx','xlsx','pptx'):
    file=next(sample.glob('*.'+ext))
    req=urllib.request.Request('http://127.0.0.1:8081/api/sessions',data=file.read_bytes(),headers={'Authorization':'Bearer '+key,'Content-Type':'application/octet-stream','X-Filename':urllib.parse.quote(file.name)})
    with urllib.request.urlopen(req,timeout=30) as r: session=json.load(r)
    with urllib.request.urlopen(session['editorUrl'].replace('http://127.0.0.1:12681','http://127.0.0.1:8081'),timeout=15) as r:
        if b'DocsAPI.DocEditor' not in r.read(): raise RuntimeError('Editor page missing')
    req=urllib.request.Request('http://127.0.0.1:8081/api/sessions/'+session['id']+'/pdf',headers={'Authorization':'Bearer '+key})
    with urllib.request.urlopen(req,timeout=180) as r: pdf=r.read()
    if not pdf.startswith(b'%PDF-'): raise RuntimeError('Invalid PDF output')
    (pathlib.Path('/validation')/('sample-'+ext+'.pdf')).write_bytes(pdf)
    print('PASS: '+ext+' uploaded, editor page loaded, rendered to PDF ('+str(len(pdf))+' bytes)',flush=True)
print('PASS: ONLYOFFICE and gateway ran on an internal Docker network without internet access.',flush=True)
PY

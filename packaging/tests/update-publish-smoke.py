"""Local, isolated end-to-end publishing test. Does not contact the intranet server."""
import hashlib, http.client, json, os, pathlib, subprocess, tempfile, urllib.request, uuid

root = pathlib.Path(__file__).resolve().parents[2]
metadata = dict(line.split('=', 1) for line in (root/'src/main/resources/release.properties').read_text().splitlines() if '=' in line)
repo = root/'release'/('客户端更新仓库-'+metadata['version'])
manifest_bytes = (repo/'latest.json').read_bytes()
manifest = json.loads(manifest_bytes)
work = pathlib.Path(tempfile.mkdtemp(prefix='update-live-', dir=root/'tmp'))
password = uuid.uuid4().hex
env = dict(os.environ, CODEWISE_BIND='127.0.0.1', CODEWISE_PORT='0', CODEWISE_ADMIN_PASSWORD=password,
           CODEWISE_DATA=str(work/'data'), CODEWISE_UPDATE_DIR=str(work/'updates'))
process = subprocess.Popen([str(root/'.build-tools/jdk8u502-b07/bin/java.exe'), '-Djava.awt.headless=true', '-cp',
                           str(root/'target'/('ai-coding-client-'+metadata['version']+'.jar')),
                           'com.company.aicoding.account.UsageServer'], env=env, cwd=work,
                          stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True,
                          creationflags=getattr(subprocess, 'CREATE_NO_WINDOW', 0))
try:
    port = None
    for _ in range(30):
        line = process.stdout.readline()
        if 'listening on port ' in line:
            port = int(line.rsplit(' ', 1)[1]); break
        if not line: raise RuntimeError('Local account test server failed to start')
    if not port: raise RuntimeError('Server did not report its test port')
    base = 'http://127.0.0.1:'+str(port)
    request = urllib.request.Request(base+'/api/login', data=json.dumps({'username':'admin','password':password}).encode(), headers={'Content-Type':'application/json'})
    with urllib.request.urlopen(request, timeout=20) as response: token=json.load(response)['token']
    conn = http.client.HTTPConnection('127.0.0.1', port, timeout=60)
    conn.putrequest('POST', '/api/admin/updates/upload')
    conn.putheader('Authorization', 'Bearer '+token)
    conn.putheader('X-CodeWise-Manifest-Length', str(len(manifest_bytes)))
    conn.putheader('Content-Length', str(len(manifest_bytes)+manifest['size']))
    conn.putheader('Content-Type', 'application/octet-stream'); conn.endheaders(); conn.send(manifest_bytes)
    with (repo/manifest['file']).open('rb') as source:
        for chunk in iter(lambda:source.read(65536), b''): conn.send(chunk)
    response=conn.getresponse(); result=response.read(); assert response.status==200, result
    conn.close()
    with urllib.request.urlopen(base+'/api/updates/latest', timeout=20) as response:
        assert json.load(response)['signature']==manifest['signature']
    digest=hashlib.sha256(); count=0
    with urllib.request.urlopen(base+'/api/updates/packages/'+manifest['file'], timeout=30) as response:
        for chunk in iter(lambda:response.read(65536), b''): digest.update(chunk); count+=len(chunk)
    assert digest.hexdigest()==manifest['sha256'] and count==manifest['size']
    print('PASS: real signed EXE admin publication, public manifest and full package download/hash')
finally:
    process.terminate()
    try: process.wait(timeout=10)
    except subprocess.TimeoutExpired: process.kill(); process.wait(timeout=5)

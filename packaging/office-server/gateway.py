"""CodeWise local-file bridge for ONLYOFFICE. Python standard library only."""
import base64, hashlib, hmac, html, json, os, pathlib, secrets, threading, time, urllib.parse, urllib.request, uuid
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

ROOT = pathlib.Path(os.environ.get('DATA_DIR', '/data'))
ROOT.mkdir(parents=True, exist_ok=True)
SECRET = os.environ['JWT_SECRET'].encode()
API_KEY = os.environ.get('API_KEY', '').strip()
PUBLIC = os.environ.get('PUBLIC_URL', 'http://127.0.0.1:8081').rstrip('/')
DOCS_PUBLIC = os.environ.get('DOCS_PUBLIC_URL', 'http://127.0.0.1:8080').rstrip('/')
DOCS_INTERNAL = os.environ.get('DOCS_INTERNAL_URL', 'http://codewise-onlyoffice').rstrip('/')
INTERNAL = os.environ.get('INTERNAL_URL', 'http://codewise-office-gateway:8081').rstrip('/')
LIMIT = 100 * 1024 * 1024
LOCK = threading.RLock()

def b64(data): return base64.urlsafe_b64encode(data).rstrip(b'=').decode()
def sign(value):
    data = b64(b'{"alg":"HS256","typ":"JWT"}') + '.' + b64(json.dumps(value, separators=(',', ':')).encode())
    return data + '.' + b64(hmac.new(SECRET, data.encode(), hashlib.sha256).digest())
def verify(token):
    a, b, c = token.split('.')
    if not hmac.compare_digest(c, b64(hmac.new(SECRET, (a+'.'+b).encode(), hashlib.sha256).digest())): raise ValueError('signature')
    header = json.loads(base64.urlsafe_b64decode(a+'==='))
    if header.get('alg') != 'HS256': raise ValueError('algorithm')
    return json.loads(base64.urlsafe_b64decode(b+'==='))
def read_session(sid):
    if str(uuid.UUID(sid)) != sid: raise ValueError('session')
    return json.loads((ROOT / sid / 'session.json').read_text())
def write_session(sid, value):
    p = ROOT / sid / 'session.json.tmp'
    p.write_text(json.dumps(value), encoding='utf-8'); p.replace(p.with_suffix(''))
class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args): return None
def fetch(url, signature=b'PK'):
    parsed = urllib.parse.urlsplit(url)
    allowed = [urllib.parse.urlsplit(DOCS_PUBLIC).netloc, urllib.parse.urlsplit(DOCS_INTERNAL).netloc]
    if parsed.scheme not in ('http','https') or parsed.netloc not in allowed or not parsed.path.startswith('/cache/files/'): raise ValueError('save URL rejected')
    target = DOCS_INTERNAL + parsed.path + ('?'+parsed.query if parsed.query else '')
    with urllib.request.build_opener(NoRedirect).open(target, timeout=90) as response:
        data = response.read(LIMIT+1)
    if len(data)>LIMIT or not data.startswith(signature): raise ValueError('invalid document')
    return data

class Handler(BaseHTTPRequestHandler):
    def send(self, status, data, mime='application/json; charset=utf-8'):
        if not isinstance(data, bytes): data = json.dumps(data, ensure_ascii=False).encode()
        self.send_response(status); self.send_header('Content-Type', mime); self.send_header('Content-Length', str(len(data)))
        self.send_header('Cache-Control', 'no-store'); self.send_header('X-Content-Type-Options', 'nosniff'); self.end_headers(); self.wfile.write(data)
    def do_GET(self): self.handle_request(False)
    def do_POST(self): self.handle_request(True)
    def handle_request(self, post):
        try:
            path = urllib.parse.urlsplit(self.path); parts = path.path.strip('/').split('/')
            query = urllib.parse.parse_qs(path.query)
            if path.path == '/health': return self.send(200, {'ok':True})
            api = not API_KEY or hmac.compare_digest(self.headers.get('Authorization', ''), 'Bearer '+API_KEY)
            if path.path == '/api/sessions' and post:
                if not api: return self.send(401, {'error':'unauthorized'})
                size = int(self.headers.get('Content-Length', '0'))
                if not 0<size<=LIMIT: return self.send(413, {'error':'document too large'})
                name = pathlib.PureWindowsPath(urllib.parse.unquote(self.headers.get('X-Filename', 'document.docx'))).name
                ext = name.rsplit('.',1)[-1].lower()
                if ext not in ('docx','xlsx','pptx'): return self.send(400, {'error':'supported: docx, xlsx, pptx'})
                data = self.rfile.read(size)
                if len(data)!=size or not data.startswith(b'PK'): return self.send(400, {'error':'invalid OOXML'})
                sid = str(uuid.uuid4()); (ROOT/sid).mkdir()
                value = {'name':name,'ext':ext,'access':secrets.token_urlsafe(32),'version':0,'created':time.time()}
                (ROOT/sid/'document').write_bytes(data); write_session(sid,value)
                return self.send(201, {'id':sid,'editorUrl':PUBLIC+'/editor/'+sid+'?access='+value['access'],'version':0})
            if parts[0]=='api' and len(parts)>=3 and parts[1]=='sessions':
                if not api: return self.send(401, {'error':'unauthorized'})
                sid=parts[2]; value=read_session(sid)
                if len(parts)==4 and parts[3]=='download': return self.send(200,(ROOT/sid/'document').read_bytes(),'application/octet-stream')
                if len(parts)==4 and parts[3]=='save' and post:
                    command={'c':'forcesave','key':sid};command['token']=sign(command)
                    req=urllib.request.Request(DOCS_INTERNAL+'/command',data=json.dumps(command).encode(),headers={'Content-Type':'application/json'})
                    with urllib.request.urlopen(req,timeout=30) as response: result=json.load(response)
                    return self.send(200,{'error':result.get('error',-1),'version':value['version']})
                if len(parts)==4 and parts[3]=='pdf':
                    conversion={'async':False,'filetype':value['ext'],'key':sid+'-pdf-'+str(value['version']),'outputtype':'pdf','title':value['name'],'url':INTERNAL+'/document/'+sid+'?access='+value['access']}
                    conversion['token']=sign(conversion)
                    req=urllib.request.Request(DOCS_INTERNAL+'/converter',data=json.dumps(conversion).encode(),headers={'Content-Type':'application/json','Accept':'application/json'})
                    with urllib.request.urlopen(req,timeout=120) as response: result=json.load(response)
                    if not result.get('endConvert') or not result.get('fileUrl'): raise ValueError('conversion failed')
                    return self.send(200,fetch(result['fileUrl'],b'%PDF-'),'application/pdf')
                return self.send(200, {'version':value['version'],'name':value['name']})
            if len(parts)==2 and parts[0] in ('editor','document','callback'):
                kind,sid=parts; value=read_session(sid)
                if not hmac.compare_digest(query.get('access',[''])[0],value['access']): return self.send(403,{'error':'access'})
                if kind=='document': return self.send(200,(ROOT/sid/'document').read_bytes(),'application/octet-stream')
                if kind=='editor':
                    suffix='/'+sid+'?access='+value['access']
                    config={'documentType':{'docx':'word','xlsx':'cell','pptx':'slide'}[value['ext']], 'type':'desktop','width':'100%','height':'100%',
                      'document':{'fileType':value['ext'],'key':sid,'title':value['name'],'url':INTERNAL+'/document'+suffix,'permissions':{'edit':True,'download':True,'print':True}},
                      'editorConfig':{'lang':'zh-CN','mode':'edit','callbackUrl':INTERNAL+'/callback'+suffix,'user':{'id':sid,'name':'智码用户'},'customization':{'forcesave':True}}}
                    config['token']=sign(config)
                    page='<!doctype html><html><head><meta charset="utf-8"><style>html,body,#editor{width:100%;height:100%;margin:0;overflow:hidden}</style></head><body><div id="editor"></div><script src="'+html.escape(DOCS_PUBLIC)+'/web-apps/apps/api/documents/api.js"></script><script>window.editor=new DocsAPI.DocEditor("editor",'+json.dumps(config).replace('<','\\u003c')+');</script></body></html>'
                    return self.send(200,page.encode(),'text/html; charset=utf-8')
                if not post: return self.send(405,{'error':1})
                size=int(self.headers.get('Content-Length','0'))
                if not 0<size<200000: return self.send(413,{'error':1})
                body=json.loads(self.rfile.read(size)); token=body.get('token') or self.headers.get('Authorization','').removeprefix('Bearer ')
                signed=verify(token); payload=signed.get('payload',signed)
                if payload.get('key')!=sid or any(payload.get(k)!=body.get(k) for k in ('status','url')): raise ValueError('callback payload mismatch')
                if body.get('status') in (2,6):
                    data=fetch(body['url'])
                    with LOCK:
                        latest=read_session(sid); temp=ROOT/sid/'document.tmp'; temp.write_bytes(data); temp.replace(ROOT/sid/'document')
                        latest['version']+=1; write_session(sid,latest)
                return self.send(200,{'error':0})
            return self.send(404,{'error':'not found'})
        except Exception as exc:
            print(type(exc).__name__+': '+str(exc),flush=True)
            self.send(400,{'error':'request failed'})
    def log_message(self, fmt, *args): pass

if __name__=='__main__': ThreadingHTTPServer(('0.0.0.0',8081),Handler).serve_forever()

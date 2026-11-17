import hashlib,http.client,json,os,pathlib,socket,subprocess,sys,tempfile,time,urllib.request,urllib.error
root=pathlib.Path(sys.argv[1]);work=pathlib.Path(tempfile.mkdtemp(prefix='cw-publish-feedback-'))
java='/tmp/cw-nfs-runtime-test/java/bin/java'
old=root/'target/ai-coding-client-1.10.9.jar'
new=root/'release/CodeWise-Account-Publish-Feedback-Fix-1.10.9/codewise-account-server.jar'
repo=root/'release/客户端更新仓库-1.10.9';manifest=(repo/'latest.json').read_bytes();meta=json.loads(manifest)
with socket.socket() as s:s.bind(('127.0.0.1',0));port=s.getsockname()[1]
base='http://127.0.0.1:'+str(port);process=None;log=None
def request(path,body=None,token=''):
 headers={'Content-Type':'application/json'}
 if token:headers['Authorization']='Bearer '+token
 req=urllib.request.Request(base+path,data=None if body is None else json.dumps(body).encode(),headers=headers)
 try:
  with urllib.request.urlopen(req,timeout=20) as r:return r.status,json.load(r)
 except urllib.error.HTTPError as e:return e.code,json.load(e)
def stop():
 global process,log
 if process:
  process.terminate()
  try:process.wait(timeout=10)
  except subprocess.TimeoutExpired:process.kill();process.wait()
  process=None
 if log:log.close();log=None
def start(jar,password):
 global process,log
 env=dict(os.environ,CODEWISE_BIND='127.0.0.1',CODEWISE_PORT=str(port),CODEWISE_DATA=str(work/'data'),CODEWISE_UPDATE_DIR=str(work/'updates'),CODEWISE_ADMIN_PASSWORD=password)
 log=open(work/('server-'+str(time.time_ns())+'.log'),'wb')
 process=subprocess.Popen([java,'-Djava.awt.headless=true','-cp',str(jar),'com.company.aicoding.account.UsageServer'],stdout=log,stderr=subprocess.STDOUT,env=env)
 for _ in range(40):
  try:
   if request('/health')[0]==200:return
  except OSError:pass
  if process.poll() is not None:raise AssertionError('Server exited')
  time.sleep(.2)
 raise AssertionError('Server not ready')
try:
 start(old,'OriginalAdminPassword1234')
 assert request('/api/register',{'employeeNo':'publish_test','name':'Test','password':'Ab123456'})[0]==200
 stop();start(new,'DifferentEnvironmentPassword1234')
 assert request('/health')[1]['uploadPreflight'] is True
 status,login=request('/api/login',{'username':'admin','password':'OriginalAdminPassword1234'});assert status==200
 token=login['token']
 assert request('/api/login',{'username':'publish_test','password':'Ab123456'})[0]==200
 assert request('/api/admin/updates/preflight',meta)[0]==401
 bad=dict(meta,notes=meta['notes']+' tampered')
 status,error=request('/api/admin/updates/preflight',bad,token);assert status==400 and '签名' in error['error']
 assert request('/api/admin/updates/preflight',meta,token)[0]==200
 exe=repo/meta['file'];c=http.client.HTTPConnection('127.0.0.1',port,timeout=30)
 c.putrequest('POST','/api/admin/updates/upload');c.putheader('Authorization','Bearer '+token);c.putheader('Content-Type','application/octet-stream');c.putheader('X-CodeWise-Manifest-Length',str(len(manifest)));c.putheader('Content-Length',str(len(manifest)+exe.stat().st_size));c.endheaders();c.send(manifest)
 with exe.open('rb') as f:
  while True:
   b=f.read(1024*1024)
   if not b:break
   c.send(b)
 # Deliberately drop the HTTP response after sending the complete upload.
 c.close()
 current=None
 for _ in range(50):
  current=request('/api/admin/updates/current',token=token)[1].get('release')
  if current and current['build']==meta['build']:break
  time.sleep(.2)
 assert current and current['sha256']==meta['sha256']
 status,error=request('/api/admin/updates/preflight',meta,token);assert status==400 and '已经发布' in error['error']
 h=hashlib.sha256();count=0
 with urllib.request.urlopen(base+'/api/updates/packages/'+meta['file'],timeout=30) as r:
  while True:
   b=r.read(1024*1024)
   if not b:break
   h.update(b);count+=len(b)
 assert h.hexdigest()==meta['sha256'] and count==meta['size']
 print('PASS: old administrator password and users retained after backend replacement; preflight auth/signature/duplicate feedback; publish survives lost HTTP response; downloadable package matches manifest')
finally:stop()

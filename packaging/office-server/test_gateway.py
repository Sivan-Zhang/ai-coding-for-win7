import importlib.util, os, tempfile, threading, unittest, urllib.request, urllib.error, json
os.environ.update(JWT_SECRET='test-secret-not-production',API_KEY='test-api-key',DATA_DIR=tempfile.mkdtemp())
spec=importlib.util.spec_from_file_location('gateway',os.path.join(os.path.dirname(__file__),'gateway.py'))
g=importlib.util.module_from_spec(spec);spec.loader.exec_module(g)

class GatewayTest(unittest.TestCase):
 @classmethod
 def setUpClass(cls):
  cls.server=g.ThreadingHTTPServer(('127.0.0.1',0),g.Handler);cls.base='http://127.0.0.1:'+str(cls.server.server_port)
  threading.Thread(target=cls.server.serve_forever,daemon=True).start()
 @classmethod
 def tearDownClass(cls): cls.server.shutdown();cls.server.server_close()
 def call(self,path,data=None,auth=True):
  headers={'X-Filename':'test.docx'}
  if auth:headers['Authorization']='Bearer test-api-key'
  with urllib.request.urlopen(urllib.request.Request(self.base+path,data=data,headers=headers)) as r:return r.read()
 def test_auth_required(self):
  with self.assertRaises(urllib.error.HTTPError) as e:self.call('/api/sessions',b'PK-test',False)
  self.assertEqual(401,e.exception.code)
 def test_empty_key_allows_no_authorization_but_keeps_editor_capability(self):
  old=g.API_KEY;g.API_KEY=''
  try:
   s=json.loads(self.call('/api/sessions',b'PK-test',False))
   self.assertEqual(b'PK-test',self.call('/api/sessions/'+s['id']+'/download',auth=False))
   with self.assertRaises(urllib.error.HTTPError):self.call('/editor/'+s['id']+'?access=bad',auth=False)
  finally:g.API_KEY=old
 def test_signed_callback_saves_and_rejects_forgery(self):
  s=json.loads(self.call('/api/sessions',b'PK-original'));value=g.read_session(s['id']);suffix='/callback/'+s['id']+'?access='+value['access']
  body={'key':s['id'],'status':6,'url':'http://codewise-onlyoffice/cache/files/test'};body['token']=g.sign({'payload':body.copy(),'operation':'callback'})
  original=g.fetch;g.fetch=lambda url:b'PK-saved'
  try:
   self.assertEqual(0,json.loads(self.call(suffix,json.dumps(body).encode()))['error'])
   self.assertEqual(b'PK-saved',self.call('/api/sessions/'+s['id']+'/download'))
   body['status']=2
   with self.assertRaises(urllib.error.HTTPError):self.call(suffix,json.dumps(body).encode())
   self.assertEqual(1,g.read_session(s['id'])['version'])
  finally:g.fetch=original
 def test_callback_download_cannot_escape_server(self):
  with self.assertRaises(ValueError):g.fetch('http://169.254.169.254/cache/files/secret')
  with self.assertRaises(ValueError):g.fetch('http://codewise-onlyoffice/private')
 def test_editor_config_requires_capability(self):
  s=json.loads(self.call('/api/sessions',b'PK-test'))
  with self.assertRaises(urllib.error.HTTPError):self.call('/editor/'+s['id']+'?access=bad')
 def test_jwt_algorithm_and_signature(self):
  token=g.sign({'hello':'world'});self.assertEqual('world',g.verify(token)['hello'])
  with self.assertRaises(ValueError):g.verify(token[:-2]+'xx')
if __name__=='__main__':unittest.main()

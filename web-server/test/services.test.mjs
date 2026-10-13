import {test,before,after} from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import {once} from 'node:events';
import {spawn} from 'node:child_process';
import {createApp,loadConfig,appRoot} from '../src/server.mjs';
import {validateSql,svnUrl,bridge,javaExecutable} from '../src/services.mjs';
import {createMockModel} from '../scripts/mock-model.mjs';
let temp,config,app,base,alice,bob,p,mock;
async function request(route,method='GET',body,user=alice){const response=await fetch(base+route,{method,headers:{...(user?{Cookie:user.cookie,'X-CSRF-Token':user.csrf}:{}),'Content-Type':'application/json'},body:body?JSON.stringify(body):undefined});return {status:response.status,body:await response.json()};}
const endpoint=a=>'/api/projects/'+p.id+'/'+a;
async function done(){for(let i=0;i<100;i++){const state=(await request(endpoint('db-chat'))).body;if(state.status!=='running'){while(app.tasks.active.size)await new Promise(r=>setTimeout(r,50));return state;}await new Promise(r=>setTimeout(r,150));}throw new Error('Database task timeout');}
before(async()=>{
  temp=await fs.mkdtemp(path.join(os.tmpdir(),'cw-services-test-'));config=await loadConfig();config.dataDirectory=path.join(temp,'data');config.services={allowedHosts:['127.0.0.1','localhost'],svnUrl:'http://127.0.0.1:1/repo',javaPath:config.services.javaPath||'',driverDirectory:'bridge/drivers'};
  mock=createMockModel();mock.server.listen(0,'127.0.0.1');await once(mock.server,'listening');config.model={baseUrl:'http://127.0.0.1:'+mock.server.address().port+'/v1',name:'codewise-test-model',apiKey:'',contextWindow:32768,maxTokens:4096};
  app=await createApp(config);app.server.listen(0,'127.0.0.1');await once(app.server,'listening');base='http://127.0.0.1:'+app.server.address().port;
  for(const name of ['db-alice','db-bob']){const r=await request('/api/register','POST',{username:name,password:'safe-test-password'},null);const login=await fetch(base+'/api/login',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({username:name,password:'safe-test-password'})});const data=await login.json(),user={...data,cookie:login.headers.get('set-cookie').split(';')[0]};if(name==='db-alice')alice=user;else bob=user;}
  p=(await request('/api/projects','POST',{name:'数据库测试'})).body.project;
});
after(async()=>{await app.close();await new Promise(r=>mock.server.close(r));await fs.rm(temp,{recursive:true,force:true});});
test('SQL lexical gate accepts quoted keywords and rejects batches, comments, system functions and unbounded writes',()=>{
  assert.equal(validateSql("SELECT 'update; hello' AS text"),"SELECT 'update; hello' AS text");
  for(const sql of ['SELECT 1; DELETE FROM T','SELECT 1 -- comment','SELECT FILE_READ(\'x\')','SELECT "FILE_READ"(\'x\')','SELECT U&"FILE\\005fREAD"(\'x\')','SELECT LINK_SCHEMA(\'x\')','WITH x AS (DELETE FROM T) SELECT 1','CALL X()','SELECT * FROM T FOR UPDATE'])assert.throws(()=>validateSql(sql));
  for(const sql of ['UPDATE T SET A=1','DELETE FROM T WHERE 1=1','CREATE ALIAS X FOR \'evil\''])assert.throws(()=>validateSql(sql,true));
});
test('Database profile private, encrypted password omitted from API and only allowlisted hosts admitted',async()=>{
  assert.equal((await request(endpoint('database'),'PUT',{type:'oracle12',host:'bad-host',port:1521,target:'ORCL'})).status,403);
  assert.equal((await request(endpoint('database'),'PUT',{type:'oracle12',host:'127.0.0.1',port:1521,target:'ORCL',username:'tester',password:'test-secret-only'})).status,200);
  const profile=(await request(endpoint('database'))).body;assert.equal(profile.hasPassword,true);assert.equal(profile.secret,undefined);assert.equal(profile.password,undefined);
  const file=path.join(config.dataDirectory,'workspaces',alice.user.id,p.id,'metadata','database','database-profile.json');assert.doesNotMatch(await fs.readFile(file,'utf8'),/test-secret-only/);
  assert.equal((await request(endpoint('database'),'GET',null,bob)).status,404);
  assert.equal((await request(endpoint('database'),'PUT',{type:'demo',schema:'PUBLIC',allowWrites:true})).status,200);
});
test('数据库会话独立切换且保留默认历史和数据库配置',async()=>{
  const original=(await request(endpoint('db-conversations'))).body;assert.equal(original.activeId,'legacy');
  const created=await request(endpoint('db-conversations'),'POST',{name:'第二个数据库会话'});assert.equal(created.status,201);const id=created.body.conversation.id;
  assert.equal((await request(endpoint('db-conversations'))).body.activeId,id);assert.equal((await request(endpoint('db-chat'))).body.messages.length,0);assert.equal((await request(endpoint('database'))).body.configured,true);
  assert.equal((await request(endpoint('db-conversation'),'PUT',{id},bob)).status,404);
  assert.equal((await request(endpoint('db-conversation'),'PUT',{id:'legacy'})).status,200);assert.equal((await request(endpoint('db-conversations'))).body.activeId,'legacy');assert.equal((await request(endpoint('conversations'))).body.activeId,'legacy');
});
test('Actual H2 JDBC catalog, multi-column schema, table contents and query work',async()=>{
  assert.equal((await request(endpoint('db-test'),'POST',{})).body.product,'H2');
  assert.ok((await request(endpoint('db-tables'))).body.tables.some(t=>t.name==='CW_STAFF'));
  assert.equal((await request(endpoint('db-columns')+'?table=CW_STAFF')).body.columns.length,3);
  assert.equal((await request(endpoint('db-preview')+'?table=CW_STAFF')).body.rows.length,2);
  assert.equal((await request(endpoint('db-query'),'POST',{sql:'SELECT COUNT(*) AS TOTAL FROM CW_STAFF'})).body.rows[0][0],'2');
  assert.equal((await request(endpoint('db-query'),'POST',{sql:'DELETE FROM CW_STAFF'})).status,400);
  const badQuery=await request(endpoint('db-query'),'POST',{sql:'SELECT UNKNOWN_COLUMN FROM CW_STAFF'});assert.equal(badQuery.status,400);assert.match(badQuery.body.error,/SQLState=.*错误码=/);
});
test('SQL proposals do not write before confirmation; consumed confirmations cannot execute twice',async()=>{
  const staged=(await request(endpoint('db-propose'),'POST',{sql:"UPDATE CW_STAFF SET NAME='确认后修改' WHERE ID=1",reason:'测试'})).body;
  assert.notEqual((await request(endpoint('db-preview')+'?table=CW_STAFF')).body.rows[0][1],'确认后修改');
  assert.equal((await request(endpoint('db-confirm'),'POST',{id:staged.id},bob)).status,404);
  assert.equal((await request(endpoint('db-confirm'),'POST',{id:staged.id})).status,200);
  assert.equal((await request(endpoint('db-confirm'),'POST',{id:staged.id})).status,409);
  assert.equal((await request(endpoint('db-query'),'POST',{sql:'SELECT NAME FROM CW_STAFF WHERE ID=1'})).body.rows[0][0],'确认后修改');
  const ddl=(await request(endpoint('db-propose'),'POST',{sql:'CREATE TABLE CW_TEST (ID INT)',reason:'测试结构'})).body;
  assert.equal((await request(endpoint('db-confirm'),'POST',{id:ddl.id})).status,200);
});
test('Changing profile invalidates prior proposals; readonly profile cannot propose writes',async()=>{
  const item=(await request(endpoint('db-propose'),'POST',{sql:'DELETE FROM CW_STAFF WHERE ID=2',reason:'测试'})).body;
  await request(endpoint('database'),'PUT',{type:'demo',schema:'PUBLIC',allowWrites:false});
  assert.equal((await request(endpoint('db-confirm'),'POST',{id:item.id})).status,409);
  assert.equal((await request(endpoint('db-propose'),'POST',{sql:'DELETE FROM CW_STAFF WHERE ID=2'})).status,403);
  await request(endpoint('db-discard'),'POST',{});
});
test('Database Harness uses real query tools, separate history and persistent multi-turn context',async()=>{
  assert.equal((await request(endpoint('db-chat'),'POST',{text:'数据库测试查询'})).status,202);const state=await done();assert.equal(state.status,'completed',JSON.stringify(state.messages.at(-1)));assert.match(state.messages.at(-1).assistant,/2/);
  assert.ok(mock.requests.some(r=>r.tools?.some(t=>t.function.name==='db_query')));
  assert.ok((await request(endpoint('db-result'))).body.rows);
  assert.equal((await request(endpoint('chat'))).body.messages.length,0);
  const skill=(await request('/api/skills','POST',{format:'markdown',content:'---\nname: db-test-check\ndescription: Check database queries safely.\n---\nNever bypass confirmation.'})).body.skill;
  await request(endpoint('db-chat'),'POST',{text:'记住暗号 BLUE-42',skillIds:[skill.id]});await done();assert.ok(mock.requests.some(r=>r.tools?.some(t=>t.function.name==='read_skill')&&JSON.stringify(r.messages).includes('db-test-check')));
  await request(endpoint('db-chat'),'POST',{text:'暗号是什么？'});assert.match((await done()).messages.at(-1).assistant,/BLUE-42/);
},{timeout:45000});
test('SVN host policy, authentication in URL and unauthorized settings are rejected; failed imports recover',async()=>{
  assert.throws(()=>svnUrl('file:///tmp/repo',config));assert.throws(()=>svnUrl('http://user:pass@127.0.0.1/repo',config));assert.throws(()=>svnUrl('http://unapproved/repo',config));
  assert.equal((await request('/api/services','PUT',{allowedHosts:['localhost'],svnUrl:'http://localhost/repo'},bob)).status,403);
  const r=await request('/api/projects','POST',{name:'失败模板',template:'svn',url:'http://127.0.0.1:1/repo'});assert.equal(r.status,201);
  let status;for(let i=0;i<100;i++){status=(await request('/api/projects/'+r.body.project.id+'/import-status')).body.project;if(status.importStatus==='failed')break;await new Promise(r=>setTimeout(r,100));}assert.equal(status.importStatus,'failed');assert.match(status.importError,/连接|操作/);
  assert.equal((await request('/api/projects/'+r.body.project.id+'/import-status','GET',null,bob)).status,404);
},{timeout:20000});
test('Actual SVNKit exports a tiny local repository without .svn working-copy files',async()=>{
  const fixture=path.join(appRoot,'bridge','test-fixture.jar');await fs.access(fixture);
  const java=await javaExecutable(config);
  const url=await new Promise((resolve,reject)=>{const child=spawn(java,['-cp',[fixture,path.join(appRoot,'bridge','codewise-bridge.jar')].join(process.platform==='win32'?';':':'),'internal.codewise.SvnFixture',path.join(temp,'svn-repo'),path.join(temp,'svn-source')],{windowsHide:true});let out='';child.stdout.on('data',d=>out+=d);child.on('error',reject);child.on('exit',code=>code===0?resolve(out.trim()):reject(new Error('Fixture failed')));});
  const destination=path.join(temp,'svn-export');assert.equal((await bridge(config,{action:'svn',url,destination})).revision,1);assert.equal(await fs.readFile(path.join(destination,'模板说明.txt'),'utf8'),'示例项目测试模板');assert.ok(!(await fs.readdir(destination)).includes('.svn'));
},{timeout:20000});

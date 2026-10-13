import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import { once } from 'node:events';
import { createApp, appRoot, loadConfig } from '../src/server.mjs';
import { safeRelative,safePath,extractZip } from '../src/storage.mjs';
import { readRange,stageText,stageDelete } from '../src/project-tools.mjs';
import { createMockModel } from '../scripts/mock-model.mjs';
import yazl from 'yazl';
let temp,app,mock,base,alice,bob,project,config;
async function request(route,method='GET',data,account=alice){
  const headers={};if(account){headers.Cookie=account.cookie;headers['X-CSRF-Token']=account.csrf;}
  if(data&&!(data instanceof FormData))headers['Content-Type']='application/json';
  const response=await fetch(base+route,{method,headers,body:data?(data instanceof FormData?data:JSON.stringify(data)):undefined});
  const body=response.headers.get('Content-Type')?.includes('application/json')?await response.json():Buffer.from(await response.arrayBuffer());
  return {response,body};
}
async function register(username){const result=await request('/api/register','POST',{username,password:'strong-password-123'},null);assert.equal(result.response.status,200);return {...result.body,cookie:result.response.headers.get('set-cookie').split(';')[0]};}
async function waitTask(){for(let i=0;i<120;i++){const {body}=await request('/api/projects/'+project.id+'/chat');if(body.status!=='running'){return body;}await new Promise(r=>setTimeout(r,250));}throw new Error('task did not settle');}
async function waitWorker(){for(let i=0;i<100;i++){if(!app.tasks.active.size)return;await new Promise(r=>setTimeout(r,100));}throw new Error('worker did not exit');}
before(async()=>{
  temp=await fs.mkdtemp(path.join(os.tmpdir(),'codewise-web-test-'));
  mock=createMockModel();mock.server.listen(0,'127.0.0.1');await once(mock.server,'listening');
  config=await loadConfig();config.dataDirectory=path.join(temp,'data');config.model={baseUrl:'http://127.0.0.1:'+mock.server.address().port+'/v1',name:'codewise-test-model',apiKey:'',contextWindow:32768,maxTokens:4096};
  const testRoot=path.join(temp,'app');await fs.mkdir(testRoot);await fs.symlink(path.join(appRoot,'public'),path.join(testRoot,'public'),'junction');
  app=await createApp(config,testRoot);app.server.listen(0,'127.0.0.1');await once(app.server,'listening');base='http://127.0.0.1:'+app.server.address().port;
}, {timeout:30000});
after(async()=>{await app?.close();await new Promise(r=>mock?.server.close(r));await fs.rm(temp,{recursive:true,force:true});});
test('登录页和本地静态资源可访问，不使用外部 CDN',async()=>{const result=await request('/', 'GET',null,null);assert.equal(result.response.status,200);assert.match(result.body.toString(),/AI Coding for Win7/);assert.doesNotMatch(result.body.toString(),/https:\/\//);});
test('账号使用个人空间，首个账号为管理员',async()=>{alice=await register('alice');bob=await register('bob');assert.equal(alice.user.admin,true);assert.equal(bob.user.admin,false);const users=JSON.parse(await fs.readFile(path.join(config.dataDirectory,'users.json'),'utf8'));assert.ok(users.every(u=>!u.password&&u.hash&&u.salt));});
test('未登录和 CSRF 校验阻止非法写入',async()=>{assert.equal((await request('/api/projects','GET',null,null)).response.status,401);assert.equal((await request('/api/projects','POST',{name:'bad'},{cookie:alice.cookie,csrf:'bad'})).response.status,403);});
test('创建项目且其他账号不能访问',async()=>{const result=await request('/api/projects','POST',{name:'Harness 测试项目'});assert.equal(result.response.status,201);project=result.body.project;assert.equal((await request('/api/projects/'+project.id+'/files','GET',null,bob)).response.status,404);assert.equal((await request('/api/projects','GET',null,bob)).body.projects.length,0);});
test('模型设置只允许管理员访问，API 密钥不返回浏览器',async()=>{assert.equal((await request('/api/settings','GET',null,bob)).response.status,403);assert.equal((await request('/api/settings')).body.model.apiKey,'');assert.equal((await request('/api/settings/test','POST',{})).response.status,200);});
test('拖拽上传文件，冲突不自动覆盖',async()=>{let form=new FormData();form.append('files',new Blob(['original\n']),'hello.txt');assert.equal((await request('/api/projects/'+project.id+'/upload','POST',form)).response.status,200);form=new FormData();form.append('files',new Blob(['other']),'hello.txt');assert.equal((await request('/api/projects/'+project.id+'/upload','POST',form)).response.status,409);const file=await request('/api/projects/'+project.id+'/file?raw=1&path=hello.txt');assert.equal(file.body.content,'original\n');});
test('路径穿越、绝对路径和 Windows 特殊名称被拒绝',async()=>{for(const value of ['../secret','/etc/passwd','C:\\secret','a/../b','CON.txt','file.','a//b'])assert.throws(()=>safeRelative(value));assert.equal((await request('/api/projects/'+project.id+'/file?path=..%2Fusers.json')).response.status,400);});
test('上传项目 ZIP 后自动解压，支持中文嵌套目录',async()=>{const zip=new yazl.ZipFile();zip.addBuffer(Buffer.from('中文项目'),'项目/说明.md');zip.end();const chunks=[];for await(const chunk of zip.outputStream)chunks.push(chunk);const form=new FormData();form.append('files',new Blob(chunks),'project.zip');assert.equal((await request('/api/projects/'+project.id+'/upload','POST',form)).response.status,200);assert.ok((await request('/api/projects/'+project.id+'/files')).body.files.some(f=>f.path==='项目/说明.md'));});
test('大文件按指定行读取，不先截掉前文',async()=>{const directory=path.join(temp,'range');await fs.mkdir(directory);await fs.writeFile(path.join(directory,'large.txt'),Array.from({length:10000},(_,i)=>'line '+(i+1)).join('\n'));const result=await readRange(directory,'large.txt',9500,5);assert.match(result.text,/9500: line 9500/);assert.equal(result.nextLine,9505);});
test('真实 Harness 经流式模型协议完成查找、读取和暂存修改',async()=>{const result=await request('/api/projects/'+project.id+'/chat','POST',{text:'请修改示例文件 hello.txt'});assert.equal(result.response.status,202);const chat=await waitTask();assert.equal(chat.status,'completed',JSON.stringify(chat.messages.at(-1)));assert.match(chat.messages.at(-1).assistant,/待确认/);await waitWorker();const proposals=await request('/api/projects/'+project.id+'/proposals');assert.equal(proposals.body.files.length,1,JSON.stringify(chat.messages.at(-1)));assert.equal(proposals.body.files[0].content,'Hello from Harness\n');assert.equal((await request('/api/projects/'+project.id+'/file?raw=1&path=hello.txt')).body.content,'original\n');assert.ok(mock.requests.some(r=>r.tools?.some(t=>t.function?.name==='propose_file')));}, {timeout:45000});
test('确认应用、ZIP 下载和恢复原版本',async()=>{assert.equal((await request('/api/projects/'+project.id+'/apply','POST',{})).response.status,200);assert.equal((await request('/api/projects/'+project.id+'/file?raw=1&path=hello.txt')).body.content,'Hello from Harness\n');const zip=await request('/api/projects/'+project.id+'/download');assert.equal(zip.response.status,200);const archive=path.join(temp,'download.zip'),dest=path.join(temp,'download');await fs.writeFile(archive,zip.body);await fs.mkdir(dest);await extractZip(archive,dest,config);assert.equal(await fs.readFile(path.join(dest,'hello.txt'),'utf8'),'Hello from Harness\n');assert.equal((await request('/api/projects/'+project.id+'/undo','POST',{})).response.status,200);assert.equal((await request('/api/projects/'+project.id+'/file?raw=1&path=hello.txt')).body.content,'original\n');});
test('Harness 进程重启后保留完整会话上下文',async()=>{await request('/api/projects/'+project.id+'/chat','POST',{text:'记住暗号 BLUE-42'});assert.equal((await waitTask()).status,'completed');await waitWorker();await request('/api/projects/'+project.id+'/chat','POST',{text:'暗号是什么？'});const chat=await waitTask();assert.equal(chat.status,'completed',JSON.stringify(chat.messages.at(-1)));assert.match(chat.messages.at(-1).assistant,/BLUE-42/);await waitWorker();}, {timeout:60000});
test('未配置模型立即拒绝消息，不无限等待',async()=>{const model=config.model;config.model={...model,name:''};try{const result=await request('/api/projects/'+project.id+'/chat','POST',{text:'你好'});assert.equal(result.response.status,400);assert.match(result.body.error,/配置/);}finally{config.model=model;}});
test('未授权任务不向模型提供执行工具；性能记录包含首输出、请求大小和工具时间',async()=>{
 const state=(await request('/api/projects/'+project.id+'/chat')).body,last=state.messages.at(-1);assert.ok(last.metrics.totalMs>0);assert.ok(last.metrics.firstTextMs>=0);assert.ok(last.metrics.modelSteps.length);assert.ok(last.metrics.modelSteps.some(s=>s.requestCharacters>0&&s.firstDeltaMs>=0));const withTools=state.messages.find(t=>t.metrics?.toolCalls.length);assert.ok(withTools);assert.ok(withTools.metrics.toolCalls.every(t=>t.durationMs>=0));
 assert.ok(mock.requests.some(r=>r.tools?.length));assert.ok(mock.requests.filter(r=>r.tools?.length).every(r=>!r.tools.some(t=>t.function?.name==='run_command')));
});
test('预览轮询只返回文件路径，不反复发送原文件和完整修改内容',async()=>{
 const result=await request('/api/projects/'+project.id+'/proposals?summary=1');assert.equal(result.response.status,200);assert.ok(result.body.files.every(f=>f.original===undefined&&f.content===undefined));
});
test('图片以多模态内容进入真实 Harness 请求',async()=>{const sharp=(await import('sharp')).default;const image=await sharp({create:{width:8,height:8,channels:3,background:'#336699'}}).png().toBuffer();const result=await request('/api/projects/'+project.id+'/chat','POST',{text:'图片测试',images:[{name:'test.png',mimeType:'image/png',data:image.toString('base64')}]});assert.equal(result.response.status,202);const chat=await waitTask();assert.equal(chat.status,'completed',JSON.stringify(chat.messages.at(-1)));assert.match(chat.messages.at(-1).assistant,/图片已/);await waitWorker();},{timeout:45000});
test('中断任务后可以继续发消息并恢复会话',async()=>{await request('/api/projects/'+project.id+'/chat','POST',{text:'等待取消测试'});await new Promise(r=>setTimeout(r,700));await request('/api/projects/'+project.id+'/stop','POST',{});const interrupted=await waitTask();assert.equal(interrupted.status,'cancelled');await waitWorker();await request('/api/projects/'+project.id+'/chat','POST',{text:'暗号是什么？'});const continued=await waitTask();assert.equal(continued.status,'completed',JSON.stringify(continued.messages.at(-1)));assert.match(continued.messages.at(-1).assistant,/BLUE-42/);await waitWorker();},{timeout:45000});
test('关闭自主注册后不能创建新用户',async()=>{app.auth.allowRegistration=false;const result=await request('/api/register','POST',{username:'third',password:'strong-password-123'},null);assert.equal(result.response.status,403);});
test('ZIP 链接与超出解压容量的内容被拒绝',async()=>{
  const linkZip=new yazl.ZipFile();linkZip.addBuffer(Buffer.from('outside'),'link',{mode:0o120777});linkZip.end();const buffers=[];for await(const chunk of linkZip.outputStream)buffers.push(chunk);
  const archive=path.join(temp,'link.zip'),dest=path.join(temp,'links');await fs.writeFile(archive,Buffer.concat(buffers));await fs.mkdir(dest);await assert.rejects(()=>extractZip(archive,dest,config),/链接/);
  const bigZip=new yazl.ZipFile();bigZip.addBuffer(Buffer.alloc(2048),'big.txt');bigZip.end();const parts=[];for await(const chunk of bigZip.outputStream)parts.push(chunk);
  const big=path.join(temp,'big.zip');await fs.writeFile(big,Buffer.concat(parts));await assert.rejects(()=>extractZip(big,dest,{...config,maxExpandedMB:0.001}),/超过限制/);
});
test('符号链接不能让文件工具进入工作区之外',async()=>{
  const root=path.join(temp,'link-root'),outside=path.join(temp,'outside');await fs.mkdir(root);await fs.mkdir(outside);await fs.writeFile(path.join(outside,'secret.txt'),'secret');
  await fs.symlink(outside,path.join(root,'alias'),process.platform==='win32'?'junction':'dir');
  await assert.rejects(()=>safePath(root,'alias/secret.txt'),/符号链接/);
});
test('Skills API 私人上传可选择，其他账号不能引用或删除',async()=>{
  const skill=(await request('/api/skills','POST',{format:'markdown',content:'---\nname: personal-review\ndescription: Review files.\n---\nRead before changing.'})).body.skill;
  assert.ok(skill.id);
  assert.equal((await request('/api/skills','GET',null,bob)).body.skills.length,0);
  assert.equal((await request('/api/skills/'+skill.id,'DELETE',null,bob)).response.status,404);
  assert.equal((await request('/api/projects/'+project.id+'/chat','POST',{text:'test',skillIds:[skill.id]},bob)).response.status,404);
  assert.equal((await request('/api/skills/'+skill.id,'DELETE')).response.status,200);
});
test('达到输出上限会自动续接而不是误报完成或丢弃会话',async()=>{
  await request('/api/projects/'+project.id+'/chat','POST',{text:'输出截断测试'});
  const state=await waitTask(),last=state.messages.at(-1);
  assert.equal(state.status,'completed',JSON.stringify(last));assert.match(last.assistant,/第一段/);assert.match(last.assistant,/续接完成/);assert.equal(last.outputContinuations,1);await waitWorker();
},{timeout:30000});
test('时间预算暂停可恢复，不伪装成网络失败',async()=>{
  const timeout=config.taskTimeoutSeconds;config.taskTimeoutSeconds=1;
  try{await request('/api/projects/'+project.id+'/chat','POST',{text:'等待取消测试'});const state=await waitTask();assert.equal(state.status,'paused');await waitWorker();}
  finally{config.taskTimeoutSeconds=timeout;}
  await request('/api/projects/'+project.id+'/chat','POST',{text:'暗号是什么？'});assert.match((await waitTask()).messages.at(-1).assistant,/BLUE-42/);await waitWorker();
},{timeout:30000});
test('模型无有效输出达到等待预算会暂停并保留历史，而非无限等待',async()=>{
 const previous=config.modelIdleTimeoutSeconds;config.modelIdleTimeoutSeconds=0.3;
 try{await request('/api/projects/'+project.id+'/chat','POST',{text:'等待取消测试'});const state=await waitTask();assert.equal(state.status,'paused');assert.match(state.messages.at(-1).error,/没有返回有效输出/);assert.ok(state.messages.length>0);await waitWorker();}
 finally{config.modelIdleTimeoutSeconds=previous;}
},{timeout:30000});
test('同项目新对话上下文独立，旧对话保留且其他用户不能切换',async()=>{
  const created=await request('/api/projects/'+project.id+'/conversations','POST',{name:'新任务'});assert.equal(created.response.status,201);
  const conversation=created.body.conversation;
  assert.equal((await request('/api/projects/'+project.id+'/chat')).body.messages.length,0);
  await request('/api/projects/'+project.id+'/chat','POST',{text:'暗号是什么？'});assert.doesNotMatch((await waitTask()).messages.at(-1).assistant,/BLUE-42/);await waitWorker();
  assert.equal((await request('/api/projects/'+project.id+'/conversation','PUT',{id:conversation.id},bob)).response.status,404);
  await request('/api/projects/'+project.id+'/conversation','PUT',{id:'legacy'});
  assert.ok((await request('/api/projects/'+project.id+'/chat')).body.messages.length>2);
  assert.equal((await request('/api/projects/'+project.id+'/conversations')).body.activeId,'legacy');
},{timeout:30000});
test('文件与目录可移动、空目录显示；拒绝重名、越界、自身子目录及跨用户',async()=>{
 const item=(await request('/api/projects','POST',{name:'tree-test'})).body.project,base='/api/projects/'+item.id;
 await request(base+'/file','PUT',{path:'folder/a.txt',content:'TREE_CONTENT'});await request(base+'/file','PUT',{path:'other/b.txt',content:'KEEP'});
 assert.equal((await request(base+'/move','POST',{from:'folder/a.txt',to:'other/a.txt'},bob)).response.status,404);
 assert.equal((await request(base+'/move','POST',{from:'folder',to:'folder/child'})).response.status,400);
 assert.equal((await request(base+'/move','POST',{from:'folder/a.txt',to:'../outside.txt'})).response.status,400);
 assert.equal((await request(base+'/move','POST',{from:'folder/a.txt',to:'other/b.txt'})).response.status,409);
 assert.equal((await request(base+'/move','POST',{from:'folder/a.txt',to:'other/a.txt'})).response.status,200);
 const listed=(await request(base+'/files')).body;assert.ok(listed.directories.includes('folder'));assert.ok(listed.files.some(f=>f.path==='other/a.txt'));
 assert.equal((await request(base+'/move','POST',{from:'other',to:'renamed'})).response.status,200);
 assert.equal((await request(base+'/copy','POST',{from:'renamed/a.txt',to:'副本.txt'})).response.status,200);
 assert.equal((await request(base+'/copy','POST',{from:'renamed/a.txt',to:'副本.txt'})).response.status,409);
 assert.match((await request(base+'/file?path=renamed/a.txt&raw=1')).body.content||'',/TREE_CONTENT/);
 const ownRoot=path.join(config.dataDirectory,'workspaces',alice.user.id,item.id);await stageText(path.join(ownRoot,'files'),path.join(ownRoot,'metadata'),'renamed/a.txt','PENDING_CHANGE');
 assert.equal((await request(base+'/move','POST',{from:'renamed/a.txt',to:'a.txt'})).response.status,409);
});
test('浏览器UTF8上传中文目录与文件名不乱码',async()=>{
 const item=(await request('/api/projects','POST',{name:'中文上传测试'})).body.project,form=new FormData();form.append('files',new Blob(['UTF8_CONTENT']),'资料目录/中文文件.txt');const base='/api/projects/'+item.id;assert.equal((await request(base+'/upload','POST',form)).response.status,200);const listed=(await request(base+'/files')).body;assert.ok(listed.files.some(f=>f.path==='资料目录/中文文件.txt'));assert.ok(listed.directories.includes('资料目录'));
});
test('官方上下文压缩实际产生摘要，保留网页历史并可继续对话',async()=>{
  await request('/api/projects/'+project.id+'/chat','POST',{text:'上下文压力测试：'+('历史分析材料。'.repeat(1500))});assert.equal((await waitTask()).status,'completed');await waitWorker();
  const before=(await request('/api/projects/'+project.id+'/chat')).body.messages.length;
  await request('/api/projects/'+project.id+'/chat','POST',{text:'/compact'});
  const compacted=await waitTask();assert.equal(compacted.status,'completed',JSON.stringify(compacted.messages.at(-1)));assert.match(compacted.messages.at(-1).assistant,/压缩为摘要/);assert.equal(compacted.messages.length,before+1);await waitWorker();
  await request('/api/projects/'+project.id+'/chat','POST',{text:'暗号是什么？'});assert.match((await waitTask()).messages.at(-1).assistant,/BLUE-42/);await waitWorker();
},{timeout:45000});

import {test,before,after} from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs/promises';
import path from 'node:path';
import os from 'node:os';
import {once} from 'node:events';
import {createApp,loadConfig} from '../src/server.mjs';
import {stageDelete,stageText} from '../src/project-tools.mjs';
import {createMockModel} from '../scripts/mock-model.mjs';
let temp,config,app,mock,base,alice,bob;
async function request(route,method='GET',data,account=alice){const headers={};if(account){headers.Cookie=account.cookie;headers['X-CSRF-Token']=account.csrf;}if(data)headers['Content-Type']='application/json';const response=await fetch(base+route,{method,headers,body:data?JSON.stringify(data):undefined});return {response,body:await response.json()};}
before(async()=>{temp=await fs.mkdtemp(path.join(os.tmpdir(),'codewise-delete-'));config=await loadConfig();config.dataDirectory=path.join(temp,'data');mock=createMockModel();mock.server.listen(0,'127.0.0.1');await once(mock.server,'listening');config.model={baseUrl:'http://127.0.0.1:'+mock.server.address().port+'/v1',name:'test',apiKey:'',contextWindow:32768,maxTokens:4096};app=await createApp(config);app.server.listen(0,'127.0.0.1');await once(app.server,'listening');base='http://127.0.0.1:'+app.server.address().port;for(const name of ['alice','bob']){const r=await request('/api/register','POST',{username:name,password:'strong-password-123'},null),account={...r.body,cookie:r.response.headers.get('set-cookie').split(';')[0]};if(name==='alice')alice=account;else bob=account;}});
after(async()=>{await app?.close();await new Promise(r=>mock.server.close(r));await fs.rm(temp,{recursive:true,force:true});});
async function project(){const p=(await request('/api/projects','POST',{name:'删除验证'})).body.project,root=path.join(config.dataDirectory,'workspaces',alice.user.id,p.id);return {route:'/api/projects/'+p.id,files:path.join(root,'files'),meta:path.join(root,'metadata')};}
test('右键删除须确认、账号隔离、目录和二进制可恢复且不覆盖',async()=>{
 const {route,files,meta}=await project();await fs.mkdir(path.join(files,'目录'));await fs.writeFile(path.join(files,'目录','binary.dat'),Buffer.from([0,1,2]));await fs.mkdir(path.join(files,'目录','空目录'));
 assert.equal((await request(route+'/trash','POST',{path:'目录'})).response.status,400);assert.equal((await request(route+'/trash','POST',{path:'../outside',confirm:true})).response.status,400);assert.equal((await request(route+'/trash','POST',{path:'目录',confirm:true},bob)).response.status,404);
 const removed=await request(route+'/trash','POST',{path:'目录',confirm:true});assert.equal(removed.response.status,200);await assert.rejects(()=>fs.stat(path.join(files,'目录')),/ENOENT/);assert.equal((await request(route+'/trash')).body.items.length,1);assert.equal((await request(route+'/trash','GET',null,bob)).response.status,404);
 await fs.mkdir(path.join(files,'目录'));assert.equal((await request(route+'/restore-trash','POST',{id:removed.body.item.id})).response.status,409);await fs.rmdir(path.join(files,'目录'));assert.equal((await request(route+'/restore-trash','POST',{id:removed.body.item.id})).response.status,200);assert.deepEqual(await fs.readFile(path.join(files,'目录','binary.dat')),Buffer.from([0,1,2]));assert.ok((await fs.stat(path.join(files,'目录','空目录'))).isDirectory());
 await stageText(files,meta,'new.txt','pending');assert.equal((await request(route+'/trash','POST',{path:'目录',confirm:true})).response.status,409);await request(route+'/discard','POST',{});
 const outside=path.join(temp,'outside');await fs.mkdir(outside);await fs.symlink(outside,path.join(files,'alias'),process.platform==='win32'?'junction':'dir');assert.equal((await request(route+'/trash','POST',{path:'alias',confirm:true})).response.status,400);
});
test('AI删除经真实Harness协议暂存，确认前不删，冲突拒绝，应用后可恢复',async()=>{
 const {route,files,meta}=await project();await fs.writeFile(path.join(files,'待删除.txt'),'保留原文');assert.equal((await request(route+'/chat','POST',{text:'删除工具协议测试'})).response.status,202);
 let chat;for(let i=0;i<150;i++){chat=(await request(route+'/chat')).body;if(chat.status!=='running')break;await new Promise(r=>setTimeout(r,200));}assert.equal(chat.status,'completed',JSON.stringify(chat.messages.at(-1)));for(let i=0;i<100&&app.tasks.active.size;i++)await new Promise(r=>setTimeout(r,100));
 assert.equal(await fs.readFile(path.join(files,'待删除.txt'),'utf8'),'保留原文');const proposed=(await request(route+'/proposals')).body.files;assert.equal(proposed[0].operation,'delete');assert.equal(proposed[0].content,'');assert.ok(mock.requests.some(r=>r.tools?.some(t=>t.function?.name==='delete_file')));
 await fs.writeFile(path.join(files,'待删除.txt'),'后续编辑');assert.equal((await request(route+'/apply','POST',{})).response.status,409);await fs.writeFile(path.join(files,'待删除.txt'),'保留原文');assert.equal((await request(route+'/apply','POST',{})).response.status,200);await assert.rejects(()=>fs.stat(path.join(files,'待删除.txt')),/ENOENT/);
 await fs.writeFile(path.join(files,'待删除.txt'),'新同名文件');assert.equal((await request(route+'/undo','POST',{})).response.status,409);await fs.unlink(path.join(files,'待删除.txt'));assert.equal((await request(route+'/undo','POST',{})).response.status,200);assert.equal(await fs.readFile(path.join(files,'待删除.txt'),'utf8'),'保留原文');
 await fs.writeFile(path.join(files,'二进制.dat'),Buffer.from([0,255]));await stageDelete(files,meta,'二进制.dat','用户要求');assert.equal((await request(route+'/apply','POST',{})).response.status,200);assert.equal((await request(route+'/undo','POST',{})).response.status,200);assert.deepEqual(await fs.readFile(path.join(files,'二进制.dat')),Buffer.from([0,255]));
},{timeout:45000});

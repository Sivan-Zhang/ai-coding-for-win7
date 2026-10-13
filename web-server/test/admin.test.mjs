import {test} from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import {once} from 'node:events';
import {createApp,loadConfig} from '../src/server.mjs';
test('管理后台权限、统计、停用、角色与密码重置不泄露凭据',async()=>{
 const temp=await fs.mkdtemp(path.join(os.tmpdir(),'cw-admin-'));const config=await loadConfig();config.dataDirectory=temp;config.allowRegistration=true;config.execution={backend:'disabled'};const app=await createApp(config);app.server.listen(0,'127.0.0.1');await once(app.server,'listening');const base='http://127.0.0.1:'+app.server.address().port;
 async function req(route,method='GET',body,session){const r=await fetch(base+route,{method,headers:{'Content-Type':'application/json',...(session?{Cookie:session.cookie,'X-CSRF-Token':session.csrf}:{})},body:body?JSON.stringify(body):undefined});return {status:r.status,data:await r.json(),cookie:r.headers.get('set-cookie')?.split(';')[0]};}
 try{
  const a=await req('/api/register','POST',{username:'admin-test',password:'test-password-123'}),b=await req('/api/register','POST',{username:'normal-test',password:'test-password-123'});const admin={...a.data,cookie:a.cookie},normal={...b.data,cookie:b.cookie},route='/api/admin/users/'+normal.user.id;
  assert.equal((await req('/api/admin/overview')).status,401);assert.equal((await req('/api/admin/overview','GET',null,normal)).status,403);
  await req('/api/projects','POST',{name:'普通用户测试空间'},normal);const overview=await req('/api/admin/overview','GET',null,admin);assert.equal(overview.data.projectCount,1);assert.equal(overview.data.users.length,2);assert.equal(overview.data.users[0].hash,undefined);assert.equal(overview.data.users[0].salt,undefined);
  assert.equal((await req('/api/admin/users/'+admin.user.id,'PUT',{admin:false},admin)).status,400);
  assert.equal((await req(route,'PUT',{disabled:true},admin)).status,200);assert.equal((await req('/api/me','GET',null,normal)).status,401);assert.equal((await req('/api/login','POST',{username:'normal-test',password:'test-password-123'})).status,401);
  assert.equal((await req(route,'PUT',{disabled:false,password:'changed-password-456'},admin)).status,200);const login=await req('/api/login','POST',{username:'normal-test',password:'changed-password-456'});assert.equal(login.status,200);
  const session={...login.data,cookie:login.cookie};assert.equal((await req(route,'PUT',{admin:true},admin)).status,200);assert.equal((await req('/api/me','GET',null,session)).status,401);
  const audit=JSON.stringify((await req('/api/admin/overview','GET',null,admin)).data.audit);assert.doesNotMatch(audit,/changed-password|test-password/);assert.match(audit,/重置密码/);
 }finally{await app.close();await fs.rm(temp,{recursive:true,force:true});}
});

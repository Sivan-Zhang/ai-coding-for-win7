import {test} from 'node:test';import assert from 'node:assert/strict';import fs from 'node:fs/promises';import os from 'node:os';import path from 'node:path';
import {Usage,featureFor} from '../src/usage.mjs';
test('活跃时长服务端计时、多会话去重、空闲断线不补算、持久化与90天边界',async()=>{
 const dir=await fs.mkdtemp(path.join(os.tmpdir(),'cw-usage-'));let now=Date.UTC(2026,9,15,1);const u=new Usage(dir,()=>now);try{
 await u.heartbeat('alice','s1',{active:true});now+=30000;await u.heartbeat('alice','s1',{active:true});assert.equal((await u.summary()).users.alice.activeSeconds,30);
 await u.heartbeat('alice','s2',{active:true});now+=30000;await u.heartbeat('alice','s1',{active:true});await u.heartbeat('alice','s2',{active:true});assert.equal((await u.summary()).users.alice.activeSeconds,60);await assert.rejects(()=>u.heartbeat('alice','s1',{active:true}),/频繁/);
 now+=30000;await u.heartbeat('alice','s1',{active:false});now+=30000;await u.heartbeat('alice','s1',{active:false});assert.equal((await u.summary()).users.alice.activeSeconds,90);
 now+=300000;await u.heartbeat('alice','s1',{active:true});assert.equal((await u.summary()).users.alice.activeSeconds,90);await u.event('alice','chat');await u.event('alice','database_chat');await u.event('alice','not_a_feature');const saved=await fs.readFile(path.join(dir,'usage.json'),'utf8');assert.doesNotMatch(saved,/s1|s2|prompt|password/);const reloaded=new Usage(dir,()=>now);assert.equal((await reloaded.summary()).users.alice.features.chat,1);assert.equal((await reloaded.summary()).onlineUserIds.length,0);
 now+=91*86400000;await u.event('alice','gallery_run');const summary=await u.summary(90);assert.equal(summary.trend.length,90);assert.equal(summary.users.alice.activeSeconds,0);assert.equal(summary.users.alice.lifetimeActiveSeconds,90);assert.equal(summary.features.some(f=>f.key==='chat'),false);
 }finally{await fs.rm(dir,{recursive:true,force:true});}
});
test('统计白名单不把轮询与用户自报次数当功能调用',()=>{assert.equal(featureFor('GET','/api/projects/id/chat'),undefined);assert.equal(featureFor('POST','/api/projects/id/chat','/compact'),'context_compact');assert.equal(featureFor('POST','/api/projects/id/db-chat','你好'),'database_chat');assert.equal(featureFor('GET','/api/projects/id/download'),'file_download');assert.equal(featureFor('POST','/api/usage/heartbeat'),undefined);});

import fs from 'node:fs/promises';import os from 'node:os';import path from 'node:path';import assert from 'node:assert/strict';
import {loadConfig} from '../src/server.mjs';import {Tasks} from '../src/tasks.mjs';import {saveDatabase} from '../src/services.mjs';
const config=await loadConfig(),temporary=await fs.mkdtemp(path.join(os.tmpdir(),'cw-real-db-')),files=path.join(temporary,'files'),meta=path.join(temporary,'database');await fs.mkdir(files);await fs.mkdir(meta);config.taskTimeoutSeconds=180;config.dataDirectory=temporary;
await saveDatabase(meta,{type:'demo',schema:'PUBLIC',allowWrites:false},config);const tasks=new Tasks(config);
async function turn(text){await tasks.start('database-smoke',files,meta,text,[],[],false,{meta,config:{dataDirectory:temporary,services:config.services}});const deadline=Date.now()+190000;while(Date.now()<deadline){const state=await tasks.state(meta);if(state.status!=='running'&&!tasks.running('database-smoke'))return state.messages.at(-1);await new Promise(r=>setTimeout(r,500));}throw new Error('真实模型数据库验证超时');}
try {
  const first=await turn('这是人工测试演示库，不含真实业务数据。请实际查找员工表、查看字段并查询员工总数。记录验收标记 DB-BLUE-42，最后回答人数，不能猜。');assert.equal(first.status,'completed');assert.ok(first.trace.some(t=>t.name==='db_query'));assert.match(first.assistant,/2|两|二/);
  const second=await turn('继续刚才的问题：请按部门统计人数，并告诉我刚才记录的验收标记。');assert.equal(second.status,'completed');assert.match(second.assistant,/DB-BLUE-42/);assert.ok(second.trace.some(t=>t.name==='db_query'));
  console.log(JSON.stringify({model:config.model.name,firstStatus:first.status,firstTools:first.trace.filter(t=>t.status==='called').map(t=>t.name),secondStatus:second.status,secondTools:second.trace.filter(t=>t.status==='called').map(t=>t.name),remembered:second.assistant.includes('DB-BLUE-42')},null,2));
}catch(e){console.log('真实数据库验证未通过：'+String(e.message).replaceAll(config.model.apiKey||'\u0000','[隐藏]'));process.exitCode=1;}
finally{await tasks.close();await new Promise(r=>setTimeout(r,500));await fs.rm(temporary,{recursive:true,force:true});}

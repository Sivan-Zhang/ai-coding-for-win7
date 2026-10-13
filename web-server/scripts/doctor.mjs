import fs from 'node:fs/promises';
import {loadConfig} from '../src/server.mjs';
import {probeExecution} from '../src/execution.mjs';
import {bridge} from '../src/services.mjs';
import os from 'node:os';import path from 'node:path';
const report=[];
function check(name,ok,detail){report.push({name,ok,detail});}
check('Node.js',Number(process.versions.node.split('.')[0])>=24,process.version);
check('平台',process.arch==='x64',process.platform+'/'+process.arch);
try {await import('@deepseek-ai/dsh-agent-loop');await import('@deepseek-ai/dsh-llm-pi-ai');check('Harness 核心',true,'0.2.0-rc.2');}catch(e){check('Harness 核心',false,e.message);}
try {const sharp=(await import('sharp')).default;await sharp({create:{width:2,height:2,channels:3,background:'#336699'}}).png().toBuffer();check('图片处理依赖',true,'原生图片模块可运行');}catch(e){check('图片处理依赖',false,e.message);}
const config=await loadConfig();
try {await fs.mkdir(config.dataDirectory,{recursive:true});await fs.access(config.dataDirectory,fs.constants.W_OK);check('个人工作区',true,config.dataDirectory);}catch(e){check('个人工作区',false,e.message);}
check('模型配置',!!config.model.baseUrl&&!!config.model.name,config.model.name || '尚未配置，可先启动并在网页设置');
const execution=await probeExecution(config.execution);check('隔离执行',execution.available,execution.message);
const demo=await fs.mkdtemp(path.join(os.tmpdir(),'cw-doctor-db-'));
try{const result=await bridge(config,{action:'test',driver:'org.h2.Driver',url:'jdbc:h2:mem:doctor',username:'sa',password:'',schema:'PUBLIC'});check('数据库/SVN Java桥接',result.ok,'实际JDBC自检通过，驱动仅在服务器使用');}catch(e){check('数据库/SVN Java桥接',false,e.message);}finally{await fs.rm(demo,{recursive:true,force:true});}
for(const item of report)console.log((item.ok?'[OK] ':'[!!] ')+item.name+'：'+item.detail);
if(report.some(r=>!r.ok&&!['模型配置','隔离执行'].includes(r.name)))process.exitCode=1;

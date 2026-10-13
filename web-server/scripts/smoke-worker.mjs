import {fork} from 'node:child_process';
import fs from 'node:fs/promises';
import path from 'node:path';
import os from 'node:os';
const temp=await fs.mkdtemp(path.join(os.tmpdir(),'codewise-harness-smoke-'));
await fs.mkdir(path.join(temp,'files'));await fs.mkdir(path.join(temp,'metadata'));
const child=fork(new URL('../src/harness-worker.mjs',import.meta.url),[],{stdio:['ignore','inherit','inherit','ipc']});
const timeout=setTimeout(()=>{child.kill();process.exitCode=1;},20000);
child.on('message',m=>{
  console.log(JSON.stringify(m));
  if(m.type==='ready'){clearTimeout(timeout);child.send({type:'shutdown'});}
  if(m.type==='fatal'){clearTimeout(timeout);child.kill();process.exitCode=1;}
});
child.send({type:'boot',options:{projectRoot:path.join(temp,'files'),metadataRoot:path.join(temp,'metadata'),model:{baseUrl:'http://127.0.0.1:39999/v1',name:'test-model',apiKey:'',maxTokens:4096,contextWindow:32768},sessionId:'test-session',maxFiles:100}});
child.on('exit',()=>fs.rm(temp,{recursive:true,force:true}));

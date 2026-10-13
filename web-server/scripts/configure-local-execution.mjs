import path from 'node:path';
import fs from 'node:fs/promises';
import {fileURLToPath} from 'node:url';
import {readJson,atomicJson} from '../src/storage.mjs';
import {probeExecution} from '../src/execution.mjs';
const root=fileURLToPath(new URL('../',import.meta.url)),file=path.join(root,'config.local.json');
const config=await readJson(file,{});
const version=JSON.parse(await fs.readFile(path.join(root,'package.json'),'utf8')).version;
let nodeRuntime=process.execPath;
if(process.platform==='win32') {
  nodeRuntime='runtime/node-linux';
  try{await fs.access(path.join(root,nodeRuntime));}catch{const source=path.join(root,'release/AI-Coding-for-Win7-Web-'+version+'-linux-x64/runtime/bin/node');try{await fs.access(source);}catch{throw new Error('请先准备Linux Node运行时到runtime/node-linux；不要引用可清理的历史发布目录');}await fs.mkdir(path.join(root,'runtime'),{recursive:true});await fs.copyFile(source,path.join(root,nodeRuntime));}
}
const execution={...config.execution,backend:process.platform==='win32'?'wsl-bwrap':'bwrap',distribution:process.argv[2]||'Ubuntu',nodeRuntime};
const status=await probeExecution(execution);
if(!status.available)throw new Error(status.message);
await atomicJson(file,{...config,execution});console.log(status.message+'；本机配置已保存，不进入发布包。');

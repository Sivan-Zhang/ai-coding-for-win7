import fs from 'node:fs/promises';
import {createReadStream} from 'node:fs';
import path from 'node:path';
import {fileURLToPath} from 'node:url';
import {createHash} from 'node:crypto';
import {execFile} from 'node:child_process';
import {promisify} from 'node:util';
import yauzl from 'yauzl';
const root=fileURLToPath(new URL('../',import.meta.url)),release=path.join(root,'release');
const version=JSON.parse(await fs.readFile(path.join(root,'package.json'),'utf8')).version;
const names=['AI-Coding-for-Win7-Web-'+version+'-windows-x64','AI-Coding-for-Win7-Web-'+version+'-linux-x64'];
const sum=async file=>{const hash=createHash('sha256');for await(const chunk of createReadStream(file))hash.update(chunk);return hash.digest('hex');};
const expected=new Map((await fs.readFile(path.join(release,'SHA256SUMS.txt'),'utf8')).trim().split(/\r?\n/).map(l=>[l.slice(66),l.slice(0,64)]));
for(const name of names){
 const dir=path.join(release,name),manifest=JSON.parse(await fs.readFile(path.join(dir,'BUILD.json'),'utf8'));
 if(manifest.containsUserData!==false||manifest.version!==version)throw Error('构建信息无效');
 for(const file of ['public/gallery.js','public/app.js','public/brand-gallery.css','src/gallery.mjs','src/skills.mjs','src/server.mjs','scripts/configure-local-execution.mjs'])if(await sum(path.join(root,file))!==await sum(path.join(dir,file)))throw Error('包内不是最新源码：'+file);
 for(const file of ['config.local.json','data/users.json','data/service-secret.key']){try{await fs.access(path.join(dir,file));throw Error('包内含私人配置或数据');}catch(e){if(e.code!=='ENOENT')throw e;}}
 const config=JSON.parse(await fs.readFile(path.join(dir,'config.example.json'),'utf8'));if(config.model.apiKey||config.model.baseUrl||config.model.name)throw Error('示例配置不应包含模型连接');
 const archive=name+(name.endsWith('windows-x64')?'.zip':'.tar.gz');if(await sum(path.join(release,archive))!==expected.get(archive))throw Error('压缩包校验值不匹配');
 let entries;
 if(archive.endsWith('.zip'))entries=await new Promise((resolve,reject)=>yauzl.open(path.join(release,archive),{lazyEntries:true},(e,zip)=>{if(e)return reject(e);const all=[];zip.on('error',reject);zip.on('entry',entry=>{all.push(entry.fileName);zip.readEntry();});zip.on('end',()=>resolve(all));zip.readEntry();}));
 else entries=(await promisify(execFile)('tar',['-tzf',path.join(release,archive)],{maxBuffer:20*1024*1024})).stdout.trim().split(/\r?\n/);
 if(entries.some(p=>p.startsWith(name+'/data/')||p===name+'/config.local.json'||p===name+'/.env'))throw Error('压缩包含不应分发的数据');
 for(const p of ['public/gallery.js','src/gallery.mjs','runtime/java-linux/bin/javac'+(archive.endsWith('.zip')?'':'')])if(!entries.includes(name+'/'+p))throw Error('压缩包缺少必要文件：'+p);
 console.log('[OK] '+archive+'：校验一致、最新功能文件完整、无用户数据/模型连接配置；构建 '+manifest.builtAt);
}

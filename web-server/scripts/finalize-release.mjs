// Refresh application files in already-built platform directories, then rebuild archives.
import fs from 'node:fs/promises';
import path from 'node:path';
import {fileURLToPath} from 'node:url';
import {createReadStream,createWriteStream} from 'node:fs';
import {createHash} from 'node:crypto';
import {pipeline} from 'node:stream/promises';
import {spawn} from 'node:child_process';
import yazl from 'yazl';
const root=fileURLToPath(new URL('../',import.meta.url)),release=path.join(root,'release');
const version=JSON.parse(await fs.readFile(path.join(root,'package.json'),'utf8')).version;
const names=['AI-Coding-for-Win7-Web-'+version+'-windows-x64','AI-Coding-for-Win7-Web-'+version+'-linux-x64'];
for(const name of names){
  const destination=path.join(release,name),manifest=JSON.parse(await fs.readFile(path.join(destination,'BUILD.json'),'utf8'));
  if(manifest.version!==version||manifest.containsUserData!==false)throw new Error('展开目录不是本任务构建的空白部署包');
  try{await fs.access(path.join(destination,'config.local.json'));throw new Error('部署目录有真实配置，拒绝覆盖');}catch(e){if(e.code!=='ENOENT')throw e;}
  for(const entry of ['src','public','deploy','scripts','test','package.json','package-lock.json','config.example.json','README.md','部署与迁移指南.md','验证记录.md','start.bat','start-lan.bat','start.sh','start-lan.sh','check-environment.bat','THIRD_PARTY_NOTICES.md'])await fs.cp(path.join(root,entry),path.join(destination,entry),{recursive:true});
  for(const entry of ['codewise-bridge.jar','test-fixture.jar','drivers','licenses','pom.xml','src'])await fs.cp(path.join(root,'bridge',entry),path.join(destination,'bridge',entry),{recursive:true});
  await fs.cp(path.join(root,'runtime/java-linux'),path.join(destination,'runtime/java-linux'),{recursive:true,dereference:true});
  // doctor creates only an empty data directory; never package runtime user data.
  try{if((await fs.readdir(path.join(destination,'data'))).length)throw new Error('部署目录含用户数据，请先检查');}catch(e){if(e.code!=='ENOENT')throw e;}
  await fs.writeFile(path.join(destination,'BUILD.json'),JSON.stringify({...manifest,builtAt:new Date().toISOString(),features:['应用广场','共享Skills','可恢复项目删除','统一侧栏布局'],containsUserData:false},null,2));
}
if(process.argv.includes('--sync-only')){console.log('当前源码已同步至两个空白平台包，尚未重建压缩包。');process.exit(0);}
const windows=path.join(release,names[0]),zip=new yazl.ZipFile();
console.log('最终源文件已同步，正在重新打包');
async function walk(directory,relative=''){
  for(const item of await fs.readdir(directory,{withFileTypes:true})){
    if(!relative && item.name==='data')continue;
    const full=path.join(directory,item.name),name=relative+item.name;
    if(item.isDirectory())await walk(full,name+'/');else if(item.isFile())zip.addFile(full,names[0]+'/'+name);
  }
}
await walk(windows);zip.end();await pipeline(zip.outputStream,createWriteStream(path.join(release,names[0]+'.zip')));
await new Promise((resolve,reject)=>{const child=spawn('tar',['-czf',path.join(release,names[1]+'.tar.gz'),'--exclude='+names[1]+'/data','-C',release,names[1]],{stdio:'inherit'});child.on('error',reject);child.on('exit',code=>code===0?resolve():reject(new Error('tar exited '+code)));});
const hashes=[];
for(const name of [names[0]+'.zip',names[1]+'.tar.gz']){const hash=createHash('sha256');for await(const chunk of createReadStream(path.join(release,name)))hash.update(chunk);hashes.push(hash.digest('hex')+'  '+name);}
await fs.writeFile(path.join(release,'SHA256SUMS.txt'),hashes.join('\n')+'\n');console.log(hashes.join('\n'));

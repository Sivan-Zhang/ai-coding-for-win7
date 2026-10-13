import fs from 'node:fs/promises';
import path from 'node:path';
import {createHash} from 'node:crypto';
import {createWriteStream} from 'node:fs';
import {pipeline} from 'node:stream/promises';
import {Readable} from 'node:stream';
import {spawn} from 'node:child_process';
import {fileURLToPath} from 'node:url';
import yazl from 'yazl';
const root=fileURLToPath(new URL('../',import.meta.url));
const release=path.join(root,'release');await fs.mkdir(release,{recursive:true});
const cache=path.join(root,'.build-cache');await fs.mkdir(cache,{recursive:true});
const stage=await fs.mkdtemp(path.join(release,'.build-'));
const nodeVersion='24.19.0',version=JSON.parse(await fs.readFile(path.join(root,'package.json'),'utf8')).version;
async function run(command,args,cwd=root){await new Promise((resolve,reject)=>{const child=spawn(command,args,{cwd,stdio:'inherit'});child.on('error',reject);child.on('exit',code=>code===0?resolve():reject(new Error(command+' exited '+code)));});}
async function download(url,file){
  try{await fs.access(file);return;}catch(e){if(e.code!=='ENOENT')throw e;}
  console.log('下载 '+url);
  const response=await fetch(url,{signal:AbortSignal.timeout(120000)});if(!response.ok)throw new Error('HTTP '+response.status+' '+url);
  await pipeline(Readable.fromWeb(response.body),createWriteStream(file));
}
async function sha(file){const hash=createHash('sha256');const handle=await fs.open(file);for await(const chunk of handle.createReadStream())hash.update(chunk);return hash.digest('hex');}
async function copyApp(destination){
  await fs.mkdir(destination,{recursive:true});
  for(const entry of ['src','public','deploy','scripts','test','package.json','package-lock.json','config.example.json','README.md','部署与迁移指南.md','验证记录.md','start.bat','start-lan.bat','start.sh','start-lan.sh','check-environment.bat','THIRD_PARTY_NOTICES.md'])await fs.cp(path.join(root,entry),path.join(destination,entry),{recursive:true});
  await fs.mkdir(path.join(destination,'bridge'),{recursive:true});
  for(const entry of ['codewise-bridge.jar','test-fixture.jar','drivers','licenses','pom.xml','src'])await fs.cp(path.join(root,'bridge',entry),path.join(destination,'bridge',entry),{recursive:true});
}
async function zipDirectory(directory,file){
  const zip=new yazl.ZipFile(),prefix=path.basename(directory);
  async function walk(current,relative='') {
    for(const item of await fs.readdir(current,{withFileTypes:true})) {
      const target=path.join(current,item.name),name=relative+item.name;
      if(item.isDirectory())await walk(target,name+'/');
      else if(item.isFile())zip.addFile(target,prefix+'/'+name);
    }
  }
  await walk(directory);zip.end();await pipeline(zip.outputStream,createWriteStream(file));
}
try {
  const checksResponse=await fetch('https://nodejs.org/dist/v'+nodeVersion+'/SHASUMS256.txt');if(!checksResponse.ok)throw new Error('无法下载 Node 校验表');
  const checks=await checksResponse.text();
  const linuxArchive=path.join(cache,'node-linux.tar.gz'),winExe=path.join(cache,'node.exe');
  await Promise.all([
    download('https://nodejs.org/dist/v'+nodeVersion+'/node-v'+nodeVersion+'-linux-x64.tar.gz',linuxArchive),
    download('https://nodejs.org/dist/v'+nodeVersion+'/win-x64/node.exe',winExe)
  ]);
  for(const [file,name] of [[linuxArchive,'node-v'+nodeVersion+'-linux-x64.tar.gz'],[winExe,'win-x64/node.exe']]) {
    const expected=checks.split(/\r?\n/).find(line=>line.trim().endsWith('  '+name))?.split(/\s+/)[0];
    if(!expected||await sha(file)!==expected)throw new Error('Node SHA256 校验失败：'+name);
  }
  const winName='AI-Coding-for-Win7-Web-'+version+'-windows-x64',linuxName='AI-Coding-for-Win7-Web-'+version+'-linux-x64';
  const win=path.join(stage,winName),linux=path.join(stage,linuxName);
  console.log('准备 Windows 离线目录');
  await copyApp(win);await fs.cp(path.join(root,'node_modules'),path.join(win,'node_modules'),{recursive:true,dereference:true});
  await fs.mkdir(path.join(win,'runtime'));await fs.copyFile(winExe,path.join(win,'runtime','node.exe'));
  console.log('准备 Linux 对应平台依赖');
  await copyApp(linux);
  const npmCli=process.env.npm_execpath || path.join(path.dirname(process.execPath),'node_modules','npm','bin','npm-cli.js');
  await run(process.execPath,[npmCli,'ci','--os=linux','--cpu=x64','--libc=glibc','--ignore-scripts','--omit=dev','--no-audit','--no-fund'],linux);
  const linuxRuntimeName='node-v'+nodeVersion+'-linux-x64';
  await run('tar',['-xzf',linuxArchive,'-C',stage,linuxRuntimeName+'/bin/node',linuxRuntimeName+'/LICENSE',linuxRuntimeName+'/README.md']);
  await fs.rename(path.join(stage,'node-v'+nodeVersion+'-linux-x64'),path.join(linux,'runtime'));
  // WSL testing uses Linux Node, not Windows node.exe. Include it offline too.
  await fs.copyFile(path.join(linux,'runtime','bin','node'),path.join(win,'runtime','node-linux'));
  await fs.copyFile(path.join(linux,'runtime','LICENSE'),path.join(win,'runtime','LICENSE'));
  await fs.cp(path.join(root,'runtime','java-win'),path.join(win,'runtime','java-win'),{recursive:true});
  await fs.cp(path.join(root,'runtime','jre-linux'),path.join(linux,'runtime','jre-linux'),{recursive:true,dereference:true});
  for(const destination of [win,linux])await fs.cp(path.join(root,'runtime','java-linux'),path.join(destination,'runtime','java-linux'),{recursive:true,dereference:true});
  for(const destination of [win,linux])await fs.writeFile(path.join(destination,'BUILD.json'),JSON.stringify({version,harness:'0.2.0-rc.2',node:nodeVersion,platform:destination===win?'windows-x64':'linux-x64-glibc',builtAt:new Date().toISOString(),containsUserData:false},null,2));
  console.log('打包并写入校验值');
  const winZip=path.join(release,winName+'.zip'),linuxTar=path.join(release,linuxName+'.tar.gz');
  await zipDirectory(win,winZip);
  await run('tar',['-czf',linuxTar,'-C',stage,linuxName]);
  const hashes=[];
  for(const file of [winZip,linuxTar])hashes.push(await sha(file)+'  '+path.basename(file));
  await fs.writeFile(path.join(release,'SHA256SUMS.txt'),hashes.join('\n')+'\n');
  // Keep unpacked directories for actual Windows + Ubuntu smoke tests.
  for(const [source,name] of [[win,winName],[linux,linuxName]]) {
    const destination=path.join(release,name);
    try{await fs.access(destination);throw new Error('展开目录已存在，请先检查并移动旧目录：'+destination);}catch(e){if(e.code!=='ENOENT')throw e;}
    await fs.rename(source,destination);
  }
  console.log('完成：'+winZip+'\n'+linuxTar+'\n部署包不含用户账号、项目或模型密钥。');
} finally {
  const target=path.resolve(stage),allowed=path.resolve(release)+path.sep+'.build-';
  if(!target.startsWith(allowed))throw new Error('拒绝清理超出发布暂存范围的路径');
  await fs.rm(target,{recursive:true,force:true});
}

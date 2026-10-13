// Pinned Linux JDK for isolated execution; no installation on deployment hosts.
import fs from 'node:fs/promises';import path from 'node:path';import {fileURLToPath} from 'node:url';import {createHash} from 'node:crypto';import {spawn} from 'node:child_process';
const root=fileURLToPath(new URL('../',import.meta.url)),tag='jdk8u502-b07',name='OpenJDK8U-jdk_x64_linux_hotspot_8u502b07.tar.gz',url='https://github.com/adoptium/temurin8-binaries/releases/download/'+tag+'/'+name;
const cache=path.join(root,'.build-cache','execution-java');await fs.mkdir(cache,{recursive:true});
const check=await fetch(url+'.sha256.txt',{signal:AbortSignal.timeout(30000)});if(!check.ok)throw new Error('JDK校验获取失败');const expected=(await check.text()).trim().split(/\s+/)[0];
let data;const archive=path.join(cache,name);try{data=await fs.readFile(archive);}catch(e){if(e.code!=='ENOENT')throw e;const response=await fetch(url,{signal:AbortSignal.timeout(180000)});if(!response.ok)throw new Error('JDK下载失败 '+response.status);data=Buffer.from(await response.arrayBuffer());await fs.writeFile(archive,data);}
if(createHash('sha256').update(data).digest('hex')!==expected)throw new Error('JDK SHA256不符');
await new Promise((resolve,reject)=>{const child=spawn('tar',['-xf',archive,'-C',cache,'--exclude='+tag+'/man/ja','--exclude='+tag+'/jre/lib/amd64/server/libjsig.so'],{stdio:'inherit'});child.on('error',reject);child.on('exit',code=>code===0?resolve():reject(new Error('JDK解压失败')));});
const source=path.join(cache,tag);await fs.copyFile(path.join(source,'jre/lib/amd64/libjsig.so'),path.join(source,'jre/lib/amd64/server/libjsig.so'));await fs.cp(source,path.join(root,'runtime/java-linux'),{recursive:true});
await fs.writeFile(path.join(root,'runtime/java-linux/DOWNLOAD.json'),JSON.stringify({source:url,sha256:expected,version:tag},null,2));console.log('隔离执行Linux JDK8准备完成，校验通过');

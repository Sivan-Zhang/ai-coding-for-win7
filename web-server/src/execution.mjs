import fs from 'node:fs/promises';
import path from 'node:path';
import {spawn} from 'node:child_process';
import {fileURLToPath} from 'node:url';
import {id,listFiles,safePath,readJson,atomicJson,HttpError} from './storage.mjs';
const appRoot=fileURLToPath(new URL('../',import.meta.url));
const probes=new Map();
function invoke(command,args,{timeout=15000,maxOutput=24000}={}) {
  return new Promise((resolve,reject)=>{
    const child=spawn(command,args,{windowsHide:true,stdio:['ignore','pipe','pipe'],env:{PATH:process.env.PATH,SystemRoot:process.env.SystemRoot,LANG:'C.UTF-8'}});
    let stdout='',stderr='',truncated=false,timedOut=false;
    const capture=field=>chunk=>{const text=chunk.toString('utf8');if(field==='stdout'){if(stdout.length+text.length>maxOutput)truncated=true;stdout=(stdout+text).slice(0,maxOutput);}else{if(stderr.length+text.length>maxOutput)truncated=true;stderr=(stderr+text).slice(0,maxOutput);}};
    child.stdout.on('data',capture('stdout'));child.stderr.on('data',capture('stderr'));
    const timer=setTimeout(()=>{timedOut=true;child.kill();},timeout);
    child.on('error',error=>{clearTimeout(timer);reject(error);});
    child.on('close',(code,signal)=>{clearTimeout(timer);stderr=stderr.replace(/^w\u0000s\u0000l\u0000:[^\n]*\n\u0000/,'');resolve({exitCode:code,signal,stdout,stderr,truncated,timedOut});});
  });
}
async function linuxPath(value,execution) {
  if(execution.backend!=='wsl-bwrap')return value;
  const result=await invoke('wsl.exe',['-d',execution.distribution||'Ubuntu','--exec','wslpath','-a',value.replaceAll('\\','/')]);
  if(result.exitCode!==0)throw new Error('WSL 无法转换执行目录');
  return result.stdout.trim();
}
function commandLine(execution,args) {
  return execution.backend==='wsl-bwrap'?['wsl.exe',['-d',execution.distribution||'Ubuntu','--exec',...args]]:[args[0],args.slice(1)];
}
const baseArgs=['--unshare-all','--die-with-parent','--new-session','--cap-drop','ALL','--ro-bind','/usr','/usr','--ro-bind','/bin','/bin','--ro-bind','/lib','/lib','--ro-bind-try','/lib64','/lib64','--proc','/proc','--dev','/dev','--tmpfs','/tmp','--clearenv','--setenv','PATH','/runtime/bin:/usr/bin:/bin','--setenv','HOME','/tmp','--setenv','LANG','C.UTF-8','--setenv','PYTHONDONTWRITEBYTECODE','1'];
async function javaDirectory(execution){
  if(execution.javaHome){const home=path.resolve(appRoot,execution.javaHome);if(!(await fs.stat(home)).isDirectory())throw new Error('execution.javaHome必须指向Linux JDK目录');return home;}
  const home=path.join(appRoot,'runtime/java-linux');try{await fs.access(path.join(home,'bin/java'));return home;}catch{return null;}
}
export async function probeExecution(execution={}) {
  if(!['bwrap','wsl-bwrap'].includes(execution.backend))return {available:false,message:'隔离执行未配置，文件分析与修改仍可使用'};
  const key=JSON.stringify(execution),cached=probes.get(key);if(cached&&Date.now()-cached.at<30000)return cached.result;
  try {
    const [cmd,args]=commandLine(execution,['bwrap',...baseArgs,'/bin/sh','-c','test "$(id -u)" -ne 0 && command -v prlimit && command -v timeout && printf CODEWISE_SANDBOX_OK']);
    const result=await invoke(cmd,args);
    const available=result.exitCode===0&&result.stdout.includes('CODEWISE_SANDBOX_OK');
    if(available){const nodeRuntime=path.resolve(appRoot,execution.nodeRuntime||process.execPath);if(!(await fs.stat(nodeRuntime)).isFile())throw new Error('缺少Node运行时');const [nc,na]=commandLine(execution,['bwrap',...baseArgs,'--ro-bind',await linuxPath(nodeRuntime,execution),'/runtime-node','/runtime-node','--version']);const nodeCheck=await invoke(nc,na);if(nodeCheck.exitCode!==0)return {available:false,message:'隔离Node运行时不可用，请重新运行执行配置脚本，避免引用历史发布目录'};}
    let python=null;
    if(available){const [pc,pa]=commandLine(execution,['bwrap',...baseArgs,'/bin/sh','-c','command -v python3 && python3 --version']);const checked=await invoke(pc,pa);if(checked.exitCode===0){const lines=checked.stdout.trim().split('\n');if(/^\/[a-zA-Z0-9_./-]+$/.test(lines[0]))python={path:lines[0],version:lines.slice(1).join(' ')};}}
    let java=null;const javaHome=await javaDirectory(execution);
    if(available&&javaHome){const [jc,ja]=commandLine(execution,['bwrap',...baseArgs,'--ro-bind',await linuxPath(javaHome,execution),'/runtime/java','/bin/sh','-c','/runtime/java/bin/java -version && /runtime/java/bin/javac -version']);const checked=await invoke(jc,ja);if(checked.exitCode===0)java={compiler:true,version:(checked.stdout+'\n'+checked.stderr).trim().slice(0,500)};}
    const ready={available,backend:execution.backend,python,java,message:available?'隔离环境可用（临时副本、普通用户、无网络） · '+(python?python.version:'缺少 Python 3，请管理员离线安装')+' · '+(java?'Java/Javac 可用':'未准备 JDK，Java编译不可用'):'隔离环境自检失败，请使用普通用户并检查 bubblewrap 和用户命名空间'};probes.set(key,{at:Date.now(),result:ready});return ready;
  } catch {return {available:false,message:'隔离执行不可用，请配置 Linux bubblewrap 或 Windows WSL；不会退回宿主命令执行'};}
}
export async function executeIsolated({projectRoot,metadataRoot,maxFiles,execution,executionAuthorized},args) {
  if(!executionAuthorized)throw new HttpError(403,'本次任务未获得用户隔离执行授权。请说明需要的测试，不能声称已执行。');
  if(typeof args.command!=='string'||!args.command.trim()||args.command.length>12000||args.command.includes('\u0000'))throw new HttpError(400,'命令需为1–12000字符');
  const ready=await probeExecution(execution);if(!ready.available)throw new HttpError(503,ready.message);
  const runId=id(),runRoot=path.join(metadataRoot,'runs',runId),snapshot=path.join(runRoot,'workspace');await fs.mkdir(snapshot,{recursive:true});
  const started=Date.now();
  try {
    let bytes=0;
    for(const item of await listFiles(projectRoot,maxFiles)) {
      bytes+=item.size;if(bytes>300*1024*1024)throw new HttpError(413,'执行快照超过300MB；请移除不必要的依赖或产物');
      await fs.copyFile(await safePath(projectRoot,item.path),await safePath(snapshot,item.path,true));
    }
    const proposals=await readJson(path.join(metadataRoot,'proposals.json'),{});
    for(const [relative,item] of Object.entries(proposals)){if(item.operation==='delete')await fs.unlink(await safePath(snapshot,relative));else await fs.copyFile(await safePath(path.join(metadataRoot,'staged'),relative),await safePath(snapshot,relative,true));}
    const source=await linuxPath(snapshot,execution);
    const cwd=args.cwd?'/workspace/'+args.cwd.replaceAll('\\','/'):'/workspace';
    if(args.cwd)await safePath(snapshot,args.cwd);
    const seconds=Math.min(120,Math.max(1,Math.floor(Number(args.timeoutSeconds)||30)));
    const options=['timeout','--signal=KILL',seconds+'s','prlimit','--cpu='+seconds,'--as=2147483648','--nproc=128','--nofile=256','--fsize=33554432','--','bwrap',...baseArgs,'--setenv','CI','1','--setenv','npm_config_offline','true','--setenv','npm_config_audit','false','--setenv','PIP_NO_INDEX','1','--bind',source,'/workspace'];
    const runtime=execution.nodeRuntime?path.resolve(appRoot,execution.nodeRuntime):null;
    if(runtime)options.push('--ro-bind',await linuxPath(runtime,execution),'/runtime/bin/node');
    options.push('--dir','/runtime/bin','--setenv','PYTHONUNBUFFERED','1','--setenv','PYTHONIOENCODING','utf-8');
    if(ready.python)options.push('--symlink',ready.python.path,'/runtime/bin/python','--symlink',ready.python.path,'/runtime/bin/python3');
    const javaHome=await javaDirectory(execution);
    if(javaHome)options.push('--ro-bind',await linuxPath(javaHome,execution),'/runtime/java','--setenv','JAVA_HOME','/runtime/java','--setenv','JAVA_TOOL_OPTIONS','-Xmx256m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:CICompilerCount=2 -XX:ReservedCodeCacheSize=64m -XX:CompressedClassSpaceSize=64m','--symlink','/runtime/java/bin/java','/runtime/bin/java','--symlink','/runtime/java/bin/javac','/runtime/bin/javac','--symlink','/runtime/java/bin/jar','/runtime/bin/jar');
    if(execution.pythonPackages){const packages=path.resolve(appRoot,execution.pythonPackages);if(!(await fs.stat(packages)).isDirectory())throw new HttpError(400,'Python离线依赖目录不是文件夹');options.push('--ro-bind',await linuxPath(packages,execution),'/runtime/python-packages','--setenv','PYTHONPATH','/runtime/python-packages');}
    options.push('--chdir',cwd,'/bin/sh','-c',args.command);
    const [command,parameters]=commandLine(execution,options);
    const result=await invoke(command,parameters,{timeout:(seconds+10)*1000});
    // Inner GNU timeout returns 124 (TERM) or 137 (KILL). Distinguish it from successful runs.
    result.timedOut=result.timedOut||result.exitCode===124||result.exitCode===137;
    const output=result.stdout+'\n'+result.stderr;let guidance='';
    if(result.timedOut)guidance='命令超过 '+seconds+' 秒已终止。若启动的是长期服务器，请改用短时启动检查、语法检查或测试；不要等待服务自行退出。';
    else if(/not found|Cannot find module|ModuleNotFoundError|No module named|ENOTCACHED|Could not resolve|No such file/i.test(output))guidance='可能缺少命令、依赖或输入文件。请根据 stderr 指出具体缺项与所需版本，让用户上传依赖包/文件或管理员离线安装；网络被禁用，不要反复联网下载。';
    else if(/Resource temporarily unavailable|Cannot allocate memory|No space left|Out.?of.?memory|unable to create.*thread|fork.*failed/i.test(output))guidance='隔离环境资源不足（进程、内存或磁盘限制）。请让管理员检查服务器负载和配额，不能通过修改业务代码或重复安装依赖解决。';
    const record={id:runId,command:args.command,cwd,...result,guidance,runtimes:{python:ready.python?.version||null,java:ready.java?.version||null},durationMs:Date.now()-started,createdAt:new Date().toISOString(),sandbox:'writable-temporary-copy/no-network',testedPendingChanges:Object.keys(proposals),generatedFilesDiscarded:true};
    await atomicJson(path.join(runRoot,'result.json'),record);
    return record;
  } finally {
    // Delete only the fresh UUID snapshot beneath this project's own metadata.
    await fs.rm(snapshot,{recursive:true,force:true});
  }
}

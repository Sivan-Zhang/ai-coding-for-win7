import fs from 'node:fs/promises';
import path from 'node:path';
import {spawn} from 'node:child_process';
import {fileURLToPath} from 'node:url';
import {randomBytes,createCipheriv,createDecipheriv,randomUUID,createHash} from 'node:crypto';
import {atomicJson,readJson,HttpError,listFiles,safePath} from './storage.mjs';
const root=fileURLToPath(new URL('../',import.meta.url));
let activeBridges=0;
export const defaultSvnUrl='http://20.14.2.161:8091/svn/DigitalDa_PT/发布区/front-demo';
export function allowedHost(host,allowed=[]) {if(!allowed.map(s=>s.toLowerCase()).includes(String(host).toLowerCase()))throw new HttpError(403,'此地址尚未获服务器管理员批准，请在服务设置中添加允许的主机');}
export function svnUrl(value,config) {let u;try{u=new URL(value);}catch{throw new HttpError(400,'SVN地址无效');}if(!['http:','https:'].includes(u.protocol)||u.username||u.password||u.hash)throw new HttpError(400,'SVN仅支持HTTP(S)，认证请使用独立账号字段');allowedHost(u.hostname,config.services?.allowedHosts);return u.href;}
async function key(config) {
  const file=path.join(config.dataDirectory,'service-secret.key');await fs.mkdir(config.dataDirectory,{recursive:true});
  try {await fs.writeFile(file,randomBytes(32),{flag:'wx',mode:0o600});}catch(e){if(e.code!=='EEXIST')throw e;}
  const bytes=await fs.readFile(file);if(bytes.length!==32)throw new Error('服务密钥文件损坏');return bytes;
}
async function encrypt(password,config) {const iv=randomBytes(12),cipher=createCipheriv('aes-256-gcm',await key(config),iv);return {iv:iv.toString('base64'),data:Buffer.concat([cipher.update(password,'utf8'),cipher.final()]).toString('base64'),tag:cipher.getAuthTag().toString('base64')};}
async function decrypt(secret,config) {if(!secret)return '';const cipher=createDecipheriv('aes-256-gcm',await key(config),Buffer.from(secret.iv,'base64'));cipher.setAuthTag(Buffer.from(secret.tag,'base64'));return Buffer.concat([cipher.update(Buffer.from(secret.data,'base64')),cipher.final()]).toString('utf8');}
export async function javaExecutable(config) {
  let java=config.services?.javaPath;
  if(!java){const candidates=process.platform==='win32'?[path.join(root,'runtime','java-win','bin','java.exe'),path.join(root,'runtime','jre8','bin','java.exe')]:[path.join(root,'runtime','jre-linux','bin','java'),path.join(root,'runtime','jre8','bin','java')];for(const candidate of candidates)try{await fs.access(candidate);java=candidate;break;}catch(e){if(e.code!=='ENOENT')throw e;}java||='java';}
  return java;
}
export async function bridge(config,input,{onProgress,monitor,timeout=30000}={}) {
  if(activeBridges>=4)throw new HttpError(429,'数据库/SVN任务较多，请稍后重试');activeBridges++;
  try {
  const java=await javaExecutable(config),jar=path.join(root,'bridge','codewise-bridge.jar'),sep=process.platform==='win32'?';':':';
  const driverDirectory=path.resolve(root,config.services?.driverDirectory||'bridge/drivers');
  const driverJars={oracle11:'ojdbc6-11.2.0.4.jar',oracle12:'ojdbc8-12.2.0.1.jar',dameng:'DmJdbcDriver8-8.1.5.45.jar'};
  const classpath=[jar,...(driverJars[input.databaseType]?[path.join(driverDirectory,driverJars[input.databaseType])]:[])].join(sep);
  return await new Promise((resolve,reject)=>{
    const child=spawn(java,['-Xmx192m','-Dfile.encoding=UTF-8','-cp',classpath,'internal.codewise.Bridge'],{windowsHide:true,stdio:['pipe','pipe','pipe'],env:{PATH:process.env.PATH,SystemRoot:process.env.SystemRoot,LANG:'C.UTF-8'}});
    let output='',error='',failure;const timer=setTimeout(()=>{failure=new HttpError(504,'服务操作超时，已终止；请检查网络或缩小范围');child.kill();},timeout);
    let checking=false;const interval=monitor?setInterval(async()=>{if(checking)return;checking=true;try{await monitor();}catch(e){failure=e;child.kill();}finally{checking=false;}},500):null;
    child.stdout.on('data',data=>{output+=data;if(Buffer.byteLength(output)>2*1024*1024){failure=new HttpError(413,'结果过大，请减少查询字段和行数');child.kill();}});
    child.stderr.on('data',data=>{error=(error+data).slice(-2000);if(onProgress&&data.includes('SVN_FILE'))onProgress();});
    child.stdin.on('error',()=>{});child.on('error',()=>{failure=new HttpError(503,'数据库/SVN运行环境不可用，请让管理员安装Java或配置Java路径');});
    child.on('close',code=>{clearTimeout(timer);clearInterval(interval);if(failure)return reject(failure);let result;try{result=JSON.parse(output.trim());}catch{return reject(new HttpError(502,'Java服务未返回有效结果，请检查桥接包和Java版本'));}if(result.error)return reject(new HttpError(400,result.error));if(code!==0)return reject(new HttpError(502,'服务进程异常结束'));resolve(result);});
    child.stdin.end(JSON.stringify(input));
  });
  } finally {activeBridges--;}
}
const profileFile=meta=>path.join(meta,'database-profile.json');
export async function publicDatabase(meta){const p=await readJson(profileFile(meta),null);if(!p)return {configured:false,type:'demo',schema:'PUBLIC'};const {secret,...publicFields}=p;return {...publicFields,configured:true,hasPassword:!!secret};}
export async function saveDatabase(meta,body,config) {
  const previous=await readJson(profileFile(meta),null),type=body.type;
  if(!['demo','oracle11','oracle12','dameng'].includes(type))throw new HttpError(400,'不支持的数据库类型');
  const host=String(body.host||'').trim(),port=Number(body.port),target=String(body.target||'').trim(),schema=String(body.schema||'').trim(),username=String(body.username||'').trim();
  if(type!=='demo'){allowedHost(host,config.services?.allowedHosts);if(!Number.isInteger(port)||port<1||port>65535||!/^[-\w.]{1,128}$/.test(target)&&type!=='dameng')throw new HttpError(400,'端口或服务名称无效');}
  if(schema&&!/^\w{1,128}$/.test(schema)||username.length>128||String(body.password||'').length>500)throw new HttpError(400,'数据库参数无效');
  const same=previous&&previous.type===type&&previous.host===host&&previous.port===port&&previous.username===username&&previous.target===target;
  const secret=body.password?await encrypt(String(body.password),config):same?previous.secret:null;
  await atomicJson(profileFile(meta),{id:randomUUID(),type,host,port:port||0,target,schema,username,sid:body.sid===true,allowWrites:body.allowWrites===true,secret});
  return publicDatabase(meta);
}
export async function databaseInput(meta,config,action,args={}) {
  const p=await readJson(profileFile(meta),null);if(!p)throw new HttpError(400,'请先配置数据库连接');let url,driver;
  if(p.type==='demo'){await fs.mkdir(path.join(meta,'database-demo'),{recursive:true});url='jdbc:h2:file:'+path.join(meta,'database-demo','sample').replaceAll('\\','/')+';DB_CLOSE_ON_EXIT=FALSE';driver='org.h2.Driver';}
  else {allowedHost(p.host,config.services?.allowedHosts);if(p.type==='dameng'){url='jdbc:dm://'+p.host+':'+p.port;driver='dm.jdbc.driver.DmDriver';}else{url=p.sid?'jdbc:oracle:thin:@'+p.host+':'+p.port+':'+p.target:'jdbc:oracle:thin:@//'+p.host+':'+p.port+'/'+p.target;driver='oracle.jdbc.OracleDriver';}}
  return {action,...args,databaseType:p.type,driver,url,username:p.type==='demo'?'sa':p.username,password:await decrypt(p.secret,config),schema:p.schema,demo:p.type==='demo'};
}
// Conservative lexical gate, NOT a substitute for least-privilege database accounts.
export function validateSql(sql,write=false) {
  if(typeof sql!=='string'||!sql.trim()||sql.length>30000)throw new HttpError(400,'SQL需为1–30000字符');
  sql=sql.trim().replace(/;\s*$/,'');let masked='',quote='';
  for(let i=0;i<sql.length;i++){const c=sql[i];if(quote){const identifier=quote==='"';if(c===quote){if(sql[i+1]===quote){i++;}else quote='';}masked+=identifier&&c!=='"'?c:' ';}else if(c==="'"||c==='"'){quote=c;masked+=' ';}else{if(c===';'||c==='\0'||c==='-'&&sql[i+1]==='-'||c==='/'&&sql[i+1]==='*')throw new HttpError(400,'仅支持单条无注释SQL');masked+=c;}}
  if(quote)throw new HttpError(400,'SQL字符串未闭合');
  if(!write){if(!/^\s*(select|with)\b/i.test(masked)||/\b(insert|update|delete|merge|create|alter|drop|truncate|grant|revoke|call|exec|execute|into|for\s+update)\b/i.test(masked))throw new HttpError(400,'查询仅支持只读SELECT/WITH；修改请先生成待确认SQL');}
  else {if(!/^\s*(insert\s+into|update|delete\s+from|create\s+table|alter\s+table|drop\s+table|truncate\s+table)\b/i.test(masked)||/\b(grant|revoke|call|exec|execute|alias|trigger|procedure|function|file_read|file_write|runscript)\b/i.test(masked))throw new HttpError(400,'仅支持常规数据及表结构修改，过程、权限和脚本被禁止');if(/^\s*(update|delete)\b/i.test(masked)&&(!/\bwhere\b/i.test(masked)||/\bwhere\s+(1\s*=\s*1|true)\b/i.test(masked)))throw new HttpError(400,'UPDATE/DELETE必须提供有效WHERE条件');}
  if(masked.includes('\\')||/\b(file_read|file_write|runscript|csvread|csvwrite|link_schema|utl_file|utl_http|dbms_java|dbms_scheduler|xp_cmdshell|pg_read_file|dblink)\b/i.test(masked))throw new HttpError(400,'禁止文件、网络与系统执行函数或转义标识符');
  return sql;
}
export async function databaseCall(meta,config,action,args={}) {
  if(action==='query')args={...args,sql:validateSql(args.sql)};
  const result=await bridge(config,await databaseInput(meta,config,action,args));
  if(['query','preview'].includes(action))await atomicJson(path.join(meta,'database-result.json'),{...result,sql:args.sql||'',table:args.table||'',createdAt:new Date().toISOString()});return result;
}
const pendingFile=meta=>path.join(meta,'database-pending.json');
export async function pendingSql(meta){return readJson(pendingFile(meta),[]);}
export async function proposeSql(meta,sql,reason) {const p=await readJson(profileFile(meta),null);if(!p?.allowWrites)throw new HttpError(403,'该连接未开启写入许可');sql=validateSql(sql,true);const items=await pendingSql(meta);if(items.length>=10)throw new HttpError(413,'待确认SQL超过10条，请先处理');const item={id:randomUUID(),profileId:p.id,sql,reason:String(reason||'').slice(0,1000),createdAt:new Date().toISOString(),ddl:/^(create|alter|drop|truncate)\b/i.test(sql)};await atomicJson(pendingFile(meta),[...items,item]);return {id:item.id,sql,status:'pending-user-approval'};}
export async function confirmSql(meta,config,id) {
  const items=await pendingSql(meta),item=items.find(i=>i.id===id),p=await readJson(profileFile(meta),null);
  if(!item||item.profileId!==p?.id||!p.allowWrites||Date.now()-Date.parse(item.createdAt)>600000)throw new HttpError(409,'SQL确认已过期或连接已改变，请重新生成');
  // Consume first: an ambiguous transport failure must never cause automatic re-execution.
  await atomicJson(pendingFile(meta),items.filter(i=>i.id!==id));
  const result=await bridge(config,await databaseInput(meta,config,'write',{sql:validateSql(item.sql,true)}));
  await atomicJson(path.join(meta,'database-result.json'),{...result,sql:item.sql,createdAt:new Date().toISOString()});return result;
}
export async function exportTemplate(destination,body,config,onProgress) {
  const url=svnUrl(body.url||config.services?.svnUrl||defaultSvnUrl,config);
  if(String(body.username||'').length>128||String(body.password||'').length>500)throw new HttpError(400,'SVN认证信息过长');
  const monitor=async()=>{let files;try{files=await listFiles(destination,config.maxFiles);}catch(e){if(e.code==='ENOENT')return;throw e;}if(files.reduce((s,f)=>s+f.size,0)>config.maxExpandedMB*1024*1024)throw new HttpError(413,'模板超过项目容量限制');};
  const result=await bridge(config,{action:'svn',url,destination,username:body.username||'',password:body.password||''},{onProgress,monitor,timeout:120000});await monitor();
  // Validate every exported path; symlinks and externals never enter the personal workspace.
  const files=await listFiles(destination,config.maxFiles);for(const f of files)await safePath(destination,f.path);
  async function noLinks(dir){for(const e of await fs.readdir(dir,{withFileTypes:true})){if(e.isSymbolicLink())throw new HttpError(400,'模板包含链接，无法导入');if(e.isDirectory())await noLinks(path.join(dir,e.name));}}await noLinks(destination);
  return {...result,files};
}

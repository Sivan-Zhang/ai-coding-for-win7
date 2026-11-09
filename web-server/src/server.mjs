import http from 'node:http';
import fs from 'node:fs/promises';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { randomUUID, createHash } from 'node:crypto';
import Busboy from 'busboy';
import { Auth } from './auth.mjs';
import { Tasks } from './tasks.mjs';
import {listSkills,importSkill,selectSkills} from './skills.mjs';
import {probeExecution} from './execution.mjs';
import {publicDatabase,saveDatabase,databaseCall,proposeSql,pendingSql,confirmSql,exportTemplate,defaultSvnUrl,svnUrl} from './services.mjs';
import { readRange, proposalFiles } from './project-tools.mjs';
import {listTrash,trashPath,restoreTrash} from './trash.mjs';
import {Gallery} from './gallery.mjs';
import {Usage,featureFor} from './usage.mjs';
import {thinkingParameters,modelForTurn} from './model-options.mjs';
import { HttpError,atomicJson,readJson,safeRelative,safePath,listFiles,extractZip,copyStreamLimited,zipFiles } from './storage.mjs';
export const appRoot = fileURLToPath(new URL('../',import.meta.url));
const appVersion=JSON.parse(await fs.readFile(path.join(appRoot,'package.json'),'utf8')).version;
const uuidPattern = /^[a-f0-9-]{36}$/;
const hash = data => createHash('sha256').update(data).digest('hex');
export async function loadConfig(root = appRoot) {
  const example = await readJson(path.join(root,'config.example.json'),{});
  const local = await readJson(path.join(root,'config.local.json'),{});
  const config = {...example,...local,model:{...example.model,...local.model},services:{...example.services,...local.services}};
  config.host = process.env.CODEWISE_HOST || config.host;
  config.port = Number(process.env.CODEWISE_PORT || config.port);
  config.dataDirectory = path.resolve(root,config.dataDirectory);
  return config;
}
async function jsonBody(request,limit = 1024*1024) {
  let chunks=[],size=0;
  for await(const chunk of request) { size+=chunk.length; if(size>limit) throw new HttpError(413,'请求内容过大');chunks.push(chunk); }
  try {return JSON.parse(Buffer.concat(chunks).toString('utf8') || '{}');} catch {throw new HttpError(400,'请求格式错误');}
}
function json(response,status,value) { response.writeHead(status,{'Content-Type':'application/json; charset=utf-8','Cache-Control':'no-store'});response.end(JSON.stringify(value)); }
function publicModel(config) { return {...config.model,apiKey:'',hasApiKey:!!config.model.apiKey}; }

export async function createApp(config,root=appRoot) {
  await fs.mkdir(config.dataDirectory,{recursive:true});
  const auth = new Auth(config.dataDirectory,config.allowRegistration), tasks = new Tasks(config);
  const gallery=new Gallery(config.dataDirectory),toolPreviews=new Map();
  const usage=new Usage(config.dataDirectory);
  function serveTool(response,html){response.setHeader('X-Frame-Options','SAMEORIGIN');response.setHeader('Content-Security-Policy',"default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; img-src data:; connect-src 'none'; form-action 'none'; base-uri 'none'; frame-ancestors 'self'; sandbox allow-scripts");response.writeHead(200,{'Content-Type':'text/html; charset=utf-8','Cache-Control':'no-store'});response.end(html);}
  const locks = new Set(),imports=new Set(),importStates=new Map();
  async function project(user,projectId,includeDeleted=false) {
    if(!uuidPattern.test(projectId)) throw new HttpError(404,'项目不存在');
    const base = path.join(config.dataDirectory,'workspaces',user.id,projectId);
    const info = await readJson(path.join(base,'project.json'),null);
    if(!info||info.deletedAt&&!includeDeleted) throw new HttpError(404,'项目不存在或无访问权限');
    const rootMeta=path.join(base,'metadata'),active=await readJson(path.join(rootMeta,'active-conversation.json'),null);
    const conversationId=active?.id&&uuidPattern.test(active.id)?active.id:'legacy';
    const meta=conversationId==='legacy'?rootMeta:path.join(rootMeta,'conversations',conversationId);
    return {info,base,files:path.join(base,'files'),meta,rootMeta,conversationId,key:user.id+'/'+projectId};
  }
  function assertIdle(p) { if(tasks.running(p.key)||tasks.running(p.key+'/database') || locks.has(p.key)) throw new HttpError(409,'当前项目正在处理，请稍后操作'); }
  async function exclusive(p,fn) { assertIdle(p);locks.add(p.key);try{return await fn();}finally{locks.delete(p.key);} }
  async function projects(user,includeDeleted=false) {
    const directory=path.join(config.dataDirectory,'workspaces',user.id);
    await fs.mkdir(directory,{recursive:true});
    const items=[];
    for(const entry of await fs.readdir(directory)) if(uuidPattern.test(entry)) {
      const info=await readJson(path.join(directory,entry,'project.json'),null);if(info){if(info.importStatus==='importing'&&!locks.has(user.id+'/'+entry)){info.importStatus='failed';info.importError='服务重启导致导入中断，请重新获取模板';await atomicJson(path.join(directory,entry,'project.json'),info);}items.push(info);}
    }
    return items.filter(i=>includeDeleted||!i.deletedAt).sort((a,b)=>b.updatedAt.localeCompare(a.updatedAt));
  }
  async function workspaceSize(user) {
    let size=0;
    for(const info of await projects(user,true)) {
      const p=await project(user,info.id,true);
      for(const f of await listFiles(p.files,config.maxFiles))size+=f.size;
    }
    return size;
  }
  async function saveInfo(p) {p.info.updatedAt=new Date().toISOString();await atomicJson(path.join(p.base,'project.json'),p.info);}
  async function assertNoProposals(p){
    const metas=[p.rootMeta];try{for(const id of await fs.readdir(path.join(p.rootMeta,'conversations')))if(uuidPattern.test(id))metas.push(path.join(p.rootMeta,'conversations',id));}catch(e){if(e.code!=='ENOENT')throw e;}
    for(const meta of metas)if(Object.keys(await proposalFiles(meta)).length)throw new HttpError(409,'项目有待确认AI修改，请先应用或放弃，再操作文件');
  }
  async function revision(p,changes,label) {
    const revisionId=randomUUID(),directory=path.join(p.meta,'revisions',revisionId);
    await fs.mkdir(directory,{recursive:true});
    const manifest={id:revisionId,label,createdAt:new Date().toISOString(),files:[]};
    for(const change of changes) {
      const target=await safePath(p.files,change.path,true);
      let before=null;try{before=await fs.readFile(target);}catch(e){if(e.code!=='ENOENT')throw e;}
      if(before)await fs.writeFile(await safePath(directory,change.path,true),before);
      manifest.files.push({path:change.path,existed:before!==null,appliedHash:change.data===null?null:hash(change.data)});
    }
    await atomicJson(path.join(directory,'manifest.json'),manifest);
    const applied=[];
    try {
      for(const change of changes) {const target=await safePath(p.files,change.path,true);if(change.data===null)await fs.unlink(target);else await fs.writeFile(target,change.data);applied.push(change.path);}
    } catch(error) {
      for(const relative of applied) {
        const entry=manifest.files.find(f=>f.path===relative),target=await safePath(p.files,relative);
        if(entry.existed)await fs.copyFile(await safePath(directory,relative),target);else await fs.unlink(target);
      }
      throw error;
    }
    await atomicJson(path.join(p.meta,'latest-revision.json'),manifest);
    await saveInfo(p);
    // Retain ten recoverable revisions. Paths are resolved under this project's metadata only.
    const revisionRoot=path.join(p.meta,'revisions');
    const revisions=[];
    for(const entry of await fs.readdir(revisionRoot))if(uuidPattern.test(entry)) {
      const item=await readJson(path.join(revisionRoot,entry,'manifest.json'),null);if(item)revisions.push(item);
    }
    revisions.sort((a,b)=>b.createdAt.localeCompare(a.createdAt));
    for(const old of revisions.slice(10))await fs.rm(path.join(revisionRoot,old.id),{recursive:true,force:true});
    return manifest;
  }
  async function upload(request,p,user,overwrite) {
    const temp=path.join(p.meta,'imports',randomUUID());await fs.mkdir(temp,{recursive:true});
    try {
      const jobs=[],received=[];let bytes=0;
      const parser=Busboy({headers:request.headers,preservePath:true,defParamCharset:'utf8',limits:{files:config.maxFiles,fileSize:config.maxUploadMB*1024*1024,fields:0,parts:config.maxFiles}});
      let error;
      parser.on('file',(_field,stream,info)=>{
        const job=(async()=>{
          const relative=safeRelative(info.filename),destination=await safePath(temp,relative,true);
          const size=await copyStreamLimited(stream,destination,config.maxUploadMB*1024*1024);
          if(stream.truncated)throw new HttpError(413,'单文件上传超过限制');
          bytes+=size;if(bytes>config.maxUploadMB*1024*1024)throw new HttpError(413,'单次总上传超过限制');
          received.push({path:relative,size});
        })().catch(e=>{error ||= e;stream.resume();});jobs.push(job);
      });
      parser.on('filesLimit',()=>{error ||= new HttpError(413,'上传文件数量超过限制');});
      parser.on('partsLimit',()=>{error ||= new HttpError(413,'上传内容数量超过限制');});
      await new Promise((resolve,reject)=>{parser.on('close',resolve);parser.on('error',reject);request.on('aborted',()=>reject(new HttpError(400,'上传中断')));request.pipe(parser);});
      await Promise.all(jobs);if(error)throw error;
      if(!received.length)throw new HttpError(400,'请选择要上传的文件');
      let source=temp,files=received;
      if(received.length===1 && /\.zip$/i.test(received[0].path)) {
        source=path.join(temp,'expanded');await fs.mkdir(source);
        await extractZip(await safePath(temp,received[0].path),source,config);
        files=await listFiles(source,config.maxFiles);
      }
      const existing=await listFiles(p.files,config.maxFiles),keys=new Map(existing.map(f=>[f.path.toLowerCase(),f]));
      const conflicts=files.filter(f=>keys.has(f.path.toLowerCase())).map(f=>f.path);
      if(conflicts.length && !overwrite)throw new HttpError(409,'存在同名文件，请确认覆盖后重试：'+conflicts.slice(0,8).join('、'));
      if(existing.length+files.filter(f=>!keys.has(f.path.toLowerCase())).length>config.maxFiles)throw new HttpError(413,'项目文件数量超过限制');
      let delta=0;for(const f of files)delta+=f.size-(keys.get(f.path.toLowerCase())?.size || 0);
      if(await workspaceSize(user)+delta>config.maxWorkspaceMB*1024*1024)throw new HttpError(413,'个人工作区空间超过限制');
      const changes=[];
      for(const f of files)changes.push({path:keys.get(f.path.toLowerCase())?.path || f.path,data:await fs.readFile(await safePath(source,f.path))});
      await revision(p,changes,'上传项目文件');return {count:files.length,bytes:files.reduce((n,f)=>n+f.size,0)};
    } finally {await fs.rm(temp,{recursive:true,force:true});}
  }
  const server=http.createServer(async(request,response)=>{
    let actorId,usageText;
    response.once('finish',()=>{if(actorId&&response.statusCode>=200&&response.statusCode<300){const feature=featureFor(request.method,new URL(request.url,'http://localhost').pathname,usageText);if(feature)usage.event(actorId,feature).catch(()=>console.error('使用统计写入失败；不影响业务操作'));}});
    response.setHeader('X-Content-Type-Options','nosniff');
    response.setHeader('Referrer-Policy','same-origin');
    response.setHeader('X-Frame-Options','DENY');
    response.setHeader('Content-Security-Policy',"default-src 'self'; script-src 'self'; style-src 'self'; img-src 'self' data: blob:; connect-src 'self'; object-src 'none'; base-uri 'none'; frame-ancestors 'none'");
    try {
      const url=new URL(request.url,'http://localhost'),method=request.method;
      if(!url.pathname.startsWith('/api/')) {
        if(method!=='GET')throw new HttpError(405,'不支持的方法');
        if(url.pathname.startsWith('/vendor/codemirror/')) {
          const relative=url.pathname.slice(1);
          if(!/\.(js|css)$/.test(relative))throw new HttpError(404,'资源不存在');
          const target=await safePath(path.join(root,'public'),relative);
          response.writeHead(200,{'Content-Type':relative.endsWith('.js')?'text/javascript; charset=utf-8':'text/css; charset=utf-8','Cache-Control':'public, max-age=3600'});response.end(await fs.readFile(target));return;
        }
        const assets={'/usage.js':['usage.js','text/javascript'],'/productivity.js':['productivity.js','text/javascript'],'/admin.css':['admin.css','text/css'],'/gallery.js':['gallery.js','text/javascript'],'/brand-gallery.css':['brand-gallery.css','text/css'],'/diff.js':['diff.js','text/javascript'],'/workspace-fixes.css':['workspace-fixes.css','text/css'],'/':['index.html','text/html'],'/admin':['admin.html','text/html'],'/admin.js':['admin.js','text/javascript'],'/markdown.js':['markdown.js','text/javascript'],'/app.js':['app.js','text/javascript'],'/modules.js':['modules.js','text/javascript'],'/modules.css':['modules.css','text/css'],'/logo.png':['logo.png','image/png'],'/style.css':['style.css','text/css'],'/enhancements.css':['enhancements.css','text/css']};
        const asset=assets[url.pathname];if(!asset)throw new HttpError(404,'页面不存在');
        response.writeHead(200,{'Content-Type':asset[1]+'; charset=utf-8'});response.end(await fs.readFile(path.join(root,'public',asset[0])));return;
      }
      if(method!=='GET' && request.headers.origin && new URL(request.headers.origin).host!==request.headers.host)throw new HttpError(403,'不允许跨站请求');
      if(url.pathname==='/api/bootstrap' && method==='GET')return json(response,200,{firstRun:(await auth.accounts()).length===0,allowRegistration:auth.allowRegistration,version:appVersion,engine:'DeepSeek Harness 0.2.0-rc.2'});
      if(['/api/login','/api/register'].includes(url.pathname) && method==='POST') {
        const body=await jsonBody(request,4096);
        const user=url.pathname.endsWith('register')?await auth.register(body.username,body.password):await auth.login(body.username,body.password,request.socket.remoteAddress);
        const session=auth.issue(user);
        actorId=user.id;
        response.setHeader('Set-Cookie',`codewise=${session.token}; HttpOnly; SameSite=Strict; Path=/; Max-Age=43200${request.socket.encrypted?'; Secure':''}`);
        return json(response,200,{user:session.user,csrf:session.csrf});
      }
      const session=auth.session(request,method!=='GET'),user=session.user;
      actorId=user.id;
      if(url.pathname==='/api/usage/heartbeat'&&method==='POST')return json(response,200,await usage.heartbeat(user.id,session.csrf,await jsonBody(request,1000)));
      if(url.pathname==='/api/gallery'&&method==='GET')return json(response,200,{items:await gallery.list(user)});
      if(url.pathname==='/api/gallery'&&method==='POST')return json(response,201,{item:await gallery.create(user,await jsonBody(request,2*1024*1024))});
      if(url.pathname==='/api/gallery-preview'&&method==='POST'){
        for(const [id,preview] of toolPreviews)if(preview.expires<Date.now())toolPreviews.delete(id);
        if(toolPreviews.size>=100||[...toolPreviews.values()].filter(p=>p.owner===user.id).length>=5)throw new HttpError(429,'预览数量达到上限，请稍后重试（5分钟后失效）');
        const body=await jsonBody(request,2*1024*1024);if(typeof body.html!=='string'||Buffer.byteLength(body.html)>1024*1024)throw new HttpError(400,'预览HTML需小于1MB');
        const id=randomUUID();toolPreviews.set(id,{owner:user.id,html:body.html,expires:Date.now()+300000});return json(response,201,{id});
      }
      const previewMatch=/^\/api\/gallery-preview\/([a-f0-9-]{36})$/.exec(url.pathname);
      if(previewMatch&&method==='GET'){const preview=toolPreviews.get(previewMatch[1]);if(!preview||preview.owner!==user.id||preview.expires<Date.now())throw new HttpError(404,'预览不存在或已过期');return serveTool(response,preview.html);}
      if(url.pathname==='/api/gallery-skills'&&method==='POST')return json(response,201,{item:await gallery.publishSkill(user,path.join(config.dataDirectory,'skills',user.id),await jsonBody(request,4096))});
      const galleryMatch=/^\/api\/gallery\/([^/]+)(?:\/(run|source|install))?$/.exec(url.pathname);
      if(galleryMatch){const [,id,action]=galleryMatch;
        if(method==='GET'&&action==='run')return serveTool(response,await gallery.source(id,user));
        if(method==='GET'&&action==='source'){const item=await gallery.item(id,user);return json(response,200,item.kind==='skill'?await gallery.skillSource(id,user,url.searchParams.get('path')):{html:await gallery.source(id,user)});}
        if(method==='POST'&&action==='install')return json(response,201,{skill:await gallery.installSkill(id,user,path.join(config.dataDirectory,'skills',user.id))});
        if(method==='PUT'&&!action)return json(response,200,{item:await gallery.update(user,id,(await jsonBody(request,2000)).status)});throw new HttpError(405,'不支持的方法');}
      if(url.pathname.startsWith('/api/admin/')) {
        if(!user.admin)throw new HttpError(403,'仅管理员可访问管理后台');
        if(url.pathname==='/api/admin/usage'&&method==='GET'){const days=Number(url.searchParams.get('days')||7);if(![7,30,90].includes(days))throw new HttpError(400,'统计范围仅支持7、30或90天');return json(response,200,await usage.summary(days));}
        if(url.pathname==='/api/admin/overview'&&method==='GET'){
          const users=[];let projectCount=0,fileBytes=0;
          for(const account of await auth.accounts()){
            const own=await projects(account);let bytes=0,files=0;
            for(const info of own){const p=await project(account,info.id),entries=await listFiles(p.files,config.maxFiles);bytes+=entries.reduce((n,f)=>n+f.size,0);files+=entries.length;}
            projectCount+=own.length;fileBytes+=bytes;users.push({...auth.public(account),projectCount:own.length,fileCount:files,fileBytes:bytes});
          }
          return json(response,200,{users,projectCount,fileBytes,activeTasks:[...tasks.active.keys(),...tasks.starting].map(key=>({ownerId:key.split('/')[0],projectId:key.split('/')[1],mode:key.endsWith('/database')?'database':'code'})),limits:{workspaceMB:config.maxWorkspaceMB,uploadMB:config.maxUploadMB,maxFiles:config.maxFiles},execution:await probeExecution(config.execution),audit:await readJson(path.join(config.dataDirectory,'admin-audit.json'),[])});
        }
        const target=/^\/api\/admin\/users\/([a-f0-9-]{36})$/.exec(url.pathname);
        if(target&&method==='PUT'){
          if([...tasks.active.keys(),...tasks.starting].some(key=>key.startsWith(target[1]+'/')))throw new HttpError(409,'该用户有任务运行，请等待结束后修改账号');
          const body=await jsonBody(request,4096),updated=await auth.manage(user,target[1],body);
          const audit=await readJson(path.join(config.dataDirectory,'admin-audit.json'),[]);audit.unshift({at:new Date().toISOString(),actor:user.username,target:updated.username,action:body.password!==undefined?'重置密码':body.admin!==undefined?'调整角色':'调整账号状态'});await atomicJson(path.join(config.dataDirectory,'admin-audit.json'),audit.slice(0,200));return json(response,200,{user:updated});
        }
        throw new HttpError(404,'管理接口不存在');
      }
      const skillsRoot=path.join(config.dataDirectory,'skills',user.id);
      if(url.pathname==='/api/skills') {
        if(method==='GET')return json(response,200,{skills:await listSkills(skillsRoot)});
        if(method==='POST')return json(response,201,{skill:await importSkill(skillsRoot,await jsonBody(request,9*1024*1024))});
      }
      const skillMatch=/^\/api\/skills\/([a-f0-9-]{36})$/.exec(url.pathname);
      if(skillMatch && method==='DELETE') {
        if([...tasks.active.keys(),...tasks.starting].some(key=>key.startsWith(user.id+'/')))throw new HttpError(409,'请等待自己的运行任务结束后删除 Skill');
        if(!(await listSkills(skillsRoot)).some(s=>s.id===skillMatch[1]))throw new HttpError(404,'Skill 不存在');
        await fs.rm(path.join(skillsRoot,skillMatch[1]),{recursive:true,force:true});return json(response,200,{ok:true});
      }
      if(url.pathname==='/api/me')return json(response,200,{user,csrf:session.csrf,modelConfigured:!!(config.model.baseUrl&&config.model.name),uploadLimitMB:config.maxUploadMB,thinking:{format:config.model.thinkingFormat||'none',enabled:config.model.thinkingEnabled===true}});
      if(url.pathname==='/api/services'&&method==='GET')return json(response,200,{svnUrl:config.services?.svnUrl||defaultSvnUrl,allowedHosts:config.services?.allowedHosts||[]});
      if(url.pathname==='/api/services'&&method==='PUT') {
        if(!user.admin)throw new HttpError(403,'只有管理员可以批准服务主机');
        if(tasks.active.size||tasks.starting.size||locks.size)throw new HttpError(409,'请等待正在运行的任务完成后修改服务策略');
        const body=await jsonBody(request,4096);
        if(!Array.isArray(body.allowedHosts)||body.allowedHosts.length>50||body.allowedHosts.some(h=>typeof h!=='string'||!/^[-a-zA-Z0-9.]{1,253}$/.test(h)))throw new HttpError(400,'每行填写一个IPv4或主机名，最多50项');
        const next={...config.services,allowedHosts:body.allowedHosts};next.svnUrl=svnUrl(body.svnUrl,nextConfig(next));
        const existing=await readJson(path.join(root,'config.local.json'),{});await atomicJson(path.join(root,'config.local.json'),{...existing,services:next});config.services=next;return json(response,200,{ok:true});
      }
      if(url.pathname==='/api/execution'&&method==='GET')return json(response,200,await probeExecution(config.execution));
      if(url.pathname==='/api/logout' && method==='POST') {auth.logout(request);response.setHeader('Set-Cookie','codewise=; HttpOnly; SameSite=Strict; Path=/; Max-Age=0');return json(response,200,{ok:true});}
      if(url.pathname==='/api/settings') {
        if(!user.admin)throw new HttpError(403,'只有管理员可以配置模型');
        if(method==='GET')return json(response,200,{model:publicModel(config),allowRegistration:config.allowRegistration});
        if(method==='PUT') {
          if(tasks.active.size || tasks.starting.size)throw new HttpError(409,'请等待运行中的任务完成后修改模型');
          const body=await jsonBody(request,10000),m=body.model;
          if(!m || !m.name || m.name.length>200)throw new HttpError(400,'请输入模型名称');
          let endpoint;try{endpoint=new URL(m.baseUrl);}catch{throw new HttpError(400,'接口地址无效');}
          if(!['http:','https:'].includes(endpoint.protocol) || endpoint.username || endpoint.password)throw new HttpError(400,'接口地址需为 HTTP(S)，不要在地址中填写密码');
          const maxTokens=Number(m.maxTokens||8192),contextWindow=Number(m.contextWindow||32768);
          if(!Number.isInteger(maxTokens)||maxTokens<256||maxTokens>131072||!Number.isInteger(contextWindow)||contextWindow<maxTokens+1024||contextWindow>2000000)throw new HttpError(400,'上下文容量需大于输出上限至少 1024 token');
          const nextModel={baseUrl:m.baseUrl.trim().replace(/\/$/,''),name:m.name.trim(),apiKey:m.apiKey?String(m.apiKey):config.model.apiKey,maxTokens,contextWindow,thinkingFormat:m.thinkingFormat??config.model.thinkingFormat??'none',thinkingEnabled:m.thinkingEnabled??config.model.thinkingEnabled??false,thinkingTemplate:m.thinkingTemplate??config.model.thinkingTemplate??''};
          if(typeof nextModel.thinkingEnabled!=='boolean')throw new HttpError(400,'思考开关无效');thinkingParameters(nextModel);config.model=nextModel;
          const existing=await readJson(path.join(root,'config.local.json'),{});
          await atomicJson(path.join(root,'config.local.json'),{...existing,model:config.model,allowRegistration:body.allowRegistration!==false});
          auth.allowRegistration=config.allowRegistration=body.allowRegistration!==false;
          return json(response,200,{model:publicModel(config)});
        }
      }
      if(url.pathname==='/api/settings/test' && method==='POST') {
        if(!user.admin)throw new HttpError(403,'只有管理员可以测试模型');
        const base=config.model.baseUrl.replace(/\/chat\/completions\/?$/,'');
        const result=await fetch(base+'/chat/completions',{method:'POST',headers:{'Content-Type':'application/json',...(config.model.apiKey?{Authorization:'Bearer '+config.model.apiKey}:{})},body:JSON.stringify({model:config.model.name,messages:[{role:'user',content:'请只回复：连接成功'}],max_tokens:64,stream:false,...thinkingParameters(config.model)}),signal:AbortSignal.timeout(20000)});
        if(!result.ok)throw new HttpError(502,'模型接口返回 HTTP '+result.status+'，请检查地址、模型名称与密钥');
        const data=await result.json();if(!data.choices?.[0]?.message?.content)throw new HttpError(502,'接口未返回有效消息，需检查协议');
        return json(response,200,{ok:true,message:String(data.choices[0].message.content).slice(0,500)});
      }
      if(url.pathname==='/api/settings/capabilities'&&method==='POST'){
        if(!user.admin)throw new HttpError(403,'只有管理员可读取模型容量');if(!config.model.baseUrl||!config.model.name)throw new HttpError(400,'请先保存模型地址与名称');
        const base=config.model.baseUrl.replace(/\/chat\/completions\/?$/,'').replace(/\/$/,'');const result=await fetch(base+'/models',{headers:config.model.apiKey?{Authorization:'Bearer '+config.model.apiKey}:{},signal:AbortSignal.timeout(15000)});if(!result.ok)throw new HttpError(502,'模型列表接口返回HTTP '+result.status+'；可继续手动填写容量');
        const data=await result.json(),entries=Array.isArray(data.data)?data.data:[],entry=entries.find(m=>m.id===config.model.name);if(!entry)return json(response,200,{found:false,models:entries.slice(0,20).map(m=>String(m.id).slice(0,200)),contextWindow:null,message:'接口未列出当前模型名称，请核对 served-model-name；没有自动修改配置。'});
        const fields=['max_model_len','context_window','context_length','max_position_embeddings'],field=fields.find(k=>Number.isInteger(entry[k])&&entry[k]>=2048&&entry[k]<=2000000);return json(response,200,{found:true,contextWindow:field?entry[field]:null,field:field||null,message:field?'服务公布的容量，仅供确认后保存；不代表最大输出额度。':'模型列表没有公布容量，继续按部署参数手动填写，不根据模型名称猜测。'});
      }
      if(url.pathname==='/api/projects') {
        if(method==='GET')return json(response,200,{projects:await projects(user)});
        if(method==='POST') {
          const body=await jsonBody(request,8192),{name}=body;
          if(body.template==='svn')svnUrl(body.url||config.services?.svnUrl||defaultSvnUrl,config);
          if(typeof name!=='string'||!name.trim()||name.length>80)throw new HttpError(400,'请输入 1–80 字符的项目名称');
          if((await projects(user,true)).length>=100)throw new HttpError(413,'个人项目数量达到上限（含回收站），请联系管理员清理');
          const info={id:randomUUID(),name:name.trim(),createdAt:new Date().toISOString(),updatedAt:new Date().toISOString()};
          const base=path.join(config.dataDirectory,'workspaces',user.id,info.id);
          await fs.mkdir(path.join(base,'files'),{recursive:true});await fs.mkdir(path.join(base,'metadata','staged'),{recursive:true});
          if(body.template==='svn')info.importStatus='importing';
          await atomicJson(path.join(base,'project.json'),info);
          if(body.template==='svn') {
            const p=await project(user,info.id);locks.add(p.key);importStates.set(p.key,info);const temp=path.join(p.rootMeta,'svn-import',randomUUID());await fs.mkdir(path.dirname(temp),{recursive:true});
            const job=(async()=>{
              try {
                const result=await exportTemplate(temp,body,config,()=>{info.importFiles=(info.importFiles||0)+1;});
                if(await workspaceSize(user)+result.files.reduce((s,f)=>s+f.size,0)>config.maxWorkspaceMB*1024*1024)throw new HttpError(413,'模板超过个人工作区容量');
                await fs.rmdir(p.files);await fs.rename(temp,p.files);info.importStatus='ready';info.importFiles=result.files.length;info.svnRevision=result.revision;
              } catch(e){info.importStatus='failed';info.importError=e.status?e.message:'模板导入失败，请检查服务器网络与运行环境';}
              finally {info.updatedAt=new Date().toISOString();try{await atomicJson(path.join(base,'project.json'),info);await fs.rm(temp,{recursive:true,force:true});await fs.rm(temp+'-auth',{recursive:true,force:true});}finally{locks.delete(p.key);importStates.delete(p.key);}}
            })();imports.add(job);job.finally(()=>imports.delete(job)).catch(()=>{});
          }
          return json(response,201,{project:info});
        }
      }
      if(url.pathname==='/api/project-trash'&&method==='GET')return json(response,200,{projects:(await projects(user,true)).filter(p=>p.deletedAt).map(p=>({id:p.id,name:p.name,deletedAt:p.deletedAt}))});
      const lifecycle=/^\/api\/(projects|project-trash)\/([a-f0-9-]{36})(\/restore)?$/.exec(url.pathname);
      if(lifecycle){
        const restoring=lifecycle[1]==='project-trash'&&lifecycle[3]==='/restore'&&method==='POST';
        if(!restoring&&!(lifecycle[1]==='projects'&&!lifecycle[3]&&method==='DELETE'))throw new HttpError(405,'不支持的方法');
        const p=await project(user,lifecycle[2],restoring),body=await jsonBody(request,1000);
        if(body.confirm!==true)throw new HttpError(400,'请确认项目操作');
        return json(response,200,await exclusive(p,async()=>{
          if(restoring){if(!p.info.deletedAt)throw new HttpError(409,'项目不在回收站');delete p.info.deletedAt;}
          else{await assertNoProposals(p);p.info.deletedAt=new Date().toISOString();}
          await saveInfo(p);return {project:p.info,ok:true};
        }));
      }
      const match=/^\/api\/projects\/([a-f0-9-]{36})\/(conversation-export|db-conversation-export|conversation-delete|db-conversation-delete|conversation-restore|db-conversation-restore|publish-tool|trash|restore-trash|copy|move|files|file|upload|download|chat|stop|proposals|apply|discard|undo|conversations|conversation|runs|import-status|database|db-test|db-tables|db-columns|db-preview|db-query|db-propose|db-pending|db-confirm|db-discard|db-result|db-chat|db-stop|db-conversations|db-conversation)$/.exec(url.pathname);
      if(!match)throw new HttpError(404,'接口不存在');
      const p=await project(user,match[1]),action=match[2];
      if(action==='import-status'&&method==='GET'){if(p.info.importStatus==='importing'&&!locks.has(p.key)){p.info.importStatus='failed';p.info.importError='服务重启导致导入中断，请重新获取模板';await atomicJson(path.join(p.base,'project.json'),p.info);}return json(response,200,{project:importStates.get(p.key)||p.info,importing:locks.has(p.key)});}
      if(p.info.importStatus==='importing'||locks.has(p.key))throw new HttpError(409,'模板正在导入，请等待完成');
      const dbMeta=path.join(p.rootMeta,'database');await fs.mkdir(dbMeta,{recursive:true});
      const dbActive=await readJson(path.join(dbMeta,'active-conversation.json'),null),dbId=dbActive?.id&&uuidPattern.test(dbActive.id)?dbActive.id:'legacy';
      const dbChatMeta=dbId==='legacy'?dbMeta:path.join(dbMeta,'conversations',dbId);
      const dbConfig={dataDirectory:config.dataDirectory,services:config.services};
      if(action==='database'&&method==='GET')return json(response,200,await publicDatabase(dbMeta));
      if(action==='database'&&method==='PUT')return json(response,200,await exclusive(p,()=>jsonBody(request,4096).then(body=>saveDatabase(dbMeta,body,config))));
      if(action==='db-test'&&method==='POST')return json(response,200,await exclusive(p,()=>databaseCall(dbMeta,config,'test')));
      if(action==='db-tables'&&method==='GET')return json(response,200,await databaseCall(dbMeta,config,'tables'));
      if(action==='db-columns'&&method==='GET')return json(response,200,await databaseCall(dbMeta,config,'columns',{table:url.searchParams.get('table')}));
      if(action==='db-preview'&&method==='GET')return json(response,200,await databaseCall(dbMeta,config,'preview',{table:url.searchParams.get('table'),offset:Number(url.searchParams.get('offset')||0),limit:100}));
      if(action==='db-query'&&method==='POST')return json(response,200,await exclusive(p,()=>jsonBody(request,40000).then(body=>databaseCall(dbMeta,config,'query',{sql:body.sql,limit:100}))));
      if(action==='db-propose'&&method==='POST')return json(response,200,await exclusive(p,()=>jsonBody(request,40000).then(body=>proposeSql(dbMeta,body.sql,body.reason))));
      if(action==='db-pending'&&method==='GET')return json(response,200,{items:await pendingSql(dbMeta)});
      if(action==='db-result'&&method==='GET')return json(response,200,await readJson(path.join(dbMeta,'database-result.json'),{}));
      if(action==='db-confirm'&&method==='POST')return json(response,200,await exclusive(p,()=>jsonBody(request,4096).then(body=>confirmSql(dbMeta,config,body.id))));
      if(action==='db-discard'&&method==='POST')return json(response,200,await exclusive(p,async()=>{await atomicJson(path.join(dbMeta,'database-pending.json'),[]);return {ok:true};}));
      if(action==='db-chat'&&method==='GET') {
        const state=await tasks.state(dbChatMeta);if(state.status==='running'&&!tasks.running(p.key+'/database')){state.status='failed';const last=state.messages.at(-1);if(last){last.status='failed';last.error='服务已重启，可继续提问';}await atomicJson(path.join(dbChatMeta,'chat.json'),state);}return json(response,200,state);
      }
      if(action==='db-chat'&&method==='POST') {
        assertIdle(p);const body=await jsonBody(request,60000);if(typeof body.text!=='string'||!body.text.trim()||body.text.length>50000)throw new HttpError(400,'消息需为1–50000字符');if(!(await publicDatabase(dbMeta)).configured)throw new HttpError(400,'请先配置数据库连接');
        usageText=body.text.trim();
        const selected=await selectSkills(skillsRoot,body.skillIds||[]);
        if(body.images?.length)throw new HttpError(400,'数据库模式暂不接收图片附件，请切回智码模式');
        return json(response,202,await exclusive(p,()=>tasks.start(p.key+'/database',p.files,dbChatMeta,body.text,[],selected,false,{meta:dbMeta,config:dbConfig},modelForTurn(config.model,body.thinkingEnabled))));
      }
      if(action==='db-stop'&&method==='POST'){await tasks.stop(p.key+'/database');return json(response,200,{ok:true});}
      if(action==='runs'&&method==='GET') {
        const root=path.join(p.meta,'runs'),records=[];
        for(const entry of await fs.readdir(root).catch(error=>{if(error.code==='ENOENT')return [];throw error;}))if(uuidPattern.test(entry)) {
          const record=await readJson(path.join(root,entry,'result.json'),null);if(record)records.push(record);
        }
        records.sort((a,b)=>b.createdAt.localeCompare(a.createdAt));return json(response,200,{records:records.slice(0,20)});
      }
      const conversationRoot=action.startsWith('db-')?dbMeta:p.rootMeta,activeId=action.startsWith('db-')?dbId:p.conversationId;
      if(['conversation-export','db-conversation-export'].includes(action)&&method==='GET'){
        const meta=activeId==='legacy'?conversationRoot:path.join(conversationRoot,'conversations',activeId),state=await tasks.state(meta);
        const text='# '+p.info.name+' · '+(action.startsWith('db-')?'数据库对话':'项目对话')+'\n\n'+state.messages.map(t=>'## 用户\n\n'+t.user+'\n\n## 东安智码\n\n'+(t.assistant||t.streaming||'')+(t.error?'\n\n状态：'+t.error:'')).join('\n\n---\n\n');
        response.writeHead(200,{'Content-Type':'text/markdown; charset=utf-8','Content-Disposition':"attachment; filename*=UTF-8''"+encodeURIComponent(p.info.name+'-对话.md')});response.end(text);return;
      }
      if(['conversation-delete','db-conversation-delete','conversation-restore','db-conversation-restore'].includes(action)&&method==='POST')return json(response,200,await exclusive(p,async()=>{
        const body=await jsonBody(request,2000),id=body.id,restoring=action.endsWith('restore');if(body.confirm!==true)throw new HttpError(400,'请确认对话操作');if(id!=='legacy'&&!uuidPattern.test(id||''))throw new HttpError(400,'对话标识无效');
        const file=id==='legacy'?path.join(conversationRoot,'legacy-info.json'):path.join(conversationRoot,'conversations',id,'conversation.json');
        const info=await readJson(file,id==='legacy'?{id:'legacy',name:'默认对话',createdAt:p.info.createdAt}:null);if(!info)throw new HttpError(404,'对话不存在');
        if(restoring){if(!info.deletedAt)throw new HttpError(409,'对话不在回收站');delete info.deletedAt;}else{if(info.deletedAt)throw new HttpError(409,'对话已删除');await assertNoProposals(p);info.deletedAt=new Date().toISOString();
          if(activeId===id){const next={id:randomUUID(),name:'新对话',createdAt:new Date().toISOString()},meta=path.join(conversationRoot,'conversations',next.id);await fs.mkdir(path.join(meta,'staged'),{recursive:true});await atomicJson(path.join(meta,'conversation.json'),next);await atomicJson(path.join(conversationRoot,'active-conversation.json'),{id:next.id});}
        }await atomicJson(file,info);return {ok:true};
      }));
      if(['conversations','db-conversations'].includes(action)&&method==='GET') {
        const items=[await readJson(path.join(conversationRoot,'legacy-info.json'),{id:'legacy',name:'默认对话',createdAt:p.info.createdAt})];
        const root=path.join(conversationRoot,'conversations');await fs.mkdir(root,{recursive:true});
        for(const entry of await fs.readdir(root))if(uuidPattern.test(entry)) {
          const info=await readJson(path.join(root,entry,'conversation.json'),null);if(info)items.push(info);
        }
        return json(response,200,{conversations:items.filter(i=>!i.deletedAt),trash:items.filter(i=>i.deletedAt),activeId});
      }
      if(['conversations','db-conversations'].includes(action)&&method==='POST')return json(response,201,await exclusive(p,async()=>{
        const body=await jsonBody(request,4096),name=body.name||'新对话';
        if(typeof name!=='string'||!name.trim()||name.length>80)throw new HttpError(400,'对话名称需为1–80字符');
        const root=path.join(conversationRoot,'conversations');await fs.mkdir(root,{recursive:true});
        if((await fs.readdir(root)).length>=100)throw new HttpError(413,'单项目对话数已达到100个');
        const info={id:randomUUID(),name:name.trim(),createdAt:new Date().toISOString()},meta=path.join(root,info.id);
        await fs.mkdir(path.join(meta,'staged'),{recursive:true});await atomicJson(path.join(meta,'conversation.json'),info);
        await atomicJson(path.join(conversationRoot,'active-conversation.json'),{id:info.id});return {conversation:info};
      }));
      if(['conversation','db-conversation'].includes(action)&&method==='PUT')return json(response,200,await exclusive(p,async()=>{
        const {id}=await jsonBody(request,4096);
        if(id!=='legacy'&&(!uuidPattern.test(id)||!await readJson(path.join(conversationRoot,'conversations',id,'conversation.json'),null)))throw new HttpError(404,'对话不存在');
        const info=await readJson(id==='legacy'?path.join(conversationRoot,'legacy-info.json'):path.join(conversationRoot,'conversations',id,'conversation.json'),{});if(info.deletedAt)throw new HttpError(404,'对话已删除，请先从回收站恢复');
        await atomicJson(path.join(conversationRoot,'active-conversation.json'),{id});return {ok:true};
      }));
      if(action==='files' && method==='GET'){
        const directories=[];async function visit(directory,prefix=''){for(const entry of await fs.readdir(directory,{withFileTypes:true})){if(!entry.isDirectory()||entry.isSymbolicLink())continue;const relative=prefix+entry.name;directories.push(relative);if(directories.length>config.maxFiles)throw new HttpError(413,'项目目录数量超过限制');await visit(path.join(directory,entry.name),relative+'/');}}
        await visit(p.files);return json(response,200,{files:await listFiles(p.files,config.maxFiles),directories:directories.sort(),project:p.info});
      }
      if(action==='trash'&&method==='GET')return json(response,200,{items:await listTrash(p.rootMeta)});
      if(action==='publish-tool'&&method==='POST')return json(response,201,await exclusive(p,async()=>{await assertNoProposals(p);const body=await jsonBody(request,8000),relative=safeRelative(body.path);if(!/\.html?$/i.test(relative))throw new HttpError(400,'请选择已确认保存的HTML工具文件');const file=await safePath(p.files,relative);if((await fs.stat(file)).size>1024*1024)throw new HttpError(413,'工具超过1MB');const html=new TextDecoder('utf-8',{fatal:true}).decode(await fs.readFile(file));return {item:await gallery.create(user,{...body,html})};}));
      if(action==='trash'&&method==='POST')return json(response,200,await exclusive(p,async()=>{
        await assertNoProposals(p);const body=await jsonBody(request,4000);if(body.confirm!==true)throw new HttpError(400,'删除需要明确确认');
        const item=await trashPath(p.files,p.rootMeta,body.path,config.maxWorkspaceMB*1024*1024);await saveInfo(p);return {ok:true,item};
      }));
      if(action==='restore-trash'&&method==='POST')return json(response,200,await exclusive(p,async()=>{
        await assertNoProposals(p);const body=await jsonBody(request,4000);if(!uuidPattern.test(body.id||''))throw new HttpError(400,'回收记录无效');
        const item=await restoreTrash(p.files,p.rootMeta,body.id,{files:(await listFiles(p.files,config.maxFiles)).length,bytes:await workspaceSize(user),maxFiles:config.maxFiles,maxBytes:config.maxWorkspaceMB*1024*1024});await saveInfo(p);return {ok:true,item};
      }));
      if(['move','copy'].includes(action)&&method==='POST')return json(response,200,await exclusive(p,async()=>{
        const body=await jsonBody(request,4000),from=safeRelative(body.from),to=safeRelative(body.to);
        if(from===to||to.startsWith(from+'/'))throw new HttpError(400,'不能移动到自身或自身子目录');
        const metas=[p.rootMeta],conversations=path.join(p.rootMeta,'conversations');
        try{for(const entry of await fs.readdir(conversations))if(uuidPattern.test(entry))metas.push(path.join(conversations,entry));}catch(e){if(e.code!=='ENOENT')throw e;}
        for(const meta of metas)if(Object.keys(await proposalFiles(meta)).length)throw new HttpError(409,'项目有待确认AI修改，请先应用或放弃，再移动文件');
        const source=await safePath(p.files,from),target=await safePath(p.files,to),sourceInfo=await fs.lstat(source);
        try{await fs.lstat(target);throw new HttpError(409,'目标已存在，不会覆盖：'+to);}catch(e){if(e.code!=='ENOENT')throw e;}
        if(action==='copy'){
          if(!sourceInfo.isFile())throw new HttpError(400,'此操作仅复制文件，文件夹请下载项目ZIP或移动');
          if((await listFiles(p.files,config.maxFiles)).length>=config.maxFiles||await workspaceSize(user)+sourceInfo.size>config.maxWorkspaceMB*1024*1024)throw new HttpError(413,'复制后超过工作区限制');
          await fs.mkdir(path.dirname(target),{recursive:true});await fs.copyFile(source,target,fs.constants.COPYFILE_EXCL);try{await saveInfo(p);}catch(e){await fs.unlink(target);throw e;}return {ok:true,from,to};
        }
        await fs.mkdir(path.dirname(target),{recursive:true});await fs.rename(source,target);
        try{await saveInfo(p);}catch(e){await fs.rename(target,source);throw e;}
        return {ok:true,from,to};
      }));
      if(action==='file' && method==='GET') {
        if(url.searchParams.get('raw')==='1') {
          const target=await safePath(p.files,url.searchParams.get('path'));
          if((await fs.stat(target)).size>1024*1024)throw new HttpError(413,'内置编辑器支持 1MB 以下文本；大文件请分段预览或下载');
          const data=await fs.readFile(target);if(data.includes(0))throw new HttpError(400,'此文件为二进制，请下载到本机打开');
          const content=data.toString('utf8');if(content.includes('\ufffd'))throw new HttpError(400,'此文件可能不是 UTF-8 编码，请下载后编辑，避免损坏编码');
          return json(response,200,{path:url.searchParams.get('path'),content});
        }
        return json(response,200,await readRange(p.files,url.searchParams.get('path'),Number(url.searchParams.get('start')||1),400));
      }
      if(action==='file' && method==='PUT')return json(response,200,await exclusive(p,async()=>{
        const body=await jsonBody(request,2*1024*1024);
        if(typeof body.content!=='string'||Buffer.byteLength(body.content)>1024*1024)throw new HttpError(400,'可编辑文本上限为 1MB');
        const files=await listFiles(p.files,config.maxFiles),existing=files.find(f=>f.path===body.path);
        if((!existing&&files.length>=config.maxFiles)||await workspaceSize(user)+Buffer.byteLength(body.content)-(existing?.size||0)>config.maxWorkspaceMB*1024*1024)throw new HttpError(413,'保存后超过个人工作区限制');
        await revision(p,[{path:safeRelative(body.path),data:Buffer.from(body.content)}],'手工编辑文件');return {ok:true};
      }));
      if(action==='upload' && method==='POST')return json(response,200,await exclusive(p,()=>upload(request,p,user,url.searchParams.get('overwrite')==='1')));
      if(action==='download' && method==='GET') {
        assertIdle(p);
        const relative=url.searchParams.get('path');
        if(relative) {
          const target=await safePath(p.files,relative),data=await fs.readFile(target);
          response.writeHead(200,{'Content-Type':'application/octet-stream','Content-Disposition':`attachment; filename*=UTF-8''${encodeURIComponent(path.basename(relative))}`});response.end(data);return;
        }
        let files=await listFiles(p.files,config.maxFiles);
        if(url.searchParams.get('changed')==='1') {
          const latest=await readJson(path.join(p.meta,'latest-revision.json'),null);
          if(!latest)throw new HttpError(400,'当前项目还没有可下载的修改');
          const names=new Set(latest.files.map(f=>f.path));files=files.filter(f=>names.has(f.path));
        }
        response.writeHead(200,{'Content-Type':'application/zip','Content-Disposition':`attachment; filename*=UTF-8''${encodeURIComponent(p.info.name+'.zip')}`});await zipFiles(p.files,files,response);return;
      }
      if(action==='chat' && method==='GET') {
        const state=await tasks.state(p.meta);
        if(state.status==='running'&&!tasks.running(p.key)) {state.status='failed';const last=state.messages.at(-1);if(last){last.status='failed';last.error='服务已重启或任务中断，可以继续发送消息';}await atomicJson(path.join(p.meta,'chat.json'),state);}
        state.plan=await readJson(path.join(p.meta,'plan.json'),null);
        return json(response,200,state);
      }
      if(action==='chat' && method==='POST') {
        assertIdle(p);const body=await jsonBody(request,15*1024*1024);
        usageText=typeof body.text==='string'?body.text.trim():'';
        if(typeof body.text!=='string'||!body.text.trim()||body.text.length>50000)throw new HttpError(400,'请输入 1–50000 字符的消息');
        const images=body.images || [];
        if(!Array.isArray(images)||images.length>4||images.some(i=>typeof i.data!=='string'||i.data.length>4*1024*1024||!['image/png','image/jpeg','image/webp','image/gif'].includes(i.mimeType)))throw new HttpError(400,'每次最多 4 张图片，每张不超过约 3MB');
        const skills=await selectSkills(skillsRoot,body.skillIds||[]);
        return json(response,202,await exclusive(p,()=>tasks.start(p.key,p.files,p.meta,body.text,images,skills,body.authorizeExecution===true,null,modelForTurn(config.model,body.thinkingEnabled))));
      }
      if(action==='stop' && method==='POST'){await tasks.stop(p.key);return json(response,200,{ok:true});}
      if(action==='proposals' && method==='GET') {
        const proposals=await proposalFiles(p.meta),result=[];
        if(url.searchParams.get('summary')==='1')return json(response,200,{files:Object.entries(proposals).map(([path,item])=>({path,operation:item.operation||'write'}))});
        for(const [relative,item] of Object.entries(proposals))result.push({...item,content:item.operation==='delete'?'':await fs.readFile(await safePath(path.join(p.meta,'staged'),relative),'utf8')});
        return json(response,200,{files:result});
      }
      if(action==='apply' && method==='POST')return json(response,200,await exclusive(p,async()=>{
        const proposals=await proposalFiles(p.meta),changes=[];
        for(const [relative,item] of Object.entries(proposals)) {
          if(item.operation==='delete'){
            const current=await fs.readFile(await safePath(p.files,relative));if(hash(current)!==item.beforeHash)throw new HttpError(409,'文件在生成删除建议后发生变化，请重新生成：'+relative);
            changes.push({path:relative,data:null});continue;
          }
          let current=null;try{current=await fs.readFile(await safePath(p.files,relative),'utf8');}catch(e){if(e.code!=='ENOENT')throw e;}
          if(current!==item.original)throw new HttpError(409,'文件在生成修改后发生了变化，请重新生成：'+relative);
          changes.push({path:relative,data:await fs.readFile(await safePath(path.join(p.meta,'staged'),relative))});
        }
        if(!changes.length)throw new HttpError(400,'没有待应用的修改');
        const currentFiles=await listFiles(p.files,config.maxFiles),map=new Map(currentFiles.map(f=>[f.path,f.size]));
        const delta=changes.reduce((n,f)=>n+(f.data?.length||0)-(map.get(f.path)||0),0);
        if(currentFiles.length+changes.filter(f=>f.data!==null&&!map.has(f.path)).length-changes.filter(f=>f.data===null).length>config.maxFiles || await workspaceSize(user)+delta>config.maxWorkspaceMB*1024*1024)throw new HttpError(413,'应用修改后超过工作区限制');
        const version=await revision(p,changes,'应用 AI 修改');await atomicJson(path.join(p.meta,'proposals.json'),{});return jsonValue(version);
      }));
      if(action==='discard' && method==='POST')return json(response,200,await exclusive(p,async()=>{await atomicJson(path.join(p.meta,'proposals.json'),{});return {ok:true};}));
      if(action==='undo' && method==='POST')return json(response,200,await exclusive(p,async()=>{
        const latest=await readJson(path.join(p.meta,'latest-revision.json'),null);if(!latest)throw new HttpError(400,'没有可恢复版本');
        for(const entry of latest.files) {
          const target=await safePath(p.files,entry.path);
          let current=null;try{current=await fs.readFile(target);}catch(e){if(e.code!=='ENOENT')throw e;}
          if((current===null?null:hash(current))!==entry.appliedHash)throw new HttpError(409,'文件已发生后续变化，不能直接恢复：'+entry.path);
        }
        const currentFiles=await listFiles(p.files,config.maxFiles);let delta=0,newFiles=0;
        for(const entry of latest.files){const before=entry.existed?await fs.stat(await safePath(path.join(p.meta,'revisions',latest.id),entry.path)):null;const current=currentFiles.find(f=>f.path===entry.path);delta+=(before?.size||0)-(current?.size||0);if(before&&!current)newFiles++;}
        if(currentFiles.length+newFiles>config.maxFiles||await workspaceSize(user)+delta>config.maxWorkspaceMB*1024*1024)throw new HttpError(413,'恢复后超过工作区限制');
        for(const entry of latest.files) {
          const target=await safePath(p.files,entry.path,true);
          if(entry.existed)await fs.copyFile(await safePath(path.join(p.meta,'revisions',latest.id),entry.path),target);else await fs.unlink(target);
        }
        await fs.unlink(path.join(p.meta,'latest-revision.json'));await saveInfo(p);return {ok:true};
      }));
      throw new HttpError(405,'不支持的方法');
    } catch(error) {
      if(response.headersSent){response.destroy();return;}
      const status=error.status || (error.code==='ENOENT'?404:500);
      const detail=error.message || '操作失败';
      if(status>=500) console.error(new Date().toISOString(),detail.replaceAll(config.model.apiKey||'\u0000','[密钥隐藏]'));
      json(response,status,{error:status===500?'服务处理失败，请查看服务器日志':detail});
    }
  });
  server.requestTimeout=120000;server.headersTimeout=30000;
  return {server,auth,tasks,usage,close:async()=>{await tasks.close();await Promise.allSettled([...imports]);await new Promise(r=>server.close(r));await usage.queue;}};
}
function nextConfig(services){return {services};}
function jsonValue(value){return {ok:true,revision:value};}
if(process.argv[1] && path.resolve(process.argv[1])===fileURLToPath(import.meta.url)) {
  const config=await loadConfig(),app=await createApp(config);
  app.server.listen(config.port,config.host,()=>console.log(`东安智码 Web · http://${config.host}:${config.port}\n个人工作区：${config.dataDirectory}\n引擎：DeepSeek Harness 0.2.0-rc.2`));
  for(const signal of ['SIGINT','SIGTERM'])process.on(signal,()=>app.close().then(()=>process.exit(0)));
}

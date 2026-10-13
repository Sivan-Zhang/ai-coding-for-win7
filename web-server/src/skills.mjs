import fs from 'node:fs/promises';
import path from 'node:path';
import {HttpError,id,atomicJson,readJson,listFiles,safePath,extractZip} from './storage.mjs';
import {readRange} from './project-tools.mjs';
import {validateJsonSchemaValue} from '@deepseek-ai/dsh-tools';

export async function listSkills(root) {
  await fs.mkdir(root,{recursive:true});
  const items=[];
  for(const entry of await fs.readdir(root)) {
    if(!/^[a-f0-9-]{36}$/.test(entry))continue;
    const item=await readJson(path.join(root,entry,'skill.json'),null);
    if(item)items.push(item);
  }
  return items.sort((a,b)=>a.name.localeCompare(b.name));
}
export function skillMetadata(text) {
  const header=/^---\r?\n([\s\S]*?)\r?\n---(?:\r?\n|$)/.exec(text);
  if(!header)throw new HttpError(400,'SKILL.md 开头需包含 name 和 description 的 YAML 信息');
  const get=key=>{
    const found=new RegExp('^'+key+':\\s*(.*)$','m').exec(header[1]);
    if(!found)return '';
    let value=found[1].trim();
    if(/^[>|][-+]?$/.test(value))value=header[1].slice(found.index+found[0].length).split(/\r?\n/).filter(line=>/^\s+\S/.test(line)).map(line=>line.trim()).join(' ');
    return value.replace(/^(['"])(.*)\1$/,'$2');
  };
  const name=get('name'),description=get('description');
  if(!/^[a-z0-9][a-z0-9-]{0,63}$/.test(name)||!description||description.length>1000)throw new HttpError(400,'Skill 名称需为小写英文、数字或连字符（最多64字）；请填写1000字以内的 description');
  return {name,description};
}
export async function importSkill(root,body) {
  if((await listSkills(root)).length>=50)throw new HttpError(413,'个人 Skills 数量已达到50个');
  const skillId=id(),temporary=path.join(root,'.import-'+skillId),files=path.join(temporary,'files');
  await fs.mkdir(files,{recursive:true});
  try {
    if(body.format==='markdown') {
      if(typeof body.content!=='string'||Buffer.byteLength(body.content)>128*1024)throw new HttpError(400,'SKILL.md 需为128KB以内文本');
      await fs.writeFile(path.join(files,'SKILL.md'),body.content,'utf8');
    } else if(body.format==='zip') {
      if(typeof body.data!=='string'||body.data.length>8*1024*1024||! /^[A-Za-z0-9+/]*={0,2}$/.test(body.data))throw new HttpError(400,'Skill ZIP 最大6MB');
      const archive=path.join(temporary,'skill.zip');await fs.writeFile(archive,Buffer.from(body.data,'base64'));
      await extractZip(archive,files,{maxFiles:200,maxExpandedMB:10});
      await fs.unlink(archive);
    } else throw new HttpError(400,'请上传 SKILL.md 或 Skill ZIP');
    const entries=await listFiles(files,200),mains=entries.filter(f=>path.posix.basename(f.path)==='SKILL.md');
    if(mains.length!==1||mains[0].size>128*1024)throw new HttpError(400,'压缩包需包含且仅包含一个128KB以内的 SKILL.md');
    const entry=mains[0].path,text=new TextDecoder('utf-8',{fatal:true}).decode(await fs.readFile(await safePath(files,entry)));
    const info={id:skillId,...skillMetadata(text),entry,files:entries.length,createdAt:new Date().toISOString()};
    await atomicJson(path.join(temporary,'skill.json'),info);
    await fs.rename(temporary,path.join(root,skillId));
    return info;
  } finally {
    await fs.rm(temporary,{recursive:true,force:true});
  }
}
export async function copySkill(root,source) {
  if((await listSkills(root)).length>=50)throw new HttpError(413,'个人 Skills 数量已达到50个');
  const entries=await listFiles(source,200),mains=entries.filter(f=>path.posix.basename(f.path)==='SKILL.md');
  if(mains.length!==1||mains[0].size>128*1024||entries.reduce((n,f)=>n+f.size,0)>10*1024*1024)throw new HttpError(400,'Skill 包结构或大小无效');
  const text=new TextDecoder('utf-8',{fatal:true}).decode(await fs.readFile(await safePath(source,mains[0].path)));
  const skillId=id(),temporary=path.join(root,'.import-'+skillId),files=path.join(temporary,'files');
  await fs.mkdir(files,{recursive:true});
  try{
    for(const f of entries)await fs.copyFile(await safePath(source,f.path),await safePath(files,f.path,true));
    const info={id:skillId,...skillMetadata(text),entry:mains[0].path,files:entries.length,createdAt:new Date().toISOString()};
    await atomicJson(path.join(temporary,'skill.json'),info);await fs.rename(temporary,path.join(root,skillId));return info;
  }finally{await fs.rm(temporary,{recursive:true,force:true});}
}
export async function selectSkills(root,requested) {
  if(!Array.isArray(requested)||requested.length>10||requested.some(value=>typeof value!=='string'))throw new HttpError(400,'每次最多选择10个 Skills');
  const available=await listSkills(root),selected=[];
  for(const skillId of new Set(requested)) {
    const info=available.find(s=>s.id===skillId);
    if(!info)throw new HttpError(404,'选中的 Skill 不存在或不属于当前用户');
    selected.push({...info,root:path.join(root,skillId,'files')});
  }
  return selected;
}
export function registerSkillTools(ctx,skills) {
  if(!skills.length)return;
  const properties={skillId:{type:'string'},path:{type:'string'},startLine:{type:'integer'},count:{type:'integer'}};
  const schema={type:'object',properties,required:['skillId'],additionalProperties:false};
  ctx.tools.register({name:'read_skill',description:'读取用户本次选中的 Skill 主文档或同包资源。path 相对 Skill 包根目录，省略读取主文档；nextLine 表示需要继续读取。上传脚本不能在宿主系统执行。',parameters:schema,
    output:{schema:{type:'object',additionalProperties:true},render:(_args,value)=>[{type:'text',text:JSON.stringify(value)}]},
    execute:async args=>{
      const errors=validateJsonSchemaValue(schema,args,'arguments');if(errors.length)throw new Error('Skill 工具参数错误');
      const skill=skills.find(s=>s.id===args.skillId);if(!skill)throw new Error('本次未选择该 Skill');
      return {...await readRange(skill.root,args.path||skill.entry,args.startLine,args.count),skill:skill.name};
    }
  });
}

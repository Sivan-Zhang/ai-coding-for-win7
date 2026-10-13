import fs from 'node:fs/promises';
import path from 'node:path';
import {randomUUID} from 'node:crypto';
import {safePath,safeRelative,readJson,atomicJson,HttpError} from './storage.mjs';

export async function treeUsage(root) {
  let bytes=0,files=0;
  async function visit(target){const stat=await fs.lstat(target);if(stat.isSymbolicLink())throw new HttpError(400,'不能删除或恢复包含符号链接的目录');if(stat.isDirectory()){for(const name of await fs.readdir(target))await visit(path.join(target,name));}else if(stat.isFile()){files++;bytes+=stat.size;}else throw new HttpError(400,'不支持此文件类型');}
  await visit(root);return {bytes,files};
}
export async function listTrash(meta){return readJson(path.join(meta,'trash.json'),[]);}
export async function trashPath(files,meta,relative,maxBytes){
  relative=safeRelative(relative);const source=await safePath(files,relative),usage=await treeUsage(source),items=await listTrash(meta);
  if(items.length>=100||items.reduce((n,i)=>n+i.bytes,0)+usage.bytes>maxBytes)throw new HttpError(413,'项目回收区达到容量或100条上限，请先恢复并下载备份；不会自动永久删除');
  const id=randomUUID(),root=path.join(meta,'trash');await fs.mkdir(root,{recursive:true});
  const target=await safePath(root,id),item={id,path:relative,...usage,deletedAt:new Date().toISOString()};
  await fs.rename(source,target);
  try{await atomicJson(path.join(meta,'trash.json'),[item,...items]);}catch(e){await fs.rename(target,source);throw e;}
  return item;
}
export async function restoreTrash(files,meta,id,limits){
  const items=await listTrash(meta),item=items.find(i=>i.id===id);if(!item)throw new HttpError(404,'回收记录不存在');
  const source=await safePath(path.join(meta,'trash'),item.id),target=await safePath(files,item.path),usage=await treeUsage(source);
  if(usage.files+limits.files>limits.maxFiles||usage.bytes+limits.bytes>limits.maxBytes)throw new HttpError(413,'恢复后超过工作区限制');
  try{await fs.lstat(target);throw new HttpError(409,'原路径已存在，不会覆盖：'+item.path);}catch(e){if(e.code!=='ENOENT')throw e;}
  await fs.mkdir(path.dirname(target),{recursive:true});await fs.rename(source,target);
  try{await atomicJson(path.join(meta,'trash.json'),items.filter(i=>i.id!==id));}catch(e){await fs.rename(target,source);throw e;}
  return item;
}

import fs from 'node:fs/promises';
import path from 'node:path';
import { createReadStream } from 'node:fs';
import {createHash} from 'node:crypto';
import { createInterface } from 'node:readline';
import { safePath, safeRelative, listFiles, atomicJson, readJson, HttpError } from './storage.mjs';
import { validateJsonSchemaValue } from '@deepseek-ai/dsh-tools';
import {executeIsolated} from './execution.mjs';

export async function readRange(root, relative, start = 1, count = 100) {
  const file = await safePath(root, relative);
  const handle = await fs.open(file, 'r');
  const sample = Buffer.alloc(1024);
  let bytesRead;
  try { bytesRead = (await handle.read(sample, 0, 1024, 0)).bytesRead; } finally { await handle.close(); }
  if (sample.subarray(0,bytesRead).includes(0)) throw new HttpError(400, '这是二进制文件，请下载或作为图片附件发送');
  try { new TextDecoder('utf-8',{fatal:true}).decode(sample.subarray(0,bytesRead),{stream:true}); }
  catch { throw new HttpError(400,'文本不是 UTF-8 编码，请转换编码后重新上传'); }
  start = Math.max(1, Math.floor(start)); count = Math.min(400, Math.max(1, Math.floor(count)));
  const input = createReadStream(file, { encoding: 'utf8' });
  const reader = createInterface({ input, crlfDelay: Infinity });
  let number = 0, text = '', nextLine = null;
  try {
    for await (const line of reader) {
      number++;
      if (number < start) continue;
      if (number >= start + count || text.length + line.length > 12000) {
        if (!text && line.length > 12000) text = `${number}: ${line.slice(0,12000)}\n[本行过长，仅显示前 12000 字符；请用 read_text_chunk 分段读取]\n`;
        nextLine = number; break;
      }
      text += `${number}: ${line}\n`;
    }
  } finally { reader.close(); input.destroy(); }
  return { path: relative, text, nextLine };
}
export async function proposalFiles(metadataRoot) { return readJson(path.join(metadataRoot, 'proposals.json'), {}); }
export async function stageText(projectRoot,metadataRoot,relative,content) {
  relative=safeRelative(relative);
  if(Buffer.byteLength(content,'utf8')>1024*1024)throw new Error('单个文本文件超过1MB，请拆分文档或代码文件');
  const target=await safePath(projectRoot,relative),staged=await safePath(path.join(metadataRoot,'staged'),relative,true),proposals=await proposalFiles(metadataRoot);
  if(proposals[relative]?.operation==='delete')throw new Error('该文件已有待确认删除，请先放弃删除建议再修改');
  if(!Object.hasOwn(proposals,relative)&&Object.keys(proposals).length>=100)throw new Error('待确认文件超过100个');
  let original=proposals[relative]?.original ?? null;
  if(!Object.hasOwn(proposals,relative))try{const data=await fs.readFile(target);if(data.includes(0)||data.length>1024*1024)throw new Error('无法覆盖二进制或超过1MB的文件');original=new TextDecoder('utf-8',{fatal:true}).decode(data);}catch(error){if(error.code!=='ENOENT')throw error;}
  await fs.writeFile(staged,content,'utf8');
  await atomicJson(path.join(metadataRoot,'proposals.json'),{...proposals,[relative]:{path:relative,original,updatedAt:new Date().toISOString()}});
  return {path:relative,status:'pending-user-approval',characters:content.length};
}
export async function stageDelete(projectRoot,metadataRoot,relative,reason) {
  relative=safeRelative(relative);if(typeof reason!=='string'||!reason.trim()||reason.length>1000)throw new Error('请说明删除原因（1–1000字符）');
  const proposals=await proposalFiles(metadataRoot);
  if(proposals[relative])throw new Error('该文件已有待确认修改，请先应用或放弃');
  if(Object.keys(proposals).length>=100)throw new Error('待确认文件超过100个');
  const target=await safePath(projectRoot,relative),stat=await fs.stat(target);
  if(!stat.isFile())throw new Error('delete_file仅接受单个文件；删除目录请由用户在文件树操作');
  if(stat.size>100*1024*1024)throw new Error('文件超过100MB，请由用户在文件树删除');
  const bytes=await fs.readFile(target);let original=null;
  if(bytes.length<=1024*1024&&!bytes.includes(0))try{original=new TextDecoder('utf-8',{fatal:true}).decode(bytes);}catch{}
  await atomicJson(path.join(metadataRoot,'proposals.json'),{...proposals,[relative]:{path:relative,operation:'delete',reason,original,size:bytes.length,beforeHash:createHash('sha256').update(bytes).digest('hex'),updatedAt:new Date().toISOString()}});
  return {path:relative,operation:'delete',status:'pending-user-approval',message:'正式文件尚未删除，等待用户确认'};
}
export function registerProjectTools(ctx, options) {
  const {projectRoot,metadataRoot,maxFiles}=options;
  let fileIndex;
  const indexedFiles=()=>fileIndex||(fileIndex=listFiles(projectRoot,maxFiles));
  async function currentText(relative,allowMissing=false) {
    const proposals=await proposalFiles(metadataRoot);if(proposals[relative]?.operation==='delete')throw new Error('该文件已标记待确认删除');const root=Object.hasOwn(proposals,relative)?path.join(metadataRoot,'staged'):projectRoot;
    const target=await safePath(root,relative);
    try {if((await fs.stat(target)).size>10*1024*1024)throw new Error('文本超过10MB，请按行读取');const bytes=await fs.readFile(target);if(bytes.includes(0))throw new Error('不是文本文件');return new TextDecoder('utf-8',{fatal:true}).decode(bytes);}
    catch(error){if(allowMissing&&error.code==='ENOENT')return '';throw error;}
  }
  const definitions = [
    ['list_files', '列出当前项目文件。query 可按路径或文件名过滤；分页读取。', { query: {type:'string'}, offset:{type:'integer'} }, [], async args => {
      const all = (await indexedFiles()).filter(f=>!args.query || f.path.toLowerCase().includes(args.query.toLowerCase()));
      const offset = Math.max(0,args.offset || 0);
      return { files: all.slice(offset,offset+75), total:all.length, nextOffset:all.length>offset+75?offset+75:null };
    }],
    ['read_file', '按行读取项目文本文件。nextLine 表示还有内容，不能将已读取部分当作全文。', { path:{type:'string'}, startLine:{type:'integer'}, count:{type:'integer'} }, ['path'], async args => {
      const proposals = await proposalFiles(metadataRoot);
      const staged = Object.hasOwn(proposals,args.path) ? proposals[args.path] : null;
      if(staged?.operation==='delete')return {...await readRange(projectRoot,args.path,args.startLine,args.count),pendingDeletion:true};
      if (staged) return { ...(await readRange(path.join(metadataRoot,'staged'),args.path,args.startLine,args.count)), pendingApproval:true };
      return readRange(projectRoot,args.path,args.startLine,args.count);
    }],
    ['search_text', '在当前项目 UTF-8 文本文件中查找字面文本，返回路径和行号。大文件应使用 read_file 分段读取。', { text:{type:'string'}, pathContains:{type:'string'} }, ['text'], async args => {
      if (!args.text || args.text.length > 300) throw new Error('搜索内容需为 1–300 字符');
      const matches = []; let skipped = 0, searched = 0;
      for (const file of await indexedFiles()) {
        if (args.pathContains && !file.path.includes(args.pathContains)) continue;
        if (file.size > 1024*1024 || searched >= 2000) { skipped++; continue; }
        const data = await fs.readFile(await safePath(projectRoot,file.path));
        if (data.includes(0)) continue;
        searched++;
        for (const [i,line] of data.toString('utf8').split(/\r?\n/).entries()) {
          if (line.toLowerCase().includes(args.text.toLowerCase())) matches.push({path:file.path,line:i+1,text:line.slice(0,500)});
          if (matches.length >= 50) return { matches,truncated:true,skipped };
        }
      }
      return { matches,truncated:false,skipped };
    }],
    ['propose_file', '创建或修改文本文件的待确认版本。写入暂存区，不会直接修改正式项目。必须先读取已有文件；返回待用户应用状态。', { path:{type:'string'}, content:{type:'string'} }, ['path','content'], async args => {
      return stageText(projectRoot,metadataRoot,args.path,args.content);
    }],
    ['delete_file','提出删除单个项目文件的建议（不是立即删除）。仅在用户要求删除时使用，必须说明原因；需网页确认才删除，并保留最近版本恢复。目录由用户右键删除。',{path:{type:'string'},reason:{type:'string'}},['path','reason'],args=>stageDelete(projectRoot,metadataRoot,args.path,args.reason)],
    ['edit_file','精确替换文件中唯一一处 oldText，避免重复输出整个文件。先 read_file；不存在或出现多处会拒绝。仅暂存。',{path:{type:'string'},oldText:{type:'string'},newText:{type:'string'}},['path','oldText','newText'],async args=>{
      if(!args.oldText)throw new Error('oldText 不能为空');
      const content=await currentText(args.path),index=content.indexOf(args.oldText);
      if(index<0)throw new Error('原文本不匹配，请重新读取文件');
      if(content.indexOf(args.oldText,index+1)>=0)throw new Error('原文本匹配多处，请提供更具体的上下文');
      return stageText(projectRoot,metadataRoot,args.path,content.slice(0,index)+args.newText+content.slice(index+args.oldText.length));
    }],
    ['append_file','为长文档分章节追加文本，可创建新文档。读取末尾确认后继续追加，不要反复输出全文。仅暂存。',{path:{type:'string'},content:{type:'string'},expectedTail:{type:'string'}},['path','content','expectedTail'],async args=>{
      const content=await currentText(args.path,true);
      if(args.expectedTail.length>1000||(!args.expectedTail&&content)||!content.endsWith(args.expectedTail))throw new Error('文档末尾不匹配，请先读取当前暂存文本末尾，防止重复追加');
      return stageText(projectRoot,metadataRoot,args.path,content+args.content);
    }],
    ['read_text_chunk','按字符偏移读取10MB以内文本，适用于单行超长文件和文档末尾。offset=-1 从末尾读取；返回 nextOffset，不丢弃后续内容。',{path:{type:'string'},offset:{type:'integer'},count:{type:'integer'}},['path'],async args=>{
      const text=await currentText(args.path),count=Math.max(1,Math.min(24000,args.count||12000));
      const offset=args.offset===-1?Math.max(0,text.length-count):Math.max(0,args.offset||0),end=Math.min(text.length,offset+count);
      return {path:args.path,text:text.slice(offset,end),offset,nextOffset:end<text.length?end:null,totalCharacters:text.length};
    }],
    ['run_command','仅在用户明确授权且隔离后端可用时运行测试/构建。Linux shell，无网络，正式项目与暂存修改合成可写临时副本，可在当前目录运行；产物随后销毁，修复需使用 edit_file/propose_file 暂存。默认30秒，最长120秒；长期服务器应短时健康检查，不等待它自行退出。缺少依赖立即报告具体环境缺项，不反复下载。返回真实退出码和输出。',{command:{type:'string'},cwd:{type:'string'},timeoutSeconds:{type:'integer'}},['command'],args=>executeIsolated(options,args)],
    ['update_plan','记录复杂任务计划及进度；简单问答不必使用。每项有 title 和 status（pending/in_progress/completed），不要在未测试时标注已验证。',{items:{type:'array',maxItems:30,items:{type:'object',properties:{title:{type:'string',maxLength:300},status:{type:'string',enum:['pending','in_progress','completed']}},required:['title','status'],additionalProperties:false}}},['items'],async args=>{
      const plan={items:args.items,updatedAt:new Date().toISOString()};await atomicJson(path.join(metadataRoot,'plan.json'),plan);return plan;
    }]
  ];
  // Defense in depth remains inside executeIsolated; don't advertise an unusable tool.
  for (const [name,description,properties,required,execute] of definitions.filter(d=>d[0]!=='run_command'||options.executionAuthorized)) ctx.tools.register({
    name,description,parameters:{type:'object',properties,required,additionalProperties:false},
    output:{schema:{type:'object',additionalProperties:true},render:(_args,value)=>[{type:'text',text:JSON.stringify(value)}]},
    execute:async args=>{
      const errors = validateJsonSchemaValue({type:'object',properties,required,additionalProperties:false},args,'arguments');
      if(errors.length)throw new Error('工具参数无效：'+errors.join('；'));
      return execute(args);
    }
  });
}

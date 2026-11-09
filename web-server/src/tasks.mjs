import { fork } from 'node:child_process';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import fs from 'node:fs/promises';
import { atomicJson, readJson, HttpError, id } from './storage.mjs';
import {explainFailure} from './diagnostics.mjs';
const worker = fileURLToPath(new URL('./harness-worker.mjs',import.meta.url));
export class Tasks {
  constructor(config) { this.config = config; this.active = new Map(); this.starting = new Set(); }
  running(key) { return this.active.has(key) || this.starting.has(key); }
  async state(meta) {
    const job=[...this.active.values()].find(value=>value.metadataRoot===meta);
    return job?{...structuredClone(job.state),waitMs:Math.max(0,performance.now()-job.waitStarted)}:readJson(path.join(meta,'chat.json'),{messages:[],status:'idle'});
  }
  async start(key,projectRoot,metadataRoot,text,images,skills=[],executionAuthorized=false,database=null,turnModel=null) {
    if(this.running(key)) throw new HttpError(409,'当前项目已有任务，请等待完成或点击停止');
    if(this.active.size + this.starting.size >= this.config.maxConcurrentTasks) throw new HttpError(429,'服务器任务较多，请稍后再试');
    if(!this.config.model.baseUrl || !this.config.model.name) throw new HttpError(400,'请先让管理员在模型设置中配置接口地址和模型名称');
    this.starting.add(key);
    try { return await this.startReserved(key,projectRoot,metadataRoot,text,images,skills,executionAuthorized,database,turnModel); }
    finally { this.starting.delete(key); }
  }
  async startReserved(key,projectRoot,metadataRoot,text,images,skills,executionAuthorized,database,turnModel) {
    const model=turnModel||this.config.model;
    const state = await this.state(metadataRoot);
    const turn = { id:id(),user:text,images:images.map(i=>i.name),skills:skills.map(s=>s.name),executionAuthorized,thinkingRequested:!!(model.thinkingFormat&&model.thinkingFormat!=='none'&&model.thinkingEnabled===true),thinking:'',assistant:'',trace:[],createdAt:new Date().toISOString(),status:'running',metrics:{modelSteps:[],toolCalls:[],usageSamples:0,inputTokens:0,outputTokens:0} };
    state.messages.push(turn); state.status = 'running';
    await atomicJson(path.join(metadataRoot,'chat.json'),state);
    const child = fork(worker,[],{cwd:projectRoot,stdio:['ignore','pipe','pipe','ipc'],env:{PATH:process.env.PATH,SystemRoot:process.env.SystemRoot,LANG:'C.UTF-8'}});
    const job = { child,state,turn,metadataRoot,queue:Promise.resolve(),done:false,logs:'',steps:0,streamTimer:null,continuations:0,started:Date.now(),modelStep:null,currentTool:null };
    this.active.set(key,job);
    job.waitStarted=performance.now();
    const save = () => { job.queue = job.queue.catch(()=>{}).then(()=>atomicJson(path.join(metadataRoot,'chat.json'),state));job.queue.catch(()=>{});return job.queue; };
    const finish = async(status,error) => {
      if(job.done) return; job.done = true; clearTimeout(job.timer);clearTimeout(job.streamTimer);clearTimeout(job.idleTimer);
      turn.metrics.totalMs=Date.now()-job.started;
      if(job.modelStep&&!job.modelStep.durationMs)job.modelStep.durationMs=Date.now()-job.modelStep.started;
      state.status = status; turn.status = status;
      turn.steps=job.steps;turn.finishedAt=new Date().toISOString();turn.outputContinuations=job.continuations;
      if(error) turn.error = String(error).replaceAll(this.config.model.apiKey || '\u0000','[密钥隐藏]').slice(0,1800);
      try { await save(); }
      catch(error) {
        state.status=turn.status='failed';turn.error='任务记录保存失败，请检查服务器磁盘空间与写入权限；暂存文件未主动删除。';
        console.error('任务记录保存失败：'+(error.code||'IO'));
        await save().catch(()=>{});
      } finally {
        child.send?.({type:'shutdown'},()=>{});
        const kill = setTimeout(()=>child.kill(),4000); kill.unref();
        // Do not admit an upload/apply until the worker is actually gone.
      }
    };
    job.finish=finish;
    const armIdle=()=>{clearTimeout(job.idleTimer);job.idleTimer=setTimeout(()=>finish('paused','模型连续 '+(this.config.modelIdleTimeoutSeconds||180)+' 秒没有返回有效输出，已暂停等待；上下文和暂存修改保留，可继续任务。请检查模型服务负载、网络或代理连接。'),(this.config.modelIdleTimeoutSeconds||180)*1000);};
    job.timer = setTimeout(()=>finish('paused','任务达到本轮时间预算，已暂停而非丢弃。会话与暂存修改保留，可点击继续任务。'),this.config.taskTimeoutSeconds*1000);
    child.stderr.on('data',chunk=>{job.logs=(job.logs+chunk).slice(-4000);});
    child.stdout.on('data',chunk=>{job.logs=(job.logs+chunk).slice(-4000);});
    child.on('error',error=>finish('failed',error.message));
    child.on('exit',async()=>{
      if(!job.done)await finish('failed','Harness 进程提前退出：'+job.logs).catch(()=>{});
      await job.queue.catch(()=>{});
      this.active.delete(key);
    });
    child.on('message',message=>{
      if(job.done) return;
      if(message.type === 'ready') child.send({type:'prompt',text,images});
      else if(message.type==='request-diagnostic') {
        if(job.modelStep){job.modelStep.requestCharacters=message.characters;job.modelStep.requestMessages=message.messages;}save();
      }
      else if(message.type==='compacted') {
        turn.assistant=message.count?'已整理模型上下文：'+message.count+' 个历史节点已压缩为摘要，涉及约 '+message.tokens+' 个原始 token。网页对话记录与项目文件未删除。':'当前没有可安全压缩的历史范围，无需整理。';save();
      }
      else if(message.type === 'stream') {
        const frame=message.frame;
        if(frame.type==='chunk'&&['text-delta','reasoning-delta','tool-call-delta'].includes(frame.chunk?.type)){armIdle();if(job.modelStep&&job.modelStep.firstDeltaMs===undefined)job.modelStep.firstDeltaMs=Date.now()-job.modelStep.started;if(frame.chunk.type==='text-delta'&&turn.metrics.firstTextMs===undefined)turn.metrics.firstTextMs=Date.now()-job.started;}
        if(frame.type==='start')turn.streaming='';
        else if(frame.type==='chunk' && frame.chunk?.type==='reasoning-delta'){turn.thinking=(turn.thinking+frame.chunk.text).slice(-100000);if(!job.streamTimer)job.streamTimer=setTimeout(()=>{job.streamTimer=null;save();},200);}
        else if(frame.type==='chunk' && frame.chunk?.type==='text-delta') {
          turn.streaming=(turn.streaming||'')+frame.chunk.text;
          if(!job.streamTimer)job.streamTimer=setTimeout(()=>{job.streamTimer=null;save();},200);
        }
      }
      else if(message.type === 'fatal') finish('failed',explainFailure(message.message));
      else if(message.type === 'settled') {
        const kind = message.reason?.kind;
        if(kind==='max-tokens') {
          const budget=this.config.maxOutputContinuations??3;
          if(job.continuations<budget) {
            job.continuations++;
            if(turn.streaming){turn.assistant+=(turn.assistant?'\n\n':'')+turn.streaming;turn.streaming='';}
            turn.trace.push({name:'输出续接',text:'模型达到单次输出上限，自动继续第 '+job.continuations+' 段；保持原任务和暂存文件。'});save();
            child.send({type:'prompt',text:'上一次输出达到模型单次 token 上限，尚未完成原任务，请从已完成位置继续，不要重头生成或重复内容。长文档必须使用 append_file 分章节追加，先读取末尾确认。未成功提交的工具参数不是有效修改，先检查暂存文件，再提交完整的必要修改。完成后报告真实验证结果。',images:[]});
          } else finish('paused','已自动续接 '+budget+' 次输出，达到本轮预算。内容和修改已保留，点击继续任务可接着完成。');
        }
        else if(kind !== 'completed') finish('failed',explainFailure(message.reason?.error?.message || '任务未正常完成：'+kind+'。可查看执行过程并继续提问。'));
        else if(!turn.assistant.trim())finish('failed','模型未返回文本回答，请继续提问或检查模型接口。');
        else finish('completed');
      } else if(message.type === 'event') {
        const event = message.event;
        if(event.type === 'assistant/message' || event.type === 'assistant/interrupted') {
          const usage=event.data.message.usage;if(usage&&Number.isFinite(usage.inputTokens)&&Number.isFinite(usage.outputTokens)&&(usage.inputTokens>0||usage.outputTokens>0)){turn.metrics.usageSamples++;turn.metrics.inputTokens+=usage.inputTokens+(usage.cacheReadTokens||0)+(usage.cacheWriteTokens||0);turn.metrics.outputTokens+=usage.outputTokens;}
          const text = (event.data.message.content || []).filter(b=>b.type==='text').map(b=>b.text).join('\n');
          if(text) turn.assistant += (turn.assistant?'\n\n':'')+text;
          turn.streaming='';
          save();
        } else if(event.type==='compaction/summary') {
          turn.trace.push({name:'上下文压缩',text:'已将 '+event.data.shadowedSeqs.length+' 个历史节点替换为摘要；原始记录保留。'});save();
        } else if(event.type === 'tool/call') {
          clearTimeout(job.idleTimer);job.waitStarted=performance.now();job.currentTool={name:event.data.name,started:Date.now()};turn.metrics.toolCalls.push(job.currentTool);
          turn.trace.push({name:event.data.name,arguments:String(event.data.arguments).slice(0,event.data.name.startsWith('db_')?32000:800),status:'called',createdAt:new Date().toISOString()}); save();
        } else if(event.type === 'tool/result') {
          if(job.currentTool){job.currentTool.durationMs=Date.now()-job.currentTool.started;job.currentTool=null;}job.waitStarted=performance.now();armIdle();
          turn.trace.push({name:'工具返回',text:JSON.stringify(event.data).slice(0,1500),status:'result'}); save();
        } else if(event.type === 'step/start') {job.modelStep={started:Date.now()};turn.metrics.modelSteps.push(job.modelStep);armIdle();if(++job.steps > (this.config.maxTaskSteps||300))finish('paused','本轮达到 '+(this.config.maxTaskSteps||300)+' 步工具预算，已暂停；会话和修改保留，可继续任务。');}
        else if(event.type==='step/end'){clearTimeout(job.idleTimer);if(job.modelStep)job.modelStep.durationMs=Date.now()-job.modelStep.started;}
        else if(event.type === 'error') { turn.trace.push({name:'错误',text:JSON.stringify(event.data).slice(0,1500)});save(); }
      }
    });
    const session = await readJson(path.join(metadataRoot,'session.json'),null) || {id:id()};
    await atomicJson(path.join(metadataRoot,'session.json'),session);
    child.send({type:'boot',options:{projectRoot,metadataRoot,model,sessionId:session.id,maxFiles:this.config.maxFiles,skills,execution:this.config.execution,executionAuthorized,database}});
    return {taskId:turn.id};
  }
  async stop(key) {
    const job = this.active.get(key);
    if(!job) return;
    await job.finish('cancelled','用户已停止任务；会话和暂存修改仍保留。');
  }
  async close() {
    await Promise.all([...this.active.values()].map(async job=>{
      await job.finish('cancelled','服务正在关闭，任务已停止；会话和修改保留。').catch(()=>{});
      if(job.child.exitCode!==null)return;
      await new Promise(resolve=>{job.child.once('exit',resolve);job.child.kill();});
      await job.queue.catch(()=>{});
    }));
  }
}

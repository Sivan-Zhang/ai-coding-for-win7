// Deterministic protocol fixture. It is not an AI model and must not be used to judge intelligence.
import http from 'node:http';
import path from 'node:path';
import {fileURLToPath} from 'node:url';
export function createMockModel(options={}) {
  const requests=[];
  const server=http.createServer(async(req,res)=>{
    if(req.url==='/v1/models'){res.setHeader('Content-Type','application/json');res.end(JSON.stringify({data:[{id:'codewise-test-model',...(options.contextWindow?{max_model_len:options.contextWindow}:{})}]}));return;}
    if(req.url!=='/v1/chat/completions'){res.writeHead(404);res.end();return;}
    let raw='';for await(const chunk of req)raw+=chunk;
    const body=JSON.parse(raw);requests.push(body);
    const messages=body.messages || [],lastUser=[...messages].reverse().find(m=>m.role==='user'),text=typeof lastUser?.content==='string'?lastUser.content:JSON.stringify(lastUser?.content);
    let answer='这是本地协议测试服务；请在模型设置中连接真实内网模型。',tool;
    let finishReason;
    const last=messages.at(-1);
    if(text.includes('等待取消测试')) { await new Promise(resolve=>setTimeout(resolve,5000)); }
    if(text.includes('You are now acting as a compaction engine'))answer='## Primary Request and Intent\n- Test project changes and conversation continuity.\n## Key Technical Concepts\n- Harness.\n## Files and Code\n- hello.txt.\n## Errors and Fixes\n- (none)\n## Pending Jobs\n- (none)\n## Current Work\n- Continue conversation.\n## Next Step\n- Answer user.\n## Critical Context\n- '+(JSON.stringify(messages).includes('BLUE-42')?'User marker BLUE-42.':'(none)');
    else if(!body.tools?.length&&JSON.stringify(messages).includes('BLUE-42'))answer='会话摘要：用户暗号 BLUE-42。';
    else if(text.includes('输出截断测试')) {answer='第一段';finishReason='length';}
    else if(text.includes('上一次输出达到模型单次'))answer='续接完成';
    else if(text.includes('数据库测试查询')){if(last.role!=='tool')tool={name:'db_query',arguments:JSON.stringify({sql:'SELECT COUNT(*) AS TOTAL FROM CW_STAFF'})};else answer='查询结果为2人。';}
    else if(text.includes('连接成功'))answer='连接成功';
    else if(text.includes('工具广场自然语言测试')){if(last.role!=='tool')tool={name:'propose_file',arguments:JSON.stringify({path:'tool.html',content:'<!doctype html><html lang="zh-CN"><meta charset="utf-8"><title>我的小工具</title><body><h1>测试办公工具</h1><textarea id="value"></textarea><button id="run">统计</button><p id="out"></p><script>document.getElementById("run").onclick=function(){document.getElementById("out").textContent=document.getElementById("value").value.length;};</script></body></html>'})};else answer='工具代码已暂存，请确认后预览并发布。';}
    else if(text.includes('删除工具协议测试')){if(last.role!=='tool')tool={name:'delete_file',arguments:JSON.stringify({path:'待删除.txt',reason:'用户要求删除测试文件'})};else answer='已提出删除建议，等待用户确认；尚未删除正式文件。';}
    else if(text.includes('记住暗号'))answer='已记住暗号 BLUE-42。';
    else if(text.includes('暗号是什么'))answer=JSON.stringify(messages).includes('BLUE-42')?'暗号是 BLUE-42。':'没有找到暗号。';
    else if(text.includes('修改示例文件')) {
      if(last.role!=='tool')tool={name:'list_files',arguments:JSON.stringify({query:'hello.txt'})};
      else if(last.name==='list_files'||String(last.content).includes('"files"'))tool={name:'read_file',arguments:JSON.stringify({path:'hello.txt'})};
      else if(last.name==='read_file'||String(last.content).includes('"nextLine"'))tool={name:'propose_file',arguments:JSON.stringify({path:'hello.txt',content:'Hello from Harness\n'})};
      else answer='已读取 hello.txt，并生成待确认修改。请查看修改预览后确认应用。';
    } else if(text.includes('图片测试'))answer=JSON.stringify(messages).includes('image_url')?'图片已通过多模态协议发送。':'未收到图片。';
    const message=tool?{role:'assistant',content:null,tool_calls:[{id:'call_'+requests.length,type:'function',function:tool}]}:{role:'assistant',content:answer};
    if(!body.stream){res.setHeader('Content-Type','application/json');res.end(JSON.stringify({id:'mock',choices:[{index:0,message,finish_reason:tool?'tool_calls':'stop'}],usage:{prompt_tokens:80,completion_tokens:30,total_tokens:110}}));return;}
    res.writeHead(200,{'Content-Type':'text/event-stream','Cache-Control':'no-cache'});
    const base={id:'mock-'+requests.length,object:'chat.completion.chunk',created:Math.floor(Date.now()/1000),model:body.model};
    const delta=tool?{role:'assistant',tool_calls:[{index:0,id:message.tool_calls[0].id,type:'function',function:tool}]}:{role:'assistant',content:answer};
    if(text.includes('思考协议测试'))res.write('data: '+JSON.stringify({...base,choices:[{index:0,delta:{role:'assistant',reasoning_content:'这是测试思考片段，不是实际模型推理。'},finish_reason:null}]})+'\n\n');
    res.write('data: '+JSON.stringify({...base,choices:[{index:0,delta,finish_reason:null}]})+'\n\n');
    res.write('data: '+JSON.stringify({...base,choices:[{index:0,delta:{},finish_reason:finishReason||(tool?'tool_calls':'stop')}],usage:{prompt_tokens:80,completion_tokens:30,total_tokens:110}})+'\n\n');res.end('data: [DONE]\n\n');
  });
  return {server,requests};
}
if(process.argv[1]&&path.resolve(process.argv[1])===fileURLToPath(import.meta.url)) {
  const mock=createMockModel();mock.server.listen(3099,'127.0.0.1',()=>console.log('本地协议测试服务：http://127.0.0.1:3099/v1；模型名：codewise-test-model\n这不是大模型，只用于验证上传、工具循环、图片协议和下载流程。'));
}

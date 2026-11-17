const fs=require('fs'),vm=require('vm'),assert=require('assert');
const html=fs.readFileSync(process.argv[2],'utf8'),script=html.match(/<script>([\s\S]*?)<\/script>/)[1];
async function check(kind){
 const nodes=new Map();const node=id=>{if(!nodes.has(id))nodes.set(id,{files:[],textContent:'',hidden:false,disabled:false,reset(){this.resetCount=(this.resetCount||0)+1;}});return nodes.get(id);};
 const exe=new Blob(['MZ']),meta={version:'1.10.9',build:2026111205,size:kind==='mismatch'?3:2,sha256:'a'.repeat(64)};
 node('updateManifest').files=[new Blob([JSON.stringify(meta)])];node('updateExe').files=[exe];
 let current=null,requests=0;
 class Reader{readAsText(file){file.text().then(value=>{this.result=value;this.onload();});}readAsArrayBuffer(file){file.arrayBuffer().then(value=>{this.result=value;this.onload();});}}
 class XHR{
  constructor(){this.upload={};requests++;}open(){}setRequestHeader(){}
  send(body){queueMicrotask(()=>{
   if(kind==='success'||kind==='committed'){current=meta;this.upload.onprogress({loaded:body.size,total:body.size,lengthComputable:true});this.upload.onload();}
   if(kind==='committed'||kind==='network'){this.onerror();return;}
   this.status=kind==='proxy'?413:200;this.responseText=kind==='proxy'?'<html>too large</html>':JSON.stringify({ok:true});this.onload();
  });}
 }
 const fetch=async path=>{
  if(path.endsWith('/preflight'))return{ok:kind!=='duplicate'&&kind!=='expired',status:kind==='expired'?401:kind==='duplicate'?400:200,text:async()=>JSON.stringify({error:kind==='expired'?'登录已过期':'构建已经发布，无需重复上传'})};
  if(path.endsWith('/current'))return{ok:true,status:200,text:async()=>JSON.stringify({release:current})};
  throw Error('Unexpected endpoint '+path);
 };
 const ctx=vm.createContext({document:{getElementById:node},Blob,FileReader:Reader,XMLHttpRequest:XHR,fetch,setInterval:()=>0,console,URL:{}});
 vm.runInContext(script,ctx);vm.runInContext("token='test-admin';refresh=async()=>{}",ctx);
 await node('publishUpdate').onsubmit({preventDefault(){},target:node('publishUpdate')});
 const text=node('publishState').textContent;
 if(kind==='committed')assert.match(text,/服务器已确认发布成功/);
 if(kind==='success')assert.match(text,/发布成功/);
 if(kind==='network')assert.match(text,/上传连接中断/);
 if(kind==='duplicate'){assert.match(text,/已经发布/);assert.equal(requests,0);}
 if(kind==='mismatch'){assert.match(text,/不配套/);assert.equal(requests,0);}
 if(kind==='expired'){assert.equal(node('login').hidden,false);assert.match(node('loginError').textContent,/登录已过期/);assert.equal(requests,0);}
 if(kind==='proxy')assert.match(text,/413/);
 assert.equal(node('publishButton').disabled,false);
}
(async()=>{for(const kind of ['success','committed','network','duplicate','mismatch','expired','proxy'])await check(kind);console.log('PASS: publish UI success reconciliation, genuine network error, duplicate build, mismatched file, expired session and proxy rejection');})().catch(e=>{console.error(e);process.exit(1);});

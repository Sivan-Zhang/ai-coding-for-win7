import {HttpError} from './storage.mjs';
export function thinkingParameters(model,override){
 const format=model.thinkingFormat||'none',enabled=override===undefined?model.thinkingEnabled===true:override;
 if(typeof enabled!=='boolean')throw new HttpError(400,'思考开关需为布尔值');
 if(format==='none')return {};
 if(format==='qwen')return {chat_template_kwargs:{enable_thinking:enabled}};
 if(format==='flat')return {enable_thinking:enabled};
 if(format==='deepseek')return {thinking:{type:enabled?'enabled':'disabled'}};
 if(format==='effort')return {reasoning_effort:enabled?'high':'none'};
 if(format!=='custom')throw new HttpError(400,'思考参数格式无效');
 const text=model.thinkingTemplate;if(typeof text!=='string'||text.length>4000||!text.includes('${enabled}'))throw new HttpError(400,'自定义思考JSON需含 ${enabled}，且不超过4000字符');
 let body;try{body=JSON.parse(text.replaceAll('${enabled}',String(enabled)));}catch{throw new HttpError(400,'自定义思考参数不是合法JSON');}
 if(!body||Array.isArray(body)||typeof body!=='object'||!Object.keys(body).length)throw new HttpError(400,'思考参数需为非空JSON对象');
 const allowed=['chat_template_kwargs','enable_thinking','thinking','reasoning_effort'];if(Object.keys(body).some(k=>!allowed.includes(k)))throw new HttpError(400,'自定义参数只允许思考相关字段，不能覆盖模型、消息、工具或权限');
 function validate(value,depth=0){if(depth>6)throw new HttpError(400,'思考JSON嵌套过深');if(value&&typeof value==='object')for(const [k,v] of Object.entries(value)){if(['__proto__','prototype','constructor'].includes(k))throw new HttpError(400,'思考JSON字段无效');validate(v,depth+1);}}
 validate(body);return body;
}
export function modelForTurn(model,override){thinkingParameters(model,override);return {...model,...(override!==undefined?{thinkingEnabled:override}:{})};}
export function thinkingFetch(model,original=globalThis.fetch){
 const params=thinkingParameters(model);if(!Object.keys(params).length)return original;
 const base=new URL(model.baseUrl.replace(/\/chat\/completions\/?$/,'').replace(/\/$/,'')+'/chat/completions');
 return async(input,init)=>{const request=new Request(input,init),url=new URL(request.url);if(request.method!=='POST'||url.origin!==base.origin||url.pathname!==base.pathname)return original(request);const body=await request.clone().json();return original(new Request(request,{body:JSON.stringify({...body,...params})}));};
}

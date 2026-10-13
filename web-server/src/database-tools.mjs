import {databaseCall,proposeSql} from './services.mjs';
import {validateJsonSchemaValue} from '@deepseek-ai/dsh-tools';
export function registerDatabaseTools(ctx,options) {
  if(!options.database)return;
  const {meta,config}=options.database;
  const definitions=[
    ['db_tables','按名称查找数据库表；返回分页元数据，不猜测表名，过长注释会截短。',{query:{type:'string'},offset:{type:'integer'}},[],async a=>{const all=(await databaseCall(meta,config,'tables')).tables.filter(t=>!a.query||(t.name+' '+(t.comment||'')).toLowerCase().includes(a.query.toLowerCase())),offset=Math.max(0,a.offset||0);return {tables:all.slice(offset,offset+80).map(t=>({...t,comment:t.comment?.slice(0,300)||null})),total:all.length,nextOffset:offset+80<all.length?offset+80:null};}],
    ['db_columns','分页读取选定表的字段、类型、长度、可空性和注释；nextOffset表示仍有字段，过长注释会截短。',{table:{type:'string'},offset:{type:'integer'}},['table'],async a=>{const all=(await databaseCall(meta,config,'columns',a)).columns,offset=Math.max(0,a.offset||0);return {columns:all.slice(offset,offset+100).map(t=>({...t,comment:t.comment?.slice(0,300)||null,default:t.default?.slice(0,300)||null})),total:all.length,nextOffset:offset+100<all.length?offset+100:null};}],
    ['db_query','执行单条只读SELECT/WITH，默认最多40行。大结果请用聚合或分页；返回并保存预览。',{sql:{type:'string'},limit:{type:'integer'}},['sql'],async a=>{const r=await databaseCall(meta,config,'query',{sql:a.sql,limit:Math.min(40,Math.max(1,a.limit||40))});const rows=[];let size=0;for(const row of r.rows){const text=JSON.stringify(row);if(size+text.length>16000)break;rows.push(row);size+=text.length;}return {...r,rows,truncated:rows.length<r.rows.length||r.hasMore};}],
    ['db_propose_sql','仅生成待确认数据/表结构修改SQL，绝不会立即执行；用户需在网页确认。',{sql:{type:'string'},reason:{type:'string'}},['sql','reason'],a=>proposeSql(meta,a.sql,a.reason)]
  ];
  for(const [name,description,properties,required,execute] of definitions){const parameters={type:'object',properties,required,additionalProperties:false};ctx.tools.register({name,description,parameters,output:{schema:{type:'object',additionalProperties:true},render:(_a,v)=>[{type:'text',text:JSON.stringify(v)}]},execute:args=>{const errors=validateJsonSchemaValue(parameters,args,'arguments');if(errors.length)throw new Error('数据库工具参数错误');return execute(args);}});}
}

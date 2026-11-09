// Classify known transport failures without leaking raw provider bodies or credentials.
export function explainFailure(value){
 const message=String(value||'任务未正常完成');
 if(/enable.auto.tool.choice|tool.choice.*requires|tool.call.parser/i.test(message))return '模型服务尚未正确启用自动工具调用或未配置匹配的解析器。简单连接测试成功不代表工具可用。请检查vLLM启动参数 --enable-auto-tool-choice 与 --tool-call-parser；不要通过关闭写入确认或隔离来规避。本次未完成，会话和暂存修改保留。';
 if(/terminated|premature close|ECONNRESET|socket|fetch failed|connection/i.test(message))return '模型连接或响应流中断。可能是模型服务、网络或代理关闭连接，不代表上下文一定超限。会话和暂存修改保留，可继续任务；反复出现时请管理员检查模型服务与代理超时。';
 if(/timeout|timed out|超时/i.test(message))return '模型响应等待超时。会话和暂存修改保留，可继续任务；请检查模型服务器负载和网络。';
 if(/context.*(limit|length|exceed)|maximum context|上下文.*超/i.test(message))return '模型报告上下文容量超限。请整理上下文或新建对话，保留必要文件引用后继续。';
 return message;
}

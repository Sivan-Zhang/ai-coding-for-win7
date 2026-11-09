package com.company.aicoding.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.*;
import java.nio.file.*;
import java.util.concurrent.TimeUnit;

/** Probe once per environment/minute, never interpret wheel metadata as availability. */
public final class PythonHealthCheck {
    private static String cachedKey="", cachedReport="";
    private static long cachedAt;
    private PythonHealthCheck(){}
    public static synchronized String report(boolean refresh){
        File python=PythonRuntime.executable();
        String key=python==null?"none":python.getAbsolutePath()+":"+python.lastModified();
        if(!refresh&&key.equals(cachedKey)&&System.currentTimeMillis()-cachedAt<60000)return cachedReport;
        String report=probe(python);cachedKey=key;cachedAt=System.currentTimeMillis();cachedReport=report;return report;
    }
    private static String probe(File python){
        StringBuilder report=new StringBuilder("Python 实际导入检查（本机只读检测，不安装依赖）：\n");
        report.append(nativePrerequisites());
        if(python==null||!python.isFile())return report.append("未找到解释器。使用 Java 办公工具或在设置中选择解释器。\n").toString();
        Path script=null,output=null;Process process=null;
        try{
            script=Files.createTempFile("codewise-python-check-",".py");output=Files.createTempFile("codewise-python-check-",".txt");
            try(InputStream in=PythonHealthCheck.class.getResourceAsStream("/python-healthcheck.py")){
                if(in==null)throw new IOException("自检脚本缺失");Files.copy(in,script,StandardCopyOption.REPLACE_EXISTING);
            }
            ProcessBuilder builder=new ProcessBuilder(python.getAbsolutePath(),script.toString(),"--quick").redirectErrorStream(true).redirectOutput(output.toFile());
            PythonRuntime.apply(builder);builder.environment().put("PYTHONIOENCODING","utf-8");process=builder.start();
            if(!process.waitFor(30,TimeUnit.SECONDS)){process.destroyForcibly();return report.append("导入检查超时；不要重复尝试安装或读取库目录，请使用 Java 办公工具。\n").toString();}
            byte[] bytes=Files.readAllBytes(output);String text=new String(bytes,java.nio.charset.StandardCharsets.UTF_8);
            int start=text.indexOf("{\"executable\"");
            if(start<0)throw new IOException("Python退出码 "+process.exitValue()+"；"+text.substring(0,Math.min(2000,text.length())));
            JsonNode data=new ObjectMapper().readTree(text.substring(start));
            report.append("解释器：").append(data.path("executable").asText()).append("；位数：").append(data.path("bits").asInt()).append('\n');
            data.path("modules").fields().forEachRemaining(entry->{JsonNode item=entry.getValue();report.append(entry.getKey()).append(item.path("ok").asBoolean()?"：可导入（"+item.path("file").asText()+"）":"：不可用，"+item.path("error").asText()).append('\n');if(!item.path("ok").asBoolean())report.append(item.path("traceback").asText()).append('\n');});
            report.append("原生文件清单：").append(data.path("native_files").toString()).append('\n');
            report.append("失败组件不能当成可用工具；优先使用 Java officeRead/officeWrite。不要反复导入、全盘搜索 DLL 或擅自修改系统；文档任务不等于修复运行环境。详细检测入口：设置→高级设置→Python 环境→检测环境。\n");
        }catch(Exception error){if(error instanceof InterruptedException)Thread.currentThread().interrupt();report.append("解释器无法完成检测：").append(error.getMessage()).append("。不是已安装系统 Python 的要求；请核实 Win7 SP1、DLL加载接口及 UCRT。使用 Java 办公工具继续。\n");}
        finally{if(process!=null&&process.isAlive())process.destroyForcibly();try{if(script!=null)Files.deleteIfExists(script);if(output!=null)Files.deleteIfExists(output);}catch(IOException ignored){}}
        return report.toString();
    }
    static String nativePrerequisites(){
        if(!System.getProperty("os.name","").toLowerCase(java.util.Locale.ROOT).contains("windows"))return "";
        StringBuilder result=new StringBuilder();
        try{
            com.sun.jna.NativeLibrary kernel=com.sun.jna.NativeLibrary.getInstance("kernel32");
            for(String name:new String[]{"AddDllDirectory","RemoveDllDirectory","SetDefaultDllDirectories"}){
                try{kernel.getFunction(name);result.append(name).append("：可用\n");}
                catch(UnsatisfiedLinkError error){result.append(name).append("：缺失；Win7 需要 KB2533623 或替代更新 KB3063858（由管理员核实安装）。\n");}
            }
        }catch(Throwable error){result.append("无法检测 Windows DLL 加载接口：").append(error.getMessage()).append('\n');}
        String windows=System.getenv("SystemRoot");
        if(windows!=null&&!new File(windows,"System32/ucrtbase.dll").isFile())result.append("系统未发现 ucrtbase.dll：核实 KB2999226 / UCRT；这可能导致 Python 或 .pyd 无法加载，不能凭此断定唯一根因。\n");
        return result.toString();
    }
}

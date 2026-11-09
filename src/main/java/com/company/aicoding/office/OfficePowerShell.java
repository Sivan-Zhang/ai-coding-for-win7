package com.company.aicoding.office;

import java.io.File;
import java.util.Locale;

/** Optional 32-bit automation host; Office COM remains out of the Java process. */
public final class OfficePowerShell {
    private OfficePowerShell(){}
    public static File resolve(boolean compatibility){
        String windows=System.getenv("WINDIR");if(windows==null)windows=System.getenv("SystemRoot");
        if(windows==null)return new File("powershell.exe");
        File x86=new File(windows,"SysWOW64/WindowsPowerShell/v1.0/powershell.exe");
        if(compatibility&&x86.isFile())return x86;
        return new File(windows,"System32/WindowsPowerShell/v1.0/powershell.exe");
    }
    public static boolean preferCompatibility(){return System.getProperty("os.name","").toLowerCase(Locale.ROOT).contains("windows 7");}
    public static String explain(String error){
        String code=error.toLowerCase(Locale.ROOT);
        if(code.contains("80040154")||code.contains("class not registered"))return "Office COM 未注册或对应注册视图不可用。可试 Office 2010 兼容模式；请管理员检查 Office 安装/修复。";
        if(code.contains("80070005")||code.contains("access is denied")||code.contains("拒绝访问"))return "访问被拒绝。核实程序与 Office 的运行权限及单位策略；不要通过关闭安全策略绕过。";
        if(code.contains("80080005"))return "Office 自动化服务无法启动。请先手动打开 Office，完成激活/首次启动并关闭，再重试；也可能受策略限制。";
        if(code.contains("80029c4a"))return "Office 类型库加载失败，需检查安装/注册完整性；可试兼容模式并交管理员核实。";
        if(code.contains("adapter closed"))return "适配器提前退出：检查报告里的 PowerShell/.NET 初始化和 process 日志。";
        return "请按日志区分 COM 创建、文档打开和窗口嵌入阶段；可试兼容模式或外部打开。";
    }
}

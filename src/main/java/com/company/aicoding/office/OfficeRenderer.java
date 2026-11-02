package com.company.aicoding.office;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Optional local renderer; Java previews work without an installed Office suite. */
public final class OfficeRenderer {
    private static final File SETTINGS=new File(System.getProperty("user.home"),".ai-coding-client/renderer.properties");
    public static String configuredPath(){try(InputStream in=new FileInputStream(SETTINGS)){Properties p=new Properties();p.load(in);return p.getProperty("libreoffice","");}catch(IOException ignored){return "";}}
    public static void configure(String path)throws IOException{if(!path.isEmpty()&&!new File(path).isFile())throw new IOException("可执行文件不存在");Files.createDirectories(SETTINGS.toPath().getParent());Properties p=new Properties();p.setProperty("libreoffice",path);try(OutputStream out=new FileOutputStream(SETTINGS)){p.store(out,"Document renderer");}}
    public static File discover(){
        String custom=System.getProperty("codewise.libreoffice",System.getenv("CODEWISE_LIBREOFFICE"));
        if(custom!=null&&new File(custom).isFile())return new File(custom);
        custom=configuredPath();if(!custom.isEmpty()&&new File(custom).isFile())return new File(custom);
        try{File app=new File(OfficeRenderer.class.getProtectionDomain().getCodeSource().getLocation().toURI());File base=app.isDirectory()?app:app.getParentFile();String home=System.getProperty("codewise.pluginHome",System.getenv("CODEWISE_PLUGIN_HOME"));File plugin=findPlugin(home==null?null:new File(home));if(plugin!=null)return plugin;for(File folder:new File[]{base,new File(System.getProperty("user.dir"))}){plugin=findPlugin(folder);if(plugin!=null)return plugin;}}catch(Exception ignored){}
        for(String variable:new String[]{"ProgramFiles","ProgramFiles(x86)"}){String root=System.getenv(variable);if(root!=null)for(String exe:new String[]{"soffice.com","soffice.exe"}){File f=new File(root,"LibreOffice/program/"+exe);if(f.isFile())return f;}}
        String path=System.getenv("PATH");if(path!=null)for(String folder:path.split(java.util.regex.Pattern.quote(File.pathSeparator)))for(String exe:new String[]{"soffice.com","soffice.exe","libreoffice","soffice"}){File f=new File(folder.replace("\"",""),exe);if(f.isFile())return f;}
        return null;
    }
    static File findPlugin(File home){if(home==null)return null;for(String exe:new String[]{"soffice.com","soffice.exe"}){File candidate=new File(home,"tools/libreoffice/program/"+exe);if(candidate.isFile())return candidate;}return null;}
    public static String render(File root,File file)throws IOException{
        if(!file.isFile())throw new IOException("待转换文件不存在");
        File engine=discover();if(engine==null)return "未检测到排版预览插件，当前可使用基础内容预览。请将可选插件的tools文件夹放到EXE/JAR旁，或在选项→预览引擎设置中选择已安装的LibreOffice。";
        Path cache=root.getCanonicalFile().toPath().resolve(".codewise-office-preview");if(Files.isSymbolicLink(cache))throw new IOException("预览目录异常");Files.createDirectories(cache);
        String key=OfficeEditSession.hash(file).substring(0,24)+"-"+Integer.toHexString(file.getCanonicalPath().hashCode())+"-"+Integer.toHexString(engine.getCanonicalPath().hashCode())+"-"+engine.lastModified();Path saved=cache.resolve("pdf-cache-"+key);if(Files.isSymbolicLink(saved))throw new IOException("预览缓存异常");Files.createDirectories(saved);String sourceName=file.getName();File cached=saved.resolve(sourceName.substring(0,sourceName.lastIndexOf('.'))+".pdf").toFile();if(cached.isFile()&&cached.length()>100)return "PDF预览已生成："+root.getCanonicalFile().toPath().relativize(cached.toPath());
        Path job=Files.createTempDirectory(cache,"render-");Path log=job.resolve("render.log");
        Process process=new ProcessBuilder(engine.getAbsolutePath(),"-env:UserInstallation="+job.resolve("profile").toUri(),"--headless","--convert-to","pdf","--outdir",job.toString(),file.getCanonicalPath()).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try{if(!process.waitFor(90,TimeUnit.SECONDS)){process.destroyForcibly();throw new IOException("文档渲染超过90秒，请使用基础预览或外部打开");}}catch(InterruptedException e){process.destroyForcibly();Thread.currentThread().interrupt();throw new IOException("渲染已中断",e);}
        String name=file.getName();File pdf=job.resolve(name.substring(0,name.lastIndexOf('.'))+".pdf").toFile();
        if(process.exitValue()!=0||!pdf.isFile()||pdf.length()==0)throw new IOException("LibreOffice未生成有效PDF，渲染日志："+root.toPath().relativize(log));
        Files.copy(pdf.toPath(),cached.toPath(),StandardCopyOption.REPLACE_EXISTING);
        return "PDF预览已生成："+root.getCanonicalFile().toPath().relativize(cached.toPath());
    }
}

package com.company.aicoding.agent;

import java.io.*;
import java.util.*;

/** Application-private interpreter. Never changes the machine environment. */
public final class PythonRuntime {
    private PythonRuntime() {}
    public static File preferencesFile(){return new File(System.getProperty("user.home"),".ai-coding-client/python.properties");}
    public static String configured(){Properties p=new Properties();try(InputStream in=new FileInputStream(preferencesFile())){p.load(in);}catch(IOException ignored){}return p.getProperty("executable","");}
    public static void configure(String path)throws IOException {Properties p=new Properties();p.setProperty("executable",path.trim());File f=preferencesFile();f.getParentFile().mkdirs();try(OutputStream out=new FileOutputStream(f)){p.store(out,"Private Python selection");}}
    public static File executable(){
        String custom=configured();if(!custom.isEmpty())return new File(custom);
        List<File> roots=new ArrayList<File>();
        String home=System.getenv("CODEWISE_PLUGIN_HOME");if(home!=null)roots.add(new File(home));
        try{File jar=new File(PythonRuntime.class.getProtectionDomain().getCodeSource().getLocation().toURI());roots.add(jar.isDirectory()?jar:jar.getParentFile());}catch(Exception ignored){}
        roots.add(new File(System.getProperty("user.dir")));roots.add(new File("portable-payload"));
        for(File root:roots){File f=new File(root,"tools/python/python.exe");if(f.isFile())return f.getAbsoluteFile();}String plugin=com.company.aicoding.market.PluginManager.installedPath("python");return plugin.isEmpty()?null:new File(plugin);
    }
    public static void apply(ProcessBuilder builder){
        File py=executable();if(py==null||!py.isFile())return;
        Map<String,String> env=builder.environment();String key="PATH";for(String k:env.keySet())if(k.equalsIgnoreCase("PATH")){key=k;break;}
        env.put(key,py.getParent()+File.pathSeparator+env.getOrDefault(key,""));
        env.put("CODEWISE_PYTHON",py.getAbsolutePath());
        if(configured().isEmpty()){
            env.remove("PYTHONHOME");env.remove("PYTHONPATH");env.put("PYTHONNOUSERSITE","1");
            env.put("PIP_TARGET",new File(System.getProperty("user.home"),".ai-coding-client/python/cp38-win_amd64/site-packages").getAbsolutePath());
        }
    }
    public static String describe(){File f=executable();return "Python="+(f==null?"未找到自带解释器":f.getAbsolutePath())+"\n默认使用独立办公环境；命令遵循授权。随包包含办公库文件，但安装信息不等于能导入，必须以实际导入检测为准。已有解释器的库由其自身环境决定。扩展库入口：设置→高级设置→Python 环境。";}
}

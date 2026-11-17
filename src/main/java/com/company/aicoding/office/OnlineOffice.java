package com.company.aicoding.office;

import com.fasterxml.jackson.databind.*;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;

/** Authenticated local-file sessions. The server never receives a client filesystem path. */
public final class OnlineOffice {
    public static final String DEFAULT_SERVER="http://20.14.2.81:12581";
    private static final ObjectMapper JSON=new ObjectMapper();
    private static final Map<String,Long> RETRY_AFTER=new java.util.concurrent.ConcurrentHashMap<String,Long>();
    public static Path settings(){return Paths.get(System.getProperty("user.home"),".ai-coding-client","online-office.properties");}
    public static Properties config(){Properties p=new Properties();p.setProperty("server",DEFAULT_SERVER);try(InputStream in=Files.newInputStream(settings())){p.load(in);}catch(IOException ignored){}if(p.getProperty("server","").trim().isEmpty())p.setProperty("server",DEFAULT_SERVER);if(!"2".equals(p.getProperty("preferenceVersion")))p.setProperty("enabled","true");return p;}
    public static boolean enabled(){return Boolean.parseBoolean(config().getProperty("enabled","true"));}
    private static void save(Properties p)throws IOException{p.setProperty("preferenceVersion","2");Files.createDirectories(settings().getParent());try(OutputStream out=Files.newOutputStream(settings())){p.store(out,"CodeWise ONLYOFFICE gateway");}}
    public static void configureBrowser(String path)throws IOException{
        path=path.trim();if(!path.isEmpty()){File browser=new File(path);if(!browser.isFile()||!browser.getName().toLowerCase(Locale.ROOT).endsWith(".exe")||browser.getName().equalsIgnoreCase("iexplore.exe")||browser.getName().equalsIgnoreCase("MicrosoftEdge.exe"))throw new IOException("请选择奇安信、Chrome、Edge或Firefox浏览器的EXE，不能选择IE");}
        Properties p=config();p.setProperty("browserPath",path);save(p);
    }
    public static void configure(String url,String token,boolean enabled)throws IOException{
        URI parsed=URI.create(url.trim());if(!Arrays.asList("http","https").contains(parsed.getScheme())||parsed.getHost()==null||parsed.getUserInfo()!=null)throw new IOException("请输入有效的HTTP服务地址");
        Properties p=config();p.setProperty("server",url.trim().replaceAll("/+$",""));p.setProperty("token",token.trim());p.setProperty("enabled",String.valueOf(enabled));save(p);RETRY_AFTER.clear();
    }
    public static final class Session {
        public final File file;public final String id,url;private final String server,token;private String revision;private volatile int version;private final java.util.concurrent.locks.ReentrantLock syncLock=new java.util.concurrent.locks.ReentrantLock();
        private Session(File f,JsonNode n,String server,String token,String revision){file=f;id=n.path("id").asText();url=n.path("editorUrl").asText();this.server=server;this.token=token;this.revision=revision;}
        public String flush()throws IOException{
            long deadline=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(15);
            checkInterrupted();JsonNode saved=JSON.readTree(request(server+"/api/sessions/"+id+"/save",token,new byte[0],"",5000));int error=saved.path("error").asInt(-1),before=saved.path("version").asInt();
            if(error!=0&&error!=4)throw new IOException("在线保存失败，代码 "+error);
            do{checkInterrupted();int remaining=(int)java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(deadline-System.nanoTime());if(remaining<=0)break;String result=synchronize(Math.min(5000,remaining));if(error==4||version>before)return result;try{Thread.sleep(Math.min(350,remaining));}catch(InterruptedException ex){Thread.currentThread().interrupt();throw new IOException("保存等待已取消",ex);}}while(System.nanoTime()<deadline);
            throw new IOException("15秒内未收到服务端保存确认，编辑窗口已保留，可稍后重试或在编辑器另存下载");
        }
        private static void checkInterrupted()throws IOException{if(Thread.currentThread().isInterrupted())throw new IOException("保存已取消");}
        public String synchronize()throws IOException{return synchronize(15000);}
        private String synchronize(int timeout)throws IOException{
            long deadline=System.nanoTime()+java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(timeout);boolean locked=false;
            try{locked=syncLock.tryLock(timeout,java.util.concurrent.TimeUnit.MILLISECONDS);if(!locked)throw new IOException("正在同步，请稍后重试");checkInterrupted();return synchronizeLocked(deadline);}catch(InterruptedException ex){Thread.currentThread().interrupt();throw new IOException("同步已取消",ex);}finally{if(locked)syncLock.unlock();}
        }
        private int remaining(long deadline)throws IOException{checkInterrupted();long ms=java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(deadline-System.nanoTime());if(ms<1)throw new IOException("在线同步超时");return (int)Math.min(15000,ms);}
        private String synchronizeLocked(long deadline)throws IOException{
            int next=JSON.readTree(request(server+"/api/sessions/"+id,token,null,null,remaining(deadline))).path("version").asInt();if(next<=version)return null;
            byte[] data=request(server+"/api/sessions/"+id+"/download",token,null,null,remaining(deadline));
            if(data.length<4||data[0]!='P'||data[1]!='K')throw new IOException("服务端返回的文档无效");
            remaining(deadline);Path target=file.toPath();boolean conflict=!Files.isRegularFile(target)||!revision.equals(OfficeEditSession.hash(file));
            if(conflict)target=target.resolveSibling(file.getName()+".online-"+System.currentTimeMillis()+"."+file.getName().replaceAll("^.*\\.",""));
            Path temp=Files.createTempFile(target.toAbsolutePath().getParent(),".office-save-",".tmp");
            try{Files.write(temp,data);remaining(deadline);if(!conflict){OfficeSafety.backup(file);}try{Files.move(temp,target,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(temp,target,StandardCopyOption.REPLACE_EXISTING);}}finally{Files.deleteIfExists(temp);}
            version=next;if(!conflict)revision=OfficeEditSession.hash(file);return conflict?"本地文件已变化，在线修改已另存："+target:"已保存到本地 · "+file.getName();
        }
    }
    public static Session open(File file)throws IOException{
        if(!file.isFile()||file.length()>100L*1024*1024)throw new IOException("文档不存在或超过100MB");
        Properties p=config();String server=p.getProperty("server",""),token=p.getProperty("token","");if(server.isEmpty())throw new IOException("请先配置在线文档服务地址");
        Long retry=RETRY_AFTER.get(server);if(retry!=null&&retry>System.currentTimeMillis())throw new IOException("在线服务暂不可用，本次使用内置预览；稍后打开文档将重试");
        try{checkEndpoint(server+"/health");}catch(IOException e){RETRY_AFTER.put(server,System.currentTimeMillis()+15000);throw new IOException("无法连接在线文档网关："+e.getMessage(),e);}
        String hash=OfficeEditSession.hash(file);byte[] data=Files.readAllBytes(file.toPath());if(!hash.equals(OfficeEditSession.hash(file)))throw new IOException("文件正在被修改，请重试");
        JsonNode result=JSON.readTree(request(server+"/api/sessions",token,data,URLEncoder.encode(file.getName(),"UTF-8").replace("+","%20")));
        if(!result.path("id").asText().matches("[a-f0-9-]{36}")||!result.path("editorUrl").asText().startsWith(server+"/editor/"))throw new IOException("服务端返回的编辑地址无效");
        Session session=new Session(file,result,server,token,hash);
        try{
            String page=new String(request(session.url,"",null,null),"UTF-8");
            org.jsoup.nodes.Element api=org.jsoup.Jsoup.parse(page).select("script[src]").stream().filter(e->e.attr("src").contains("/web-apps/apps/api/documents/api.js")).findFirst().orElse(null);
            if(api==null)throw new IOException("在线编辑入口未返回文档引擎地址");checkEndpoint(api.attr("src"));
        }catch(IOException e){RETRY_AFTER.put(server,System.currentTimeMillis()+15000);throw new IOException("在线文档引擎不可用："+e.getMessage(),e);}
        return session;
    }
    private static void checkEndpoint(String url)throws IOException{
        URL target=new URL(url);if(!Arrays.asList("http","https").contains(target.getProtocol()))throw new IOException("不支持的服务地址");
        HttpURLConnection c=(HttpURLConnection)target.openConnection();c.setConnectTimeout(1500);c.setReadTimeout(2500);c.setInstanceFollowRedirects(false);
        try{int code=c.getResponseCode();if(code<200||code>=300)throw new IOException("HTTP "+code);}finally{c.disconnect();}
    }
    public static String render(File root,File file)throws IOException{
        Session s=open(file);byte[] data=request(s.server+"/api/sessions/"+s.id+"/pdf",s.token,null,null);
        if(data.length<5||!new String(data,0,5,"US-ASCII").equals("%PDF-"))throw new IOException("在线引擎未返回有效PDF");
        Path folder=root.toPath().resolve(".codewise-office-preview");if(Files.isSymbolicLink(folder))throw new IOException("预览缓存异常");Files.createDirectories(folder);
        Path output=Files.createTempFile(folder,"online-render-",".pdf");Files.write(output,data);return "PDF预览已生成："+root.toPath().relativize(output);
    }
    private static final java.util.concurrent.ScheduledExecutorService DEADLINES=java.util.concurrent.Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"office-network-deadline");t.setDaemon(true);return t;});
    private static byte[] request(String url,String token,byte[] data,String name)throws IOException{return request(url,token,data,name,30000);}
    private static byte[] request(String url,String token,byte[] data,String name,int timeout)throws IOException{
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();c.setConnectTimeout(Math.min(2500,timeout));c.setReadTimeout(Math.min(30000,timeout));c.setInstanceFollowRedirects(false);if(token!=null&&!token.trim().isEmpty())c.setRequestProperty("Authorization","Bearer "+token);
        java.util.concurrent.ScheduledFuture<?> stop=DEADLINES.schedule(c::disconnect,timeout,java.util.concurrent.TimeUnit.MILLISECONDS);
        try{if(data!=null){c.setRequestMethod("POST");c.setDoOutput(true);c.setFixedLengthStreamingMode(data.length);c.setRequestProperty("Content-Type","application/octet-stream");c.setRequestProperty("X-Filename",name);try(OutputStream out=c.getOutputStream()){out.write(data);}}
            if(c.getResponseCode()/100!=2)throw new IOException("在线文档服务返回 HTTP "+c.getResponseCode());
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>100L*1024*1024)throw new IOException("服务端文件超过100MB");out.write(b,0,n);}return out.toByteArray();}
        }finally{stop.cancel(false);c.disconnect();}
    }
}

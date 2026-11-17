package com.company.aicoding.account;

import com.fasterxml.jackson.databind.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.*;

/** Allowlisted telemetry only. Input text, file paths, SQL, model URLs and keys never enter this API. */
public final class UsageTracker {
    private static volatile UsageTracker active;
    private static volatile String workspace="other";
    public static synchronized void setWorkspace(String value){
        String next="workspace".equals(value)?"coding":"database".equals(value)?"database":"office".equals(value)?"office":"other";
        if(next.equals(workspace))return;
        if(active!=null)active.sample();
        workspace=next;
    }
    private final ScheduledExecutorService worker=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"usage-sync");t.setDaemon(true);return t;});
    private final ObjectMapper json=new ObjectMapper();
    private final File queueFile=new File(new File(System.getProperty("user.home"),".ai-coding-client"),"usage/pending.json");
    private final List<Map<String,Object>> queue=new ArrayList<>();
    private final Map<String,String> guestKeys=new HashMap<>();
    private volatile AccountClient.Session session;
    private volatile long lastInteraction=System.currentTimeMillis();
    private volatile String state="尚未同步";
    private volatile long lastTick=System.nanoTime();
    private UsageTracker(){
        try{Toolkit.getDefaultToolkit().addAWTEventListener(e->{if(e instanceof InputEvent)lastInteraction=System.currentTimeMillis();},AWTEvent.KEY_EVENT_MASK|AWTEvent.MOUSE_EVENT_MASK|AWTEvent.MOUSE_WHEEL_EVENT_MASK);}catch(Exception ignored){}
        worker.execute(()->{try{if(queueFile.isFile())queue.addAll(json.readValue(queueFile,new com.fasterxml.jackson.core.type.TypeReference<List<Map<String,Object>>>(){}));}catch(Exception e){state="统计缓存损坏，已保留原文件，请联系管理员";try{Files.move(queueFile.toPath(),queueFile.toPath().resolveSibling("pending-corrupt-"+System.currentTimeMillis()+".json"));}catch(IOException ignored){}}});
        worker.scheduleWithFixedDelay(this::tick,15,15,TimeUnit.SECONDS);
    }
    public static synchronized void use(AccountClient.Session session){if(active==null)active=new UsageTracker();else active.sample();active.lastTick=System.nanoTime();active.session=session;active.recordEvent(session,"session_start",0);active.worker.execute(active::flush);}
    public static AccountClient.Session session(){return active==null?null:active.session;}
    public static String state(){return active==null?"未启用统计":active.state;}
    public static void record(String event){UsageTracker t=active;if(t!=null&&UsageServer.EVENTS.contains(event))t.recordEvent(t.session,event,0);}
    public static void audit(String event){
        String kind=null;
        switch(event){case "project_selected":case "project_opened":kind="project_open";break;case "database_operation_start":kind="database_request";break;
            case "database_query_success":kind="database_success";break;case "database_query_failed":kind="database_failed";break;
            case "changes_applied":case "change_applied":kind="file_apply";break;case "file_saved":kind="file_save";break;case "file_editor_opened":kind="file_open";break;
            default:break;}
        if(kind!=null)record(kind);
    }
    private void tick(){
        try {
            synchronized(UsageTracker.class){sample();}
            flush();
        }catch(Exception e){state="后台暂不可用，统计已缓存在本地";}
    }
    private void sample(){
        long now=System.nanoTime();int elapsed=(int)Math.min(15,Math.max(0,TimeUnit.NANOSECONDS.toSeconds(now-lastTick)));lastTick=now;
        boolean focused=false;for(Frame f:Frame.getFrames())if(f.isActive()){focused=true;break;}
        int seconds=focused&&System.currentTimeMillis()-lastInteraction<120000?elapsed:0;
        if(seconds>0)recordEvent(session,"heartbeat",seconds);
    }
    private void recordEvent(AccountClient.Session identity,String event,int seconds){
        if(identity==null||identity.server.isEmpty())return;
        final String mode=workspace;final long time=System.currentTimeMillis();
        worker.execute(()->{try{enqueue(identity,event,seconds,mode,time);}catch(Exception e){state="无法写入统计缓存，请检查磁盘权限/空间";}});
    }
    private void enqueue(AccountClient.Session identity,String kind,int seconds,String mode,long time)throws IOException {
        if(identity==null||identity.server.isEmpty())return;
        Map<String,Object> e=new LinkedHashMap<>();e.put("id",UUID.randomUUID().toString());e.put("kind",kind);e.put("time",time);e.put("seconds",seconds);e.put("workspace","office".equals(mode)?"other":mode);if("office".equals(mode))e.put("assistantMode","office");
        Map<String,Object> item=new LinkedHashMap<>();item.put("server",identity.server);item.put("guestId",identity.guestId);item.put("userId",identity.userId);item.put("ingest",identity.ingestToken);item.put("event",e);
        if(queue.size()>=200000){state="统计缓存已满，暂停新增统计；不影响本地工作";return;}
        queue.add(item);save();
    }
    private void save()throws IOException{
        Files.createDirectories(queueFile.getParentFile().toPath());Path temp=queueFile.toPath().resolveSibling("pending.tmp");json.writeValue(temp.toFile(),queue);
        try{Files.move(temp,queueFile.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException e){Files.move(temp,queueFile.toPath(),StandardCopyOption.REPLACE_EXISTING);}
    }
    private void flush(){
        if(queue.isEmpty()){state="统计已同步";return;}
        // Each batch retains the original identity and destination across account/server changes.
        String failureReason="";Set<String> attempted=new HashSet<>();
        for(int attempt=0;attempt<10&&!queue.isEmpty();attempt++){
            Map<String,Object> first=null;
            for(Map<String,Object> candidate:queue)if(attempted.add(candidate.get("server")+"|"+candidate.get("guestId")+"|"+candidate.get("ingest"))){first=candidate;break;}
            if(first==null)break;
            String server=String.valueOf(first.get("server")), guest=String.valueOf(first.get("guestId")), token=String.valueOf(first.get("ingest"));
            try {
                if(token.isEmpty()){
                    String key=server+"|"+guest;token=guestKeys.getOrDefault(key,"");
                    if(token.isEmpty()){Map<String,String> body=Collections.singletonMap("guestId",guest);token=AccountClient.post(server,"/api/guest","",body).path("ingestToken").asText();guestKeys.put(key,token);}
                }
                AccountClient.Session current=session;
                if(current!=null&&!current.guest&&server.equals(current.server)&&current.userId.equals(first.get("userId")))token=current.ingestToken;
                List<Map<String,Object>> batch=new ArrayList<>();List<Object> events=new ArrayList<>();
                for(Map<String,Object> item:queue){if(batch.size()>=100)break;if(server.equals(item.get("server"))&&guest.equals(item.get("guestId"))&&Objects.equals(first.get("ingest"),item.get("ingest"))){batch.add(item);events.add(item.get("event"));}}
                AccountClient.post(server,"/api/events",token,Collections.singletonMap("events",events));
                queue.removeAll(batch);save();state="统计已同步";
            }catch(Exception e){String message=String.valueOf(e.getMessage());failureReason=e instanceof java.net.SocketTimeoutException?"连接超时":e instanceof java.net.ConnectException||e instanceof java.net.UnknownHostException?"无法连接账号后台":message.contains("401")||message.contains("403")?"统计凭证失效或无权访问":message.contains("400")?"后台拒收部分历史记录":"后台暂不可用或拒绝接收";state="统计未同步："+failureReason+"；缓存保留";}
        }
        if(!queue.isEmpty())state="使用统计待同步 "+queue.size()+" 条"+(failureReason.isEmpty()?"（正在分批补传）":"（"+failureReason+"）")+"；不影响对话和本地文件";
    }
}

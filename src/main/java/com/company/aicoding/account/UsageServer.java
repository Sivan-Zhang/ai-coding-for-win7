package com.company.aicoding.account;

import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.sql.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;

/** Standalone Linux-capable account/usage service. Never receives project content. */
public final class UsageServer implements AutoCloseable {
    private final ObjectMapper json = new ObjectMapper();
    private final com.company.aicoding.update.UpdateRepository updates=new com.company.aicoding.update.UpdateRepository(java.nio.file.Paths.get(System.getenv().getOrDefault("CODEWISE_UPDATE_DIR","./updates")));
    private final com.company.aicoding.market.PluginRepository plugins=new com.company.aicoding.market.PluginRepository(java.nio.file.Paths.get(System.getenv().getOrDefault("CODEWISE_PLUGIN_DIR",System.getenv().getOrDefault("CODEWISE_DATA","./usage-data")+"/plugins")));
    private final String jdbc;
    private final Connection keeper;
    private final HttpServer http;
    private final ExecutorService pool = new ThreadPoolExecutor(2,8,30,TimeUnit.SECONDS,new ArrayBlockingQueue<Runnable>(64));
    private final Map<String,long[]> attempts = new ConcurrentHashMap<>();
    public static final Set<String> EVENTS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "session_start","heartbeat","coding_request","database_request","model_request","model_success","model_failed",
            "file_apply","file_save","file_open","database_success","database_failed","database_export","project_open","mode_coding","mode_database")));
    public UsageServer(String jdbc, String bind, int port, String adminPassword) throws Exception {
        this.jdbc=jdbc;
        try(Connection c=connection(); Statement s=c.createStatement()) {
            s.execute("CREATE TABLE IF NOT EXISTS cw_users(id VARCHAR(80) PRIMARY KEY, username VARCHAR(64) UNIQUE, display_name VARCHAR(80), password_hash VARCHAR(300), admin BOOLEAN, enabled BOOLEAN, guest BOOLEAN)");
            s.execute("ALTER TABLE cw_users ADD COLUMN IF NOT EXISTS department VARCHAR(80)");
            s.execute("CREATE TABLE IF NOT EXISTS cw_sessions(token_hash VARCHAR(64) PRIMARY KEY, user_id VARCHAR(80), expires BIGINT)");
            s.execute("CREATE TABLE IF NOT EXISTS cw_ingest(token_hash VARCHAR(64) PRIMARY KEY, user_id VARCHAR(80), expires BIGINT)");
            s.execute("CREATE TABLE IF NOT EXISTS cw_events(event_id VARCHAR(40) PRIMARY KEY, user_id VARCHAR(80), kind VARCHAR(40), happened BIGINT, seconds INT, received BIGINT)");
            s.execute("ALTER TABLE cw_events ADD COLUMN IF NOT EXISTS workspace VARCHAR(16) DEFAULT 'other'");
            s.execute("CREATE TABLE IF NOT EXISTS cw_password_requests(id VARCHAR(40) PRIMARY KEY, user_id VARCHAR(80), new_hash VARCHAR(300), base_hash VARCHAR(300), status VARCHAR(20), created BIGINT, reviewed BIGINT, reviewer VARCHAR(80))");
            s.execute("CREATE INDEX IF NOT EXISTS cw_password_user ON cw_password_requests(user_id,status)");
            s.execute("CREATE INDEX IF NOT EXISTS cw_event_user_time ON cw_events(user_id,happened)");
            for (String table : Arrays.asList("cw_sessions", "cw_ingest"))
                s.executeUpdate("DELETE FROM " + table + " WHERE user_id IN (SELECT id FROM cw_users WHERE admin=FALSE AND guest=FALSE AND password_hash IS NULL)");
            try(ResultSet rs=s.executeQuery("SELECT COUNT(*) FROM cw_users WHERE admin=TRUE")) {
                rs.next(); if(rs.getInt(1)==0) {
                    if(adminPassword!=null&&adminPassword.startsWith("REPLACE_"))throw new Failure(400,"请先修改初始管理员密码，不能使用配置模板中的占位值");
                    createUser("admin","管理员",adminPassword,true);
                }
            }
        }
        keeper=connection();
        http=HttpServer.create(new InetSocketAddress(bind,port),64); http.setExecutor(pool);
        http.createContext("/",this::handle);
    }
    private Connection connection() throws SQLException { return DriverManager.getConnection(jdbc,"sa",""); }
    public void start(){http.start();}
    public int port(){return http.getAddress().getPort();}
    public void close(){http.stop(0);pool.shutdownNow();try{keeper.close();}catch(SQLException ignored){}}
    public static void main(String[] args) throws Exception {
        String data=System.getenv().getOrDefault("CODEWISE_DATA","./usage-data");
        File directory=new File(data).getCanonicalFile(); if(!directory.isDirectory()&&!directory.mkdirs())throw new IOException("Cannot create data directory");
        UsageServer server=new UsageServer("jdbc:h2:file:"+new File(directory,"accounts").getPath(),
                System.getenv().getOrDefault("CODEWISE_BIND","127.0.0.1"),
                Integer.parseInt(System.getenv().getOrDefault("CODEWISE_PORT","12138")),System.getenv("CODEWISE_ADMIN_PASSWORD"));
        Runtime.getRuntime().addShutdownHook(new Thread(server::close));server.start();
        System.out.println("CodeWise account service listening on port "+server.port());
    }
    private void handle(HttpExchange ex) throws IOException {
        ex.getResponseHeaders().set("Cache-Control","no-store");
        ex.getResponseHeaders().set("X-Content-Type-Options","nosniff");
        ex.getResponseHeaders().set("X-Frame-Options","DENY");
        ex.getResponseHeaders().set("Content-Security-Policy","default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; frame-ancestors 'none'");
        try {
            String path=ex.getRequestURI().getPath(), method=ex.getRequestMethod();
            if("/".equals(path)&&"GET".equals(method)) {
                try(InputStream in=UsageServer.class.getResourceAsStream("/account-admin.html")) {
                    if(in==null)throw new Failure(404,"管理页面缺失");send(ex,200,read(in,200000),"text/html; charset=utf-8");return;
                }
            }
            if("/api/updates/latest".equals(path)&&"GET".equals(method)){byte[] manifest=updates.latest();if(manifest==null){reply(ex,404,map("error","暂无发布版本"));return;}send(ex,200,manifest,"application/json; charset=utf-8");return;}
            if(path.startsWith("/api/updates/packages/")&&"GET".equals(method)){updates.download(ex,path.substring("/api/updates/packages/".length()));return;}
            if("/api/plugins/catalog".equals(path)&&"GET".equals(method)){send(ex,200,plugins.catalog(),"application/json; charset=utf-8");return;}
            if("/api/plugins/download-catalog".equals(path)&&"GET".equals(method)){send(ex,200,plugins.catalog(true),"application/json; charset=utf-8");return;}
            if(path.startsWith("/api/plugins/packages/")&&"GET".equals(method)){plugins.download(ex,path.substring("/api/plugins/packages/".length()));return;}
            if("/health".equals(path)&&"GET".equals(method)){reply(ex,200,map("ok",true,"version",com.company.aicoding.update.BuildInfo.VERSION,"build",com.company.aicoding.update.BuildInfo.BUILD,"uploadPreflight",true,"selfRegistration",true,"passwordResetApproval",true));return;}
            if("/api/register".equals(path)&&"POST".equals(method)) {
                limitLogin(ex);JsonNode b=body(ex);
                String name=b.path("name").asText().trim();if(name.isEmpty()||name.length()>80)throw new Failure(400,"请填写有效姓名（最多80字）");
                createUser(b.path("employeeNo").asText(),name,b.path("password").asText(),false);
                reply(ex,200,map("ok",true,"message","注册成功，请使用工号和密码登录。"));return;
            }
            if("/api/password-reset".equals(path)&&"POST".equals(method)) {
                limitLogin(ex);JsonNode b=body(ex);
                requestPasswordReset(b.path("employeeNo").asText(),b.path("newPassword").asText());
                // Deliberately identical for absent/disabled/admin identities: do not enumerate accounts.
                reply(ex,200,map("ok",true,"message","申请已接收，请联系管理员核验身份并审核。审核通过前原密码保持有效。"));return;
            }
            if("/api/employee-login".equals(path)&&"POST".equals(method)) {
                limitLogin(ex);
                JsonNode request = body(ex);
                String employee = employeeNumber(request.path("employeeNo").asText());
                String password = request.path("password").asText();
                String next = request.path("newPassword").asText();
                if (password.isEmpty() || password.length() > 200) throw new Failure(401, "请输入有效密码");
                try (Connection c = connection(); PreparedStatement query = c.prepareStatement(
                        "SELECT id,display_name,password_hash FROM cw_users WHERE username=? AND enabled=TRUE AND guest=FALSE AND admin=FALSE FOR UPDATE")) {
                    c.setAutoCommit(false);
                    query.setString(1, employee);
                    try (ResultSet row = query.executeQuery()) {
                        if (!row.next()) throw new Failure(401, "工号或密码错误，或账号已停用");
                        String id = row.getString("id");
                        String name = row.getString("display_name");
                        String hash = row.getString("password_hash");
                        boolean first = hash == null;
                        if (!(first ? "Aa111111".equals(password) : verify(password, hash)))
                            throw new Failure(401, "工号或密码错误，或账号已停用");
                        if (first && next.isEmpty()) {
                            c.rollback();
                            reply(ex, 200, map("passwordLogin", true, "mustChangePassword", true));
                            return;
                        }
                        if (!next.isEmpty()) {
                            if ("Aa111111".equals(next) || next.equals(password))
                                throw new Failure(400, "新密码必须不同于旧密码和初始密码");
                            try (PreparedStatement update = c.prepareStatement("UPDATE cw_users SET password_hash=? WHERE id=?")) {
                                update.setString(1, passwordHash(next));
                                update.setString(2, id);
                                update.executeUpdate();
                            }
                            for (String table : Arrays.asList("cw_sessions", "cw_ingest")) {
                                try (PreparedStatement delete = c.prepareStatement("DELETE FROM " + table + " WHERE user_id=?")) {
                                    delete.setString(1, id);
                                    delete.executeUpdate();
                                }
                            }
                        }
                        Map<String,Object> result = credentials(c, id, name, false, false);
                        result.put("passwordLogin", true);
                        c.commit();
                        reply(ex, 200, result);
                    }
                }
                return;
            }
            if("/api/login".equals(path)&&"POST".equals(method)) {
                limitLogin(ex);JsonNode body=body(ex);String name=body.path("username").asText().trim().toLowerCase(Locale.ROOT);
                String password=body.path("password").asText();if(password.length()>200)throw new Failure(400,"密码过长");
                try(Connection c=connection();PreparedStatement s=c.prepareStatement("SELECT * FROM cw_users WHERE username=? AND enabled=TRUE AND guest=FALSE")) {
                    s.setString(1,name);try(ResultSet r=s.executeQuery()) {
                        if(!r.next()||!verify(password,r.getString("password_hash")))throw new Failure(401,"账号或密码错误，或账号已停用");
                        reply(ex,200,credentials(r.getString("id"),r.getString("display_name"),r.getBoolean("admin"),false));return;
                    }
                }
            }
            if("/api/guest".equals(path)&&"POST".equals(method)) {
                limitLogin(ex);String id=body(ex).path("guestId").asText();
                try{if(!UUID.fromString(id).toString().equals(id))throw new Exception();}catch(Exception e){throw new Failure(400,"游客标识无效");}
                id="g_"+id;
                try(Connection c=connection();PreparedStatement s=c.prepareStatement("MERGE INTO cw_users(id,username,display_name,password_hash,admin,enabled,guest) KEY(id) VALUES(?,NULL,?,NULL,FALSE,TRUE,TRUE)")) {
                    s.setString(1,id);s.setString(2,"游客");s.executeUpdate();
                }
                reply(ex,200,credentials(id,"游客",false,true));return;
            }
            if("/api/logout".equals(path)&&"POST".equals(method)) {
                try(Connection c=connection();PreparedStatement s=c.prepareStatement("DELETE FROM cw_sessions WHERE token_hash=?")) {s.setString(1,hash(bearer(ex)));s.executeUpdate();}
                reply(ex,200,map("ok",true));return;
            }
            if("/api/events".equals(path)&&"POST".equals(method)) {
                String user=authorize(ex,false,true);JsonNode events=body(ex).path("events");
                if(!events.isArray()||events.size()>100)throw new Failure(400,"每批最多100条事件");
                long now=System.currentTimeMillis();int accepted=0;
                try(Connection c=connection()) {
                    c.setAutoCommit(false);
                    try(PreparedStatement s=c.prepareStatement("INSERT INTO cw_events(event_id,user_id,kind,happened,seconds,received,workspace) VALUES(?,?,?,?,?,?,?)")) {
                        for(JsonNode e:events) {
                            String id=e.path("id").asText(), kind=e.path("kind").asText();long time=e.path("time").asLong();int seconds=e.path("seconds").asInt();
                            try{UUID.fromString(id);}catch(Exception bad){throw new Failure(400,"事件标识无效");}
                            if(!EVENTS.contains(kind)||time>now+300000||time<now-TimeUnit.DAYS.toMillis(90)||seconds<0||seconds>30||(!"heartbeat".equals(kind)&&seconds!=0))throw new Failure(400,"事件格式或时间无效");
                            String workspace=e.path("workspace").asText("other");if("office".equals(e.path("assistantMode").asText()))workspace="office";
                            if(!Arrays.asList("coding","database","office","other").contains(workspace))throw new Failure(400,"模式无效");
                            s.setString(1,id);s.setString(2,user);s.setString(3,kind);s.setLong(4,time);s.setInt(5,seconds);s.setLong(6,now);
                            s.setString(7,workspace);
                            try{s.executeUpdate();accepted++;}catch(SQLException duplicate){if(!"23505".equals(duplicate.getSQLState()))throw duplicate;}
                        }
                        c.commit();
                    }catch(Exception failure){c.rollback();throw failure;}
                }
                reply(ex,200,map("accepted",accepted));return;
            }
            if(path.startsWith("/api/admin/")) {
                String administrator=authorize(ex,true,false);
                if("/api/admin/plugins".equals(path)&&"GET".equals(method)){send(ex,200,plugins.catalog(true),"application/json; charset=utf-8");return;}
                if("/api/admin/plugins/remove".equals(path)&&"POST".equals(method)){JsonNode b=body(ex);plugins.remove(b.path("id").asText(),b.path("version").asText(),b.path("platform").asText());reply(ex,200,map("ok",true));return;}
                if("/api/admin/plugins/publish".equals(path)&&"POST".equals(method)){
                    try{
                        int length=Integer.parseInt(ex.getRequestHeaders().getFirst("X-CodeWise-Manifest-Length"));
                        if(length<2||length>32000)throw new IOException("软件信息长度无效");
                        DataInputStream input=new DataInputStream(ex.getRequestBody());
                        byte[] fields=new byte[length];
                        input.readFully(fields);
                        plugins.publishSoftware(input,fields);
                        reply(ex,200,map("ok",true));
                    }catch(Exception error){throw new Failure(400,"软件发布失败："+error.getMessage());}
                    return;
                }
                if("/api/admin/plugins/upload".equals(path)&&"POST".equals(method)){try{int length=Integer.parseInt(ex.getRequestHeaders().getFirst("X-CodeWise-Manifest-Length"));if(length<2||length>32000)throw new IOException("清单长度无效");byte[] manifest=new byte[length];new DataInputStream(ex.getRequestBody()).readFully(manifest);plugins.publish(ex.getRequestBody(),manifest);reply(ex,200,map("ok",true));}catch(Exception error){throw new Failure(400,"插件上传失败："+error.getMessage());}return;}
                if("/api/admin/updates/current".equals(path)&&"GET".equals(method)){byte[] manifest=updates.latest();reply(ex,200,map("release",manifest==null?null:json.readTree(manifest)));return;}
                if("/api/admin/updates/preflight".equals(path)&&"POST".equals(method)){
                    try{com.company.aicoding.update.UpdateManifest m=updates.preflight(read(ex.getRequestBody(),32000));reply(ex,200,map("ok",true,"version",m.version,"build",m.build,"size",m.size));}
                    catch(Exception error){throw new Failure(400,"发布前检查未通过："+error.getMessage());}return;
                }
                if("/api/admin/updates/upload".equals(path)&&"POST".equals(method)){try{int length=Integer.parseInt(ex.getRequestHeaders().getFirst("X-CodeWise-Manifest-Length"));if(length<2||length>32000)throw new IOException("清单长度无效");byte[] manifest=new byte[length];int offset=0,n;while(offset<length&&(n=ex.getRequestBody().read(manifest,offset,length-offset))!=-1)offset+=n;if(offset!=length)throw new IOException("清单不完整");updates.publish(ex.getRequestBody(),manifest);reply(ex,200,map("ok",true));}catch(Exception error){System.err.println("update-publish: "+error.getClass().getSimpleName()+": "+error.getMessage());throw new Failure(400,"发布失败："+error.getMessage());}return;}

                if("/api/admin/password-resets".equals(path)&&"GET".equals(method)) {
                    List<Map<String,Object>> requests=new ArrayList<>();
                    try(Connection c=connection()){expirePasswordRequests(c);}
                    try(Connection c=connection();PreparedStatement s=c.prepareStatement("SELECT r.id,u.username,u.display_name,r.status,r.created,r.reviewed FROM cw_password_requests r JOIN cw_users u ON u.id=r.user_id ORDER BY CASE WHEN r.status='pending' THEN 0 ELSE 1 END,r.created DESC LIMIT 200");ResultSet r=s.executeQuery()) {
                        while(r.next())requests.add(map("id",r.getString(1),"employeeNo",r.getString(2),"name",r.getString(3),"status",r.getString(4),"created",r.getLong(5),"reviewed",r.getLong(6)));
                    }
                    reply(ex,200,map("requests",requests));return;
                }
                if("/api/admin/password-reset-review".equals(path)&&"POST".equals(method)) {
                    JsonNode b=body(ex);if(!b.path("approve").isBoolean())throw new Failure(400,"请明确选择通过或拒绝");reviewPasswordReset(b.path("id").asText(),b.path("approve").asBoolean(),administrator);
                    reply(ex,200,map("ok",true));return;
                }
                if("/api/admin/employee-template".equals(path)&&"GET".equals(method)) {
                    ex.getResponseHeaders().set("Content-Disposition","attachment; filename=employees.xlsx");
                    send(ex,200,EmployeeWorkbook.template(),EmployeeWorkbook.CONTENT_TYPE);return;
                }
                if(("/api/admin/employee-import".equals(path)||"/api/admin/employee-import-excel".equals(path))&&"POST".equals(method)) {
                    JsonNode members;
                    if(path.endsWith("-excel")){
                        byte[] workbook=read(ex.getRequestBody(),EmployeeWorkbook.MAX_BYTES);
                        try{members=EmployeeWorkbook.read(workbook,json);}
                        catch(IOException invalid){throw new Failure(400,invalid.getMessage());}
                    }else members=body(ex).path("members");
                    if(!members.isArray()||members.size()==0)throw new Failure(400,"名单没有员工数据，请填写后再导入。");
                    int added=0;
                    try(Connection c=connection();PreparedStatement insert=c.prepareStatement(
                            "INSERT INTO cw_users(id,username,display_name,password_hash,admin,enabled,guest,department) VALUES(?,?,?,NULL,FALSE,TRUE,FALSE,?)")){
                        c.setAutoCommit(false);
                        for(JsonNode member:members){
                            String number=member.path("employeeNo").asText().trim().toLowerCase(Locale.ROOT);
                            String name=member.path("name").asText().trim();
                            String department=member.path("department").asText().trim();
                            String location=member.has("row")?"第 "+member.path("row").asInt()+" 行：":"";
                            if(department.length()>80)throw new Failure(400,location+"部门名称最多 80 字。");
                            if(!number.matches("[a-z0-9][a-z0-9_.-]{0,63}")||name.isEmpty()||name.length()>80)throw new Failure(400,location+"请填写有效工号和姓名。");
                            insert.setString(1,UUID.randomUUID().toString());
                            insert.setString(2,number);insert.setString(3,name);insert.setString(4,department);
                            try{added+=insert.executeUpdate();}catch(SQLException duplicate){if(!"23505".equals(duplicate.getSQLState()))throw duplicate;}
                        }
                        c.commit();
                    }
                    reply(ex,200,map("added",added,"skipped",members.size()-added));return;
                }
                if("/api/admin/users".equals(path)&&"POST".equals(method)) {
                    JsonNode b=body(ex);createUser(b.path("username").asText(),b.path("displayName").asText(),b.path("password").asText(),false);
                    reply(ex,200,map("ok",true));return;
                }
                if("/api/admin/user".equals(path)&&"POST".equals(method)) {
                    JsonNode b=body(ex);String id=b.path("id").asText();
                    boolean reset=b.path("resetPassword").asBoolean();
                    String replacement=b.has("password")&&!b.path("password").asText().isEmpty()?passwordHash(b.path("password").asText()):null;
                    try(Connection c=connection()) {
                        c.setAutoCommit(false);
                        try(PreparedStatement s=c.prepareStatement("UPDATE cw_users SET enabled=? WHERE id=? AND admin=FALSE AND guest=FALSE")) {
                            s.setBoolean(1,b.path("enabled").asBoolean());s.setString(2,id);if(s.executeUpdate()!=1)throw new Failure(400,"只能调整普通账号");
                        }
                        if(reset || replacement!=null) {
                            try(PreparedStatement s=c.prepareStatement("UPDATE cw_users SET password_hash=? WHERE id=?")){s.setString(1,reset ? null : replacement);s.setString(2,id);s.executeUpdate();}
                        }
                        for(String table:Arrays.asList("cw_sessions","cw_ingest"))try(PreparedStatement s=c.prepareStatement("DELETE FROM "+table+" WHERE user_id=?")){s.setString(1,id);s.executeUpdate();}
                        if(reset || replacement!=null)try(PreparedStatement s=c.prepareStatement("UPDATE cw_password_requests SET status='superseded',new_hash=NULL,base_hash=NULL,reviewed=?,reviewer=? WHERE user_id=? AND status='pending'")){s.setLong(1,System.currentTimeMillis());s.setString(2,administrator);s.setString(3,id);s.executeUpdate();}
                        c.commit();
                    }
                    reply(ex,200,map("ok",true));return;
                }
                if("/api/admin/employee-delete".equals(path)&&"POST".equals(method)) {
                    String id=body(ex).path("id").asText();
                    try(Connection c=connection()){
                        c.setAutoCommit(false);
                        try(PreparedStatement s=c.prepareStatement("UPDATE cw_users SET username=NULL,enabled=FALSE WHERE id=? AND admin=FALSE AND guest=FALSE AND username IS NOT NULL")){
                            s.setString(1,id);
                            if(s.executeUpdate()!=1)throw new Failure(404,"员工不存在或已删除。");
                        }
                        for(String table:Arrays.asList("cw_sessions","cw_ingest")){
                            try(PreparedStatement s=c.prepareStatement("DELETE FROM "+table+" WHERE user_id=?")){
                                s.setString(1,id);s.executeUpdate();
                            }
                        }
                        c.commit();
                    }
                    reply(ex,200,map("ok",true));return;
                }
                if(("/api/admin/stats".equals(path)||"/api/admin/export".equals(path)||"/api/admin/export-excel".equals(path))&&"GET".equals(method)) {
                    Map<String,String> query=query(ex);long from=day(query.get("from"),0),to=day(query.get("to"),System.currentTimeMillis()+86400000L);
                    if(query.containsKey("to"))to+=86400000L;
                    List<Map<String,Object>> users=stats(from,to);
                    if(path.endsWith("export-excel")){
                        ex.getResponseHeaders().set("Content-Disposition","attachment; filename=statistics.xlsx");
                        send(ex,200,EmployeeWorkbook.statistics(users),EmployeeWorkbook.CONTENT_TYPE);return;
                    }
                    if(path.endsWith("export")){send(ex,200,csv(users).getBytes(StandardCharsets.UTF_8),"text/csv; charset=utf-8");return;}
                    List<Map<String,Object>> features=new ArrayList<>();
                    try(Connection c=connection();PreparedStatement s=c.prepareStatement("SELECT kind,COUNT(*) AS total FROM cw_events WHERE happened>=? AND happened<? AND kind<>'heartbeat' GROUP BY kind ORDER BY total DESC")) {
                        s.setLong(1,from);s.setLong(2,to);try(ResultSet r=s.executeQuery()){while(r.next())features.add(map("kind",r.getString(1),"count",r.getLong(2)));}
                    }
                    reply(ex,200,map("users",users,"features",features,"serverTime",System.currentTimeMillis()));return;
                }
            }
            throw new Failure(404,"接口不存在");
        }catch(Failure e){reply(ex,e.status,map("error",e.getMessage()));}
        catch(Exception e){reply(ex,500,map("error","服务处理失败，请检查服务状态"));System.err.println("account-service: "+e.getClass().getSimpleName());}
        finally{ex.close();}
    }
    private synchronized void limitLogin(HttpExchange ex) {
        long now=System.currentTimeMillis();String ip=ex.getRemoteAddress().getAddress().getHostAddress();
        if(attempts.size()>10000)attempts.entrySet().removeIf(e->now-e.getValue()[0]>60000);
        long[] v=attempts.get(ip);if(v==null||now-v[0]>60000){v=new long[]{now,0};attempts.put(ip,v);}
        if(++v[1]>20)throw new Failure(429,"尝试过于频繁，请一分钟后重试");
    }
    private Map<String,Object> credentials(String user,String display,boolean admin,boolean guest)throws Exception {
        try (Connection c = connection()) {
            return credentials(c, user, display, admin, guest);
        }
    }

    private Map<String,Object> credentials(Connection c, String user, String display, boolean admin, boolean guest) throws Exception {
        String token = random(), ingest = random();
        long now = System.currentTimeMillis();
        for (String table : Arrays.asList("cw_sessions", "cw_ingest")) {
            try (PreparedStatement s = c.prepareStatement("INSERT INTO " + table + " VALUES(?,?,?)")) {
                s.setString(1, hash("cw_sessions".equals(table) ? token : ingest));
                s.setString(2, user);
                s.setLong(3, now + TimeUnit.DAYS.toMillis("cw_sessions".equals(table) ? 1 : 90));
                s.executeUpdate();
            }
        }
        return map("token",token,"ingestToken",ingest,"userId",user,"displayName",display,"admin",admin,"guest",guest);
    }
    private String authorize(HttpExchange ex,boolean admin,boolean ingestion)throws Exception {
        String table=ingestion?"cw_ingest":"cw_sessions";
        try(Connection c=connection();PreparedStatement s=c.prepareStatement("SELECT u.id,u.admin FROM "+table+" t JOIN cw_users u ON u.id=t.user_id WHERE t.token_hash=? AND t.expires>? AND u.enabled=TRUE")){
            s.setString(1,hash(bearer(ex)));s.setLong(2,System.currentTimeMillis());
            try(ResultSet r=s.executeQuery()){if(!r.next())throw new Failure(401,"登录已过期或账号已停用");if(admin&&!r.getBoolean(2))throw new Failure(403,"需要管理员权限");return r.getString(1);}
        }
    }
    private static String employeeNumber(String value){String name=value.trim().toLowerCase(Locale.ROOT);if(!name.matches("[a-z0-9][a-z0-9_.-]{0,63}"))throw new Failure(400,"工号需1至64位，仅含字母、数字、下划线、点或短横线");return name;}
    private void createUser(String name,String display,String password,boolean admin)throws Exception {
        name=employeeNumber(name);
        if(display.trim().isEmpty())display=name;if(display.length()>80)throw new Failure(400,"显示名称过长");
        String encoded=passwordHash(password);
        try(Connection c=connection();PreparedStatement s=c.prepareStatement("INSERT INTO cw_users(id,username,display_name,password_hash,admin,enabled,guest) VALUES(?,?,?,?,?,TRUE,FALSE)")){
            s.setString(1,UUID.randomUUID().toString());s.setString(2,name);s.setString(3,display.trim());s.setString(4,encoded);s.setBoolean(5,admin);
            try{s.executeUpdate();}catch(SQLException e){if("23505".equals(e.getSQLState()))throw new Failure(409,"该工号已注册，请直接登录或申请重置密码");throw e;}
        }
    }
    private void expirePasswordRequests(Connection c)throws SQLException{
        try(PreparedStatement s=c.prepareStatement("UPDATE cw_password_requests SET status='expired',new_hash=NULL,base_hash=NULL,reviewed=? WHERE status='pending' AND created<?")){
            long now=System.currentTimeMillis();s.setLong(1,now);s.setLong(2,now-TimeUnit.HOURS.toMillis(24));s.executeUpdate();
        }
    }
    private void requestPasswordReset(String employeeNo,String password)throws Exception{
        String name=employeeNumber(employeeNo), encoded=passwordHash(password);
        try(Connection cleanup=connection()){expirePasswordRequests(cleanup);}
        try(Connection c=connection()){
            c.setAutoCommit(false);
            try(PreparedStatement s=c.prepareStatement("SELECT id,password_hash,enabled,admin FROM cw_users WHERE username=? AND guest=FALSE FOR UPDATE")){
                s.setString(1,name);try(ResultSet r=s.executeQuery()){
                    if(!r.next()||!r.getBoolean("enabled")||r.getBoolean("admin")){c.commit();return;}
                    String id=r.getString("id"),base=r.getString("password_hash");
                    try(PreparedStatement pending=c.prepareStatement("SELECT COUNT(*) FROM cw_password_requests WHERE user_id=? AND status='pending'")){
                        pending.setString(1,id);try(ResultSet rows=pending.executeQuery()){rows.next();if(rows.getInt(1)>0){c.commit();return;}}
                    }
                    try(PreparedStatement insert=c.prepareStatement("INSERT INTO cw_password_requests VALUES(?,?,?,?,'pending',?,0,NULL)")){
                        insert.setString(1,UUID.randomUUID().toString());insert.setString(2,id);insert.setString(3,encoded);insert.setString(4,base);insert.setLong(5,System.currentTimeMillis());insert.executeUpdate();
                    }
                }
            }c.commit();
        }
    }
    private void reviewPasswordReset(String requestId,boolean approve,String administrator)throws Exception{
        try(Connection c=connection()){
            c.setAutoCommit(false);String user;
            try(PreparedStatement s=c.prepareStatement("SELECT user_id FROM cw_password_requests WHERE id=?")){s.setString(1,requestId);try(ResultSet r=s.executeQuery()){if(!r.next())throw new Failure(404,"重置申请不存在");user=r.getString(1);}}
            String currentHash;boolean enabled,admin;
            try(PreparedStatement s=c.prepareStatement("SELECT password_hash,enabled,admin FROM cw_users WHERE id=? FOR UPDATE")){s.setString(1,user);try(ResultSet r=s.executeQuery()){if(!r.next())throw new Failure(404,"用户不存在");currentHash=r.getString(1);enabled=r.getBoolean(2);admin=r.getBoolean(3);}}
            String nextHash,baseHash,status;long created;
            try(PreparedStatement s=c.prepareStatement("SELECT new_hash,base_hash,status,created FROM cw_password_requests WHERE id=? FOR UPDATE")){s.setString(1,requestId);try(ResultSet r=s.executeQuery()){r.next();nextHash=r.getString(1);baseHash=r.getString(2);status=r.getString(3);created=r.getLong(4);}}
            if(!"pending".equals(status))throw new Failure(409,"申请已处理，请刷新列表");
            long now=System.currentTimeMillis();
            String result=approve?"approved":"rejected";
            if(now-created>TimeUnit.HOURS.toMillis(24))result="expired";
            else if(!Objects.equals(baseHash,currentHash))result="superseded";
            else if(approve&&(!enabled||admin))throw new Failure(409,"账号已停用或不可通过此流程重置，请核实身份和账号状态");
            if("approved".equals(result)){
                try(PreparedStatement s=c.prepareStatement("UPDATE cw_users SET password_hash=? WHERE id=?")){s.setString(1,nextHash);s.setString(2,user);s.executeUpdate();}
                for(String table:Arrays.asList("cw_sessions","cw_ingest"))try(PreparedStatement s=c.prepareStatement("DELETE FROM "+table+" WHERE user_id=?")){s.setString(1,user);s.executeUpdate();}
            }
            try(PreparedStatement s=c.prepareStatement("UPDATE cw_password_requests SET status=?,new_hash=NULL,base_hash=NULL,reviewed=?,reviewer=? WHERE id=?")){s.setString(1,result);s.setLong(2,now);s.setString(3,administrator);s.setString(4,requestId);s.executeUpdate();}
            c.commit();if("expired".equals(result)||"superseded".equals(result))throw new Failure(409,"申请已过期或密码已改变，请重新申请");
        }
    }
    private List<Map<String,Object>> stats(long from,long to)throws Exception {
        List<Map<String,Object>> rows=new ArrayList<>();
        String sql="SELECT u.id,u.username,u.display_name,u.enabled,u.guest,u.admin,COALESCE(SUM(e.seconds),0),MAX(e.happened),COUNT(e.event_id),SUM(CASE WHEN e.kind='coding_request' THEN 1 ELSE 0 END),SUM(CASE WHEN e.kind='database_request' THEN 1 ELSE 0 END),SUM(CASE WHEN e.kind='model_request' THEN 1 ELSE 0 END),SUM(CASE WHEN e.kind='model_failed' THEN 1 ELSE 0 END),u.department FROM cw_users u LEFT JOIN cw_events e ON u.id=e.user_id AND e.happened>=? AND e.happened<? WHERE u.username IS NOT NULL OR u.guest=TRUE GROUP BY u.id,u.username,u.display_name,u.enabled,u.guest,u.admin,u.department ORDER BY 7 DESC";
        try(Connection c=connection();PreparedStatement s=c.prepareStatement(sql)){s.setLong(1,from);s.setLong(2,to);try(ResultSet r=s.executeQuery()){
            while(r.next())rows.add(map("id",r.getString(1),"username",r.getString(2),"name",r.getString(3),"enabled",r.getBoolean(4),"guest",r.getBoolean(5),"admin",r.getBoolean(6),"activeSeconds",r.getLong(7),"lastSeen",r.getLong(8),"events",r.getLong(9),"coding",r.getLong(10),"database",r.getLong(11),"requests",r.getLong(12),"failures",r.getLong(13),"department",r.getString(14)));
        }}
        Map<String,Map<String,Object>> byId=new HashMap<>();for(Map<String,Object> row:rows){
            if(Boolean.TRUE.equals(row.get("guest")))row.put("name","游客");
            row.put("officeSeconds",0L);row.put("codingSeconds",0L);row.put("databaseSeconds",0L);row.put("otherSeconds",0L);
            row.put("features",new ArrayList<Map<String,Object>>());byId.put(String.valueOf(row.get("id")),row);
        }
        try(Connection c=connection();PreparedStatement s=c.prepareStatement("SELECT user_id,workspace,SUM(seconds) FROM cw_events WHERE happened>=? AND happened<? GROUP BY user_id,workspace")){
            s.setLong(1,from);s.setLong(2,to);try(ResultSet r=s.executeQuery()){while(r.next()){
                Map<String,Object> row=byId.get(r.getString(1));String mode=r.getString(2);
                if(row!=null)row.put("coding".equals(mode)?"codingSeconds":"database".equals(mode)?"databaseSeconds":"office".equals(mode)?"officeSeconds":"otherSeconds",r.getLong(3));
            }}
        }
        try(Connection c=connection();PreparedStatement s=c.prepareStatement("SELECT user_id,kind,COUNT(*) AS total FROM cw_events WHERE happened>=? AND happened<? AND kind NOT IN ('heartbeat','session_start','model_request','model_success','model_failed') GROUP BY user_id,kind ORDER BY total DESC")){
            s.setLong(1,from);s.setLong(2,to);try(ResultSet r=s.executeQuery()){while(r.next()){
                Map<String,Object> row=byId.get(r.getString(1));if(row!=null){@SuppressWarnings("unchecked") List<Map<String,Object>> list=(List<Map<String,Object>>)row.get("features");if(list.size()<5)list.add(map("kind",r.getString(2),"count",r.getLong(3)));}
            }}
        }
        return rows;
    }
    private static String csv(List<Map<String,Object>> rows){StringBuilder s=new StringBuilder("\ufeff账号,名称,游客,有效秒数,智码秒数,数据库秒数,办公秒数,其他及旧版未分类秒数,最近活跃时间UTC,智码次数,数据库次数,模型请求,请求失败\r\n");for(Map<String,Object> r:rows){for(String key:Arrays.asList("username","name","guest","activeSeconds","codingSeconds","databaseSeconds","officeSeconds","otherSeconds","lastSeen","coding","database","requests","failures")){Object v=r.get(key);String text=v==null?"":String.valueOf(v);if("username".equals(key)&&Boolean.TRUE.equals(r.get("guest")))text="游客";if("lastSeen".equals(key)&&v instanceof Number&&((Number)v).longValue()>0)text=Instant.ofEpochMilli(((Number)v).longValue()).toString();if(text.matches("^[=+@-].*"))text="'"+text;s.append('"').append(text.replace("\"","\"\"")).append("\",");}s.setLength(s.length()-1);s.append("\r\n");}return s.toString();}
    private static String passwordHash(String password)throws Exception{if(password==null||password.length()<8||password.length()>200)throw new Failure(400,"密码需8至200位");byte[] salt=new byte[16];new SecureRandom().nextBytes(salt);return Base64.getEncoder().encodeToString(salt)+":"+Base64.getEncoder().encodeToString(derive(password,salt));}
    private static byte[] derive(String p,byte[] salt)throws Exception{PBEKeySpec spec=new PBEKeySpec(p.toCharArray(),salt,120000,256);try{return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();}finally{spec.clearPassword();}}
    private static boolean verify(String p,String encoded)throws Exception{if(encoded==null)return false;String[] pair=encoded.split(":");return pair.length==2&&MessageDigest.isEqual(Base64.getDecoder().decode(pair[1]),derive(p,Base64.getDecoder().decode(pair[0])));}
    private static String random(){byte[] b=new byte[32];new SecureRandom().nextBytes(b);return Base64.getUrlEncoder().withoutPadding().encodeToString(b);}
    private static String hash(String s)throws Exception{byte[] bytes=MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));StringBuilder b=new StringBuilder();for(byte v:bytes)b.append(String.format("%02x",v&255));return b.toString();}
    private static String bearer(HttpExchange ex){String h=ex.getRequestHeaders().getFirst("Authorization");return h!=null&&h.startsWith("Bearer ")?h.substring(7):"";}
    private JsonNode body(HttpExchange ex)throws IOException{if(!String.valueOf(ex.getRequestHeaders().getFirst("Content-Type")).startsWith("application/json"))throw new Failure(415,"需要JSON请求");return json.readTree(read(ex.getRequestBody(),262144));}
    private static byte[] read(InputStream in,int maximum)throws IOException{ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(out.size()+n>maximum)throw new Failure(413,"请求过大");out.write(b,0,n);}return out.toByteArray();}
    private void reply(HttpExchange ex,int status,Object value)throws IOException{send(ex,status,json.writeValueAsBytes(value),"application/json; charset=utf-8");}
    private void send(HttpExchange ex,int status,byte[] bytes,String type)throws IOException{ex.getResponseHeaders().set("Content-Type",type);ex.sendResponseHeaders(status,bytes.length);ex.getResponseBody().write(bytes);}
    private static Map<String,Object> map(Object... values){Map<String,Object> m=new LinkedHashMap<>();for(int i=0;i<values.length;i+=2)m.put(String.valueOf(values[i]),values[i+1]);return m;}
    private static Map<String,String> query(HttpExchange ex)throws Exception{Map<String,String> m=new HashMap<>();String q=ex.getRequestURI().getRawQuery();if(q!=null)for(String pair:q.split("&")){String[] p=pair.split("=",2);if(p.length==2)m.put(p[0],URLDecoder.decode(p[1],"UTF-8"));}return m;}
    private static long day(String value,long fallback){try{return value==null||value.isEmpty()?fallback:LocalDate.parse(value).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();}catch(Exception e){throw new Failure(400,"日期格式应为YYYY-MM-DD（UTC）");}}
    private static final class Failure extends RuntimeException{final int status;Failure(int status,String message){super(message);this.status=status;}}
}

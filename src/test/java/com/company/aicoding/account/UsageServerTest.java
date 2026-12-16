package com.company.aicoding.account;

import com.fasterxml.jackson.databind.*;
import okhttp3.*;
import org.junit.*;
import java.util.*;
import static org.junit.Assert.*;

public class UsageServerTest {
    @org.junit.Rule public org.junit.rules.TemporaryFolder folder=new org.junit.rules.TemporaryFolder();
    private UsageServer server;
    private String url,admin;
    private final OkHttpClient http=new OkHttpClient();
    private final ObjectMapper json=new ObjectMapper();
    private int status;
    @Before public void start()throws Exception{
        server=new UsageServer("jdbc:h2:mem:"+UUID.randomUUID()+";DB_CLOSE_DELAY=-1","127.0.0.1",0,"AdminPassword-1234");server.start();url="http://127.0.0.1:"+server.port();
        admin=call("/api/login","",map("username","admin","password","AdminPassword-1234")).path("token").asText();assertEquals(200,status);
    }
    @After public void close(){server.close();}
    private Map<String,Object> map(Object...v){Map<String,Object> m=new LinkedHashMap<>();for(int i=0;i<v.length;i+=2)m.put(v[i].toString(),v[i+1]);return m;}
    private JsonNode call(String path,String token,Object body)throws Exception{
        Request.Builder b=new Request.Builder().url(url+path).header("Authorization","Bearer "+token);
        if(body!=null)b.post(RequestBody.create(MediaType.parse("application/json"),json.writeValueAsBytes(body)));
        try(Response r=http.newCall(b.build()).execute()){status=r.code();return json.readTree(r.body().string());}
    }
    private JsonNode user()throws Exception{call("/api/admin/users",admin,map("username","tester","displayName","测试人员","password","UserPassword-1234"));assertEquals(200,status);return call("/api/login","",map("username","tester","password","UserPassword-1234"));}
    private Map<String,Object> event(String kind,int seconds){return map("id",UUID.randomUUID().toString(),"kind",kind,"time",System.currentTimeMillis(),"seconds",seconds);}
    @Test public void acceptsOfficeTelemetryUsingLegacyCompatibleEnvelope()throws Exception{
        JsonNode u=user();Map<String,Object> office=event("heartbeat",11);office.put("workspace","other");office.put("assistantMode","office");
        call("/api/events",u.path("ingestToken").asText(),map("events",Collections.singletonList(office)));assertEquals(200,status);
        JsonNode report=call("/api/admin/stats",admin,null);assertEquals(200,status);JsonNode row=null;for(JsonNode candidate:report.path("users"))if(candidate.path("username").asText().equals("tester"))row=candidate;
        assertNotNull(row);assertEquals(11,row.path("officeSeconds").asInt());assertEquals(0,row.path("codingSeconds").asInt());
    }
    @Test public void updatePublicationRequiresAdministrator()throws Exception{
        call("/api/admin/updates/current","",null);assertEquals(401,status);
        JsonNode u=user();call("/api/admin/updates/current",u.path("token").asText(),null);assertEquals(403,status);
        call("/api/admin/updates/current",admin,null);assertEquals(200,status);
        Request.Builder request=new Request.Builder().url(url+"/api/admin/updates/upload").header("X-CodeWise-Manifest-Length","2").post(RequestBody.create(MediaType.parse("application/octet-stream"),new byte[]{'{','}'}));
        try(Response response=http.newCall(request.build()).execute()){assertEquals(401,response.code());}
        request.header("Authorization","Bearer "+admin);
        try(Response response=http.newCall(request.build()).execute()){assertEquals(400,response.code());}
    }
    @Test public void acceptsEightCharacterPasswordsAndRejectsSeven()throws Exception{
        call("/api/register","",map("name","八位测试","employeeNo","eightchars","password","1234567"));assertEquals(400,status);
        call("/api/register","",map("name","八位测试","employeeNo","eightchars","password","12345678"));assertEquals(200,status);
        call("/api/login","",map("username","eightchars","password","12345678"));assertEquals(200,status);
        call("/api/password-reset","",map("employeeNo","eightchars","newPassword","7654321"));assertEquals(400,status);
        call("/api/password-reset","",map("employeeNo","eightchars","newPassword","87654321"));assertEquals(200,status);
        String id=pendingReset();call("/api/admin/password-reset-review",admin,map("id",id,"approve",true));assertEquals(200,status);
        call("/api/login","",map("username","eightchars","password","87654321"));assertEquals(200,status);
    }
    @Test public void roleAndIngestionCredentialsAreSeparated()throws Exception{
        call("/api/admin/stats","",null);assertEquals(401,status);
        JsonNode u=user();call("/api/admin/stats",u.path("token").asText(),null);assertEquals(403,status);
        call("/api/admin/stats",u.path("ingestToken").asText(),null);assertEquals(401,status);
        call("/api/events",u.path("token").asText(),map("events",Collections.emptyList()));assertEquals(401,status);
        call("/api/events",u.path("ingestToken").asText(),map("events",Collections.singletonList(event("file_save",0))));assertEquals(200,status);
    }
    @Test public void aggregatesUsageAndDeduplicatesOfflineRetries()throws Exception{
        JsonNode u=user();List<Map<String,Object>> events=Arrays.asList(event("heartbeat",15),event("coding_request",0),event("model_request",0),event("model_failed",0));
        JsonNode result=call("/api/events",u.path("ingestToken").asText(),map("events",events));assertEquals(4,result.path("accepted").asInt());
        result=call("/api/events",u.path("ingestToken").asText(),map("events",events));assertEquals(0,result.path("accepted").asInt());
        JsonNode stats=call("/api/admin/stats",admin,null);assertEquals(200,status);
        JsonNode row=null;for(JsonNode x:stats.path("users"))if("tester".equals(x.path("username").asText()))row=x;
        assertNotNull(row);assertEquals(15,row.path("activeSeconds").asInt());assertEquals(1,row.path("coding").asInt());assertEquals(1,row.path("requests").asInt());assertEquals(1,row.path("failures").asInt());assertEquals("coding_request",row.path("features").path(0).path("kind").asText());
    }
    @Test public void separatesModeDurationsKeepsLegacyAndNamesGuestsConsistently()throws Exception{
        JsonNode u=user();Map<String,Object> coding=event("heartbeat",12),database=event("heartbeat",9);
        coding.put("workspace","coding");database.put("workspace","database");
        List<Map<String,Object>> events=Arrays.asList(coding,database,event("heartbeat",3),event("model_request",0));
        call("/api/events",u.path("ingestToken").asText(),map("events",events));assertEquals(200,status);
        call("/api/events",u.path("ingestToken").asText(),map("events",events));assertEquals(200,status);
        JsonNode stats=call("/api/admin/stats",admin,null),row=null;
        for(JsonNode x:stats.path("users"))if("tester".equals(x.path("username").asText()))row=x;
        assertNotNull(row);assertEquals(24,row.path("activeSeconds").asInt());assertEquals(12,row.path("codingSeconds").asInt());
        assertEquals(9,row.path("databaseSeconds").asInt());assertEquals(3,row.path("otherSeconds").asInt());assertEquals(1,row.path("requests").asInt());
        Map<String,Object> invalid=event("heartbeat",1);invalid.put("workspace","private prompt");
        call("/api/events",u.path("ingestToken").asText(),map("events",Collections.singletonList(invalid)));assertEquals(400,status);
        JsonNode g=call("/api/guest","",map("guestId",UUID.randomUUID().toString()));
        call("/api/events",g.path("ingestToken").asText(),map("events",Collections.singletonList(database)));
        // Event IDs remain globally deduplicated, even across anonymous identities.
        stats=call("/api/admin/stats",admin,null);
        for(JsonNode x:stats.path("users"))if(x.path("guest").asBoolean()){assertEquals("游客",x.path("name").asText());assertEquals(0,x.path("activeSeconds").asInt());}
        Map<String,Object> guestTime=event("heartbeat",7);guestTime.put("workspace","database");
        call("/api/events",g.path("ingestToken").asText(),map("events",Collections.singletonList(guestTime)));assertEquals(200,status);
        stats=call("/api/admin/stats",admin,null);
        for(JsonNode x:stats.path("users"))if(x.path("guest").asBoolean()){assertEquals(7,x.path("activeSeconds").asInt());assertEquals(7,x.path("databaseSeconds").asInt());}
    }
    @Test public void rejectsArbitraryTelemetryAndRollsBackWholeBatch()throws Exception{
        JsonNode u=user();call("/api/events",u.path("ingestToken").asText(),map("events",Arrays.asList(event("file_save",0),event("user_prompt_and_sql",0))));assertEquals(400,status);
        JsonNode stats=call("/api/admin/stats",admin,null);for(JsonNode row:stats.path("users"))assertEquals(0,row.path("events").asInt());
        call("/api/events",u.path("ingestToken").asText(),map("events",Collections.singletonList(event("heartbeat",999))));assertEquals(400,status);
    }
    @Test public void supportsGuestWithoutAccountAndRevokesDisabledUser()throws Exception{
        String id=UUID.randomUUID().toString();JsonNode g=call("/api/guest","",map("guestId",id));assertEquals(200,status);assertTrue(g.path("guest").asBoolean());assertEquals("g_"+id,g.path("userId").asText());
        call("/api/admin/stats",g.path("token").asText(),null);assertEquals(403,status);
        JsonNode u=user();call("/api/admin/user",admin,map("id",u.path("userId").asText(),"enabled",false));assertEquals(200,status);
        call("/api/events",u.path("ingestToken").asText(),map("events",Collections.singletonList(event("file_save",0))));assertEquals(401,status);
        call("/api/login","",map("username","tester","password","UserPassword-1234"));assertEquals(401,status);
    }
    @Test public void resetsPasswordAndDoesNotReturnHashes()throws Exception{
        JsonNode u=user();call("/api/admin/user",admin,map("id",u.path("userId").asText(),"enabled",true,"password","NewPassword-5678"));assertEquals(200,status);
        call("/api/login","",map("username","tester","password","UserPassword-1234"));assertEquals(401,status);
        call("/api/login","",map("username","tester","password","NewPassword-5678"));assertEquals(200,status);
        assertFalse(call("/api/admin/stats",admin,null).toString().contains("password_hash"));
    }
    @Test public void clientSupportsGuestOfflineAndValidatesAddresses()throws Exception{
        assertTrue(AccountClient.guest("").guest);assertEquals("",AccountClient.guest("").server);
        for(String bad:Arrays.asList("file:///secret","http://user:pass@localhost","http://localhost/?token=secret"))try{AccountClient.normalize(bad);fail();}catch(java.io.IOException expected){}
        AccountClient.Session s=AccountClient.login(url,"admin","AdminPassword-1234".toCharArray());assertFalse(s.guest);assertFalse(s.ingestToken.isEmpty());
    }
    @Test public void fileDatabaseSurvivesRestartWithoutBootstrapPassword()throws Exception{
        server.close();String db="jdbc:h2:file:"+new java.io.File(folder.getRoot(),"accounts").getCanonicalPath();
        server=new UsageServer(db,"127.0.0.1",0,"AdminPassword-1234");server.start();url="http://127.0.0.1:"+server.port();
        admin=call("/api/login","",map("username","admin","password","AdminPassword-1234")).path("token").asText();user();
        server.close();server=new UsageServer(db,"127.0.0.1",0,null);server.start();url="http://127.0.0.1:"+server.port();
        call("/api/login","",map("username","tester","password","UserPassword-1234"));assertEquals(200,status);
    }
    @Test public void servesSelfContainedAdminPageWithoutPersistingLoginTokens()throws Exception{
        try(Response r=http.newCall(new Request.Builder().url(url+"/").build()).execute()){
            assertEquals(200,r.code());String html=r.body().string();assertTrue(html.contains("用户管理") && html.contains("添加 / 导入"));
            assertFalse(html.contains("localStorage"));assertFalse(html.contains("https://cdn"));
            assertEquals("DENY",r.header("X-Frame-Options"));
        }
    }
    @Test public void registersUniqueEmployeeNumberAsOrdinaryUser()throws Exception{
        call("/api/register","",map("name","张三","employeeNo","000123","password","UserPassword-1234","admin",true));assertEquals(200,status);
        JsonNode u=call("/api/login","",map("username","000123","password","UserPassword-1234"));assertEquals(200,status);assertFalse(u.path("admin").asBoolean());assertEquals("张三",u.path("displayName").asText());
        call("/api/register","",map("name","李四","employeeNo","000123","password","UserPassword-1234"));assertEquals(409,status);
        call("/api/admin/password-resets",u.path("token").asText(),null);assertEquals(403,status);
        call("/api/register","",map("name","","employeeNo","00124","password","UserPassword-1234"));assertEquals(400,status);
    }
    private String pendingReset()throws Exception{
        JsonNode result=call("/api/admin/password-resets",admin,null);assertEquals(200,status);
        for(JsonNode r:result.path("requests"))if("pending".equals(r.path("status").asText()))return r.path("id").asText();
        throw new AssertionError("missing pending request");
    }
    @Test public void passwordChangesOnlyAfterAdminApprovalAndRevokesOldTokens()throws Exception{
        JsonNode u=user();call("/api/password-reset","",map("employeeNo","tester","newPassword","NextPassword-5678"));assertEquals(200,status);
        call("/api/login","",map("username","tester","password","UserPassword-1234"));assertEquals(200,status);
        call("/api/login","",map("username","tester","password","NextPassword-5678"));assertEquals(401,status);
        String id=pendingReset();JsonNode listing=call("/api/admin/password-resets",admin,null);assertFalse(listing.toString().contains("NextPassword"));assertFalse(listing.toString().contains("new_hash"));assertFalse(listing.toString().contains("base_hash"));
        call("/api/admin/password-reset-review",u.path("token").asText(),map("id",id,"approve",true));assertEquals(403,status);
        call("/api/admin/password-reset-review",admin,map("id",id,"approve",true));assertEquals(200,status);
        call("/api/login","",map("username","tester","password","NextPassword-5678"));assertEquals(200,status);
        call("/api/login","",map("username","tester","password","UserPassword-1234"));assertEquals(401,status);
        call("/api/events",u.path("ingestToken").asText(),map("events",Collections.emptyList()));assertEquals(401,status);
        call("/api/admin/password-reset-review",admin,map("id",id,"approve",true));assertEquals(409,status);
    }
    @Test public void rejectedRequestKeepsOldPasswordAndUnknownAccountDoesNotLeak()throws Exception{
        user();JsonNode known=call("/api/password-reset","",map("employeeNo","tester","newPassword","NextPassword-5678"));assertEquals(200,status);
        JsonNode unknown=call("/api/password-reset","",map("employeeNo","not_registered","newPassword","NextPassword-5678"));assertEquals(200,status);assertEquals(known,unknown);
        call("/api/admin/password-reset-review",admin,map("id",pendingReset(),"approve",false));assertEquals(200,status);
        call("/api/login","",map("username","tester","password","UserPassword-1234"));assertEquals(200,status);
        call("/api/login","",map("username","tester","password","NextPassword-5678"));assertEquals(401,status);
    }
    @Test public void duplicateRequestCannotReplacePendingPassword()throws Exception{
        user();call("/api/password-reset","",map("employeeNo","tester","newPassword","FirstPassword-5678"));String id=pendingReset();
        call("/api/password-reset","",map("employeeNo","tester","newPassword","AttackPassword-5678"));assertEquals(200,status);
        assertEquals(id,pendingReset());assertEquals(1,call("/api/admin/password-resets",admin,null).path("requests").size());
        call("/api/admin/password-reset-review",admin,map("id",id,"approve",true));assertEquals(200,status);
        call("/api/login","",map("username","tester","password","FirstPassword-5678"));assertEquals(200,status);
        call("/api/login","",map("username","tester","password","AttackPassword-5678"));assertEquals(401,status);
    }
    @Test public void manualResetInvalidatesAnOlderPendingApplication()throws Exception{
        JsonNode u=user();call("/api/password-reset","",map("employeeNo","tester","newPassword","NextPassword-5678"));String id=pendingReset();
        call("/api/admin/user",admin,map("id",u.path("userId").asText(),"enabled",true,"password","ManualPassword-5678"));assertEquals(200,status);
        call("/api/admin/password-reset-review",admin,map("id",id,"approve",true));assertEquals(409,status);
        call("/api/login","",map("username","tester","password","ManualPassword-5678"));assertEquals(200,status);
    }
    @Test public void resetExpiresAndCannotChangeAdministratorPassword()throws Exception{
        user();call("/api/password-reset","",map("employeeNo","tester","newPassword","NextPassword-5678"));String id=pendingReset();
        java.lang.reflect.Field f=UsageServer.class.getDeclaredField("jdbc");f.setAccessible(true);
        try(java.sql.Connection c=java.sql.DriverManager.getConnection((String)f.get(server),"sa","");java.sql.PreparedStatement s=c.prepareStatement("UPDATE cw_password_requests SET created=? WHERE id=?")){
            s.setLong(1,System.currentTimeMillis()-25L*3600000);s.setString(2,id);s.executeUpdate();
        }
        call("/api/admin/password-reset-review",admin,map("id",id,"approve",true));assertEquals(409,status);
        call("/api/login","",map("username","tester","password","UserPassword-1234"));assertEquals(200,status);
        call("/api/password-reset","",map("employeeNo","admin","newPassword","NextPassword-5678"));assertEquals(200,status);
        for(JsonNode r:call("/api/admin/password-resets",admin,null).path("requests"))assertNotEquals("admin",r.path("employeeNo").asText());
    }
}

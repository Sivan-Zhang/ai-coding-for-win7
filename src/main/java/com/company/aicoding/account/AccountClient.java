package com.company.aicoding.account;

import com.fasterxml.jackson.databind.*;
import okhttp3.*;
import java.io.*;
import java.net.URI;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

public final class AccountClient {
    public static final String DEFAULT_SERVER="http://20.14.2.81:12138";
    /** Deployment override only; never supplied by a login-page input. Old interactive URLs are ignored. */
    public static String configuredServer(){String value=System.getProperty("codewise.accountServer");if(value==null)value=System.getenv("CODEWISE_ACCOUNT_SERVER");return value==null?DEFAULT_SERVER:value;}
    private static final ObjectMapper JSON=new ObjectMapper();
    private static final OkHttpClient HTTP=new OkHttpClient.Builder().connectTimeout(4,TimeUnit.SECONDS).readTimeout(8,TimeUnit.SECONDS).callTimeout(10,TimeUnit.SECONDS).build();
    private static final File PREFS=new File(new File(System.getProperty("user.home"),".ai-coding-client"),"account.properties");
    public static final class Session {
        public final String server,userId,employeeNumber,displayName,guestId,ingestToken,token;
        public final boolean guest;
        Session(String server,String employeeNumber,JsonNode result){this.server=server;this.guestId="";this.employeeNumber=employeeNumber;userId=result.path("userId").asText();displayName=result.path("displayName").asText();ingestToken=result.path("ingestToken").asText();token=result.path("token").asText();guest=result.path("guest").asBoolean();}
        Session(String server){this.server=server;guestId=UUID.randomUUID().toString();userId="g_"+guestId;employeeNumber="";displayName="游客";ingestToken="";token="";guest=true;}
    }
    public static String normalize(String value) throws IOException {
        String url=value.trim().replaceAll("/+$","");if(url.isEmpty())return "";
        try{URI u=new URI(url);if(!("http".equals(u.getScheme())||"https".equals(u.getScheme()))||u.getHost()==null||u.getUserInfo()!=null||u.getQuery()!=null||u.getFragment()!=null)throw new Exception();}
        catch(Exception e){throw new IOException("后台地址应为完整的 http:// 或 https:// 地址，不包含账号、查询参数或片段。");}return url;
    }
    public static Session login(String server,String name,char[] password)throws IOException {
        Map<String,Object> body=new LinkedHashMap<>();body.put("username",name);body.put("password",new String(password));
        return new Session(normalize(server),name.trim(),post(server,"/api/login","",body));
    }
    public static Session offlineGuest(){return new Session("");}
    public static Session guest(String server)throws IOException{return new Session(normalize(server));}
    public static Session loginEmployee(String server, String employeeNumber, char[] password, char[] next) throws IOException {
        String number = employeeNumber.trim().toLowerCase(Locale.ROOT);
        Map<String,Object> body = new LinkedHashMap<>();
        body.put("employeeNo", number);
        body.put("password", new String(password));
        if (next.length != 0) body.put("newPassword", new String(next));
        JsonNode result = post(server, "/api/employee-login", "", body);
        if (!result.path("passwordLogin").asBoolean()) throw new IOException("账号后台尚未升级到密码登录版本，请联系管理员。");
        if (result.path("mustChangePassword").asBoolean()) return null;
        return new Session(normalize(server), number, result);
    }
    public static JsonNode post(String server,String path,String token,Object body)throws IOException {
        if(server.isEmpty())throw new IOException("尚未配置统计后台地址，可先使用游客模式。");
        Request.Builder b=new Request.Builder().url(normalize(server)+path).post(RequestBody.create(MediaType.parse("application/json; charset=utf-8"),JSON.writeValueAsBytes(body)));
        if(!token.isEmpty())b.header("Authorization","Bearer "+token);
        try(Response response=HTTP.newCall(b.build()).execute()) {
            String text=response.body()==null?"":response.body().string();
            if(!response.isSuccessful()) {
                if(response.code()==404&&("/api/register".equals(path)||"/api/password-reset".equals(path)))throw new IOException("账号后台尚未升级，不支持注册或密码审批，请联系管理员部署新版后台。");
                String hint="后台请求失败（HTTP "+response.code()+"）";
                try{hint=JSON.readTree(text).path("error").asText(hint);}catch(Exception ignored){}
                throw new IOException(hint);
            }
            return JSON.readTree(text);
        }
    }
    public static Properties preferences(){Properties p=new Properties();try(InputStream in=new FileInputStream(PREFS)){p.load(in);}catch(IOException ignored){}return p;}
    public static void savePreferences(String server,String username)throws IOException {
        savePreferences(server, username, false);
    }
    public static void saveEmployeePreferences(String server,String username)throws IOException {
        savePreferences(server, username, true);
    }
    private static void savePreferences(String server,String username,boolean employee)throws IOException {
        Properties p=new Properties();p.setProperty("server",normalize(server));p.setProperty("username",username);
        if(employee)p.setProperty("employeeLogin",username);
        Files.createDirectories(PREFS.getParentFile().toPath());try(OutputStream out=Files.newOutputStream(PREFS.toPath())){p.store(out,"No password or account session token is stored");}
    }
}

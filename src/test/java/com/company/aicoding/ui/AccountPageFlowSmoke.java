package com.company.aicoding.ui;
import com.company.aicoding.account.*;
import com.company.aicoding.config.AppConfig;
import com.fasterxml.jackson.databind.*;
import javax.swing.*;
import java.io.*;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Real Swing actions against a local server; requires an isolated user.home. */
public final class AccountPageFlowSmoke {
    private static MainFrame frame;
    private static AccountPage page;
    private static Object field(Object target,String name)throws Exception{Field f=target.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(target);}
    private static void click(String name)throws Exception{((JButton)field(page,name)).doClick();}
    private static void put(String name,String value)throws Exception{((JTextField)field(page,name)).setText(value);}
    private static void await(java.util.concurrent.Callable<Boolean> test)throws Exception{
        long until=System.currentTimeMillis()+15000;while(System.currentTimeMillis()<until){AtomicBoolean ok=new AtomicBoolean();SwingUtilities.invokeAndWait(()->{try{ok.set(test.call());}catch(Exception e){throw new RuntimeException(e);}});if(ok.get())return;Thread.sleep(40);}throw new AssertionError("UI action timed out");
    }
    public static void main(String[] args)throws Exception{
        if(!System.getProperty("user.home").contains("tmp"))throw new AssertionError("isolated home required");
        int exit=0;
        try(UsageServer server=new UsageServer("jdbc:h2:mem:"+UUID.randomUUID()+";DB_CLOSE_DELAY=-1","127.0.0.1",0,"AdminPassword-1234")){
            server.start();String url="http://127.0.0.1:"+server.port();System.setProperty("codewise.accountServer",url);
            SwingUtilities.invokeAndWait(()->{try{
                WorkspaceTheme.install();frame=new MainFrame(new AppConfig("http://localhost/v1","","test",30,.2,8192,true,1,1));frame.showLoginPage();page=(AccountPage)field(frame,"accountPage");
                Field confirmed=AccountPage.class.getDeclaredField("transportConfirmed");confirmed.setAccessible(true);confirmed.setBoolean(page,true);
                for(Field f:AccountPage.class.getDeclaredFields())if("server".equals(f.getName()))throw new AssertionError("editable server field still exists");
                click("register");put("username","001234");put("displayName","测试用户");put("password","UserPassword-1234");put("confirmation","UserPassword-1234");click("login");
            }catch(Exception e){throw new RuntimeException(e);}});
            await(()->"login".equals(field(page,"mode"))&&((JTextArea)field(page,"status")).getText().contains("注册成功"));
            SwingUtilities.invokeAndWait(()->{try{put("password","UserPassword-1234");click("login");}catch(Exception e){throw new RuntimeException(e);}});
            await(()->"projects".equals(field(frame,"activeCard")));
            SwingUtilities.invokeAndWait(()->{try{frame.showLoginPage();click("reset");put("password","NextPassword-5678");put("confirmation","NextPassword-5678");click("login");}catch(Exception e){throw new RuntimeException(e);}});
            await(()->((JTextArea)field(page,"status")).getText().contains("申请已接收"));
            AccountClient.login(url,"001234","UserPassword-1234".toCharArray());
            AccountClient.Session admin=AccountClient.login(url,"admin","AdminPassword-1234".toCharArray());String id;
            okhttp3.OkHttpClient http=new okhttp3.OkHttpClient();try(okhttp3.Response r=http.newCall(new okhttp3.Request.Builder().url(url+"/api/admin/password-resets").header("Authorization","Bearer "+admin.token).build()).execute()){id=new ObjectMapper().readTree(r.body().string()).path("requests").get(0).path("id").asText();}
            Map<String,Object> review=new HashMap<>();review.put("id",id);review.put("approve",true);AccountClient.post(url,"/api/admin/password-reset-review",admin.token,review);
            SwingUtilities.invokeAndWait(()->{try{put("password","NextPassword-5678");click("login");}catch(Exception e){throw new RuntimeException(e);}});
            await(()->"projects".equals(field(frame,"activeCard")));
            System.out.println("PASS: UI register -> employee login -> submit reset -> admin approval -> new password login, no editable backend address");
        }catch(Throwable e){e.printStackTrace();exit=1;}finally{if(frame!=null)SwingUtilities.invokeAndWait(()->frame.dispose());}
        System.exit(exit);
    }
}

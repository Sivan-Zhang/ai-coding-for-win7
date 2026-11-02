package com.company.aicoding.account;

import com.fasterxml.jackson.databind.*;
import com.company.aicoding.ui.*;
import javax.swing.*;
import java.awt.*;
import java.io.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/** Manual integration test. Requires a NEW isolated -Duser.home, never production configuration. */
public final class AccountIntegrationSmoke {
    private static final ObjectMapper JSON=new ObjectMapper();
    private static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
    private static void drain()throws Exception {
        Field active=UsageTracker.class.getDeclaredField("active");active.setAccessible(true);Object tracker=active.get(null);
        Field executor=UsageTracker.class.getDeclaredField("worker");executor.setAccessible(true);
        Method flush=UsageTracker.class.getDeclaredMethod("flush");flush.setAccessible(true);
        ((ScheduledExecutorService)executor.get(tracker)).submit(()->{try{flush.invoke(tracker);}catch(Exception e){throw new RuntimeException(e);}}).get(30,TimeUnit.SECONDS);
    }
    public static void main(String[] args)throws Exception {
        File root=new File(System.getProperty("user.home"));root.mkdirs();
        check(root.getPath().contains("tmp"),"isolated test home required");
        UsageServer first=new UsageServer("jdbc:h2:mem:"+UUID.randomUUID()+";DB_CLOSE_DELAY=-1","127.0.0.1",0,"AdminPassword-1234");first.start();
        String url="http://127.0.0.1:"+first.port();
        AccountClient.Session user=AccountClient.login(url,"admin","AdminPassword-1234".toCharArray());
        try {
            AccountClient.savePreferences(url,"admin");
            String preferences=new String(Files.readAllBytes(new File(root,".ai-coding-client/account.properties").toPath()),"UTF-8");
            check(!preferences.contains("AdminPassword-1234")&&!preferences.contains(user.token),"password/session secret persisted");
            UsageTracker.use(user);UsageTracker.record("coding_request");UsageTracker.record("file_save");UsageTracker.record("arbitrary_secret");drain();
            first.close();UsageTracker.record("file_open");drain();
            File cache=new File(root,".ai-coding-client/usage/pending.json");
            String text=new String(Files.readAllBytes(cache.toPath()),"UTF-8");
            check(text.contains("file_open")&&!text.contains("arbitrary_secret")&&!text.contains("AdminPassword")&&!text.contains(user.token),"queue privacy failure");
            try(UsageServer second=new UsageServer("jdbc:h2:mem:"+UUID.randomUUID()+";DB_CLOSE_DELAY=-1","127.0.0.1",0,"AdminPassword-1234")){
                second.start();String other="http://127.0.0.1:"+second.port();UsageTracker.use(AccountClient.guest(other));UsageTracker.record("database_request");drain();
                AccountClient.Session admin=AccountClient.login(other,"admin","AdminPassword-1234".toCharArray());
                okhttp3.OkHttpClient http=new okhttp3.OkHttpClient();
                try(okhttp3.Response r=http.newCall(new okhttp3.Request.Builder().url(other+"/api/admin/stats").header("Authorization","Bearer "+admin.token).build()).execute()){
                    JsonNode stats=JSON.readTree(r.body().string());boolean found=false;
                    for(JsonNode row:stats.path("users"))if(row.path("guest").asBoolean()&&row.path("database").asInt()==1)found=true;
                    check(found,"an offline server blocked another guest's statistics");
                }
            }
            SwingUtilities.invokeAndWait(()->{try{
                WorkspaceTheme.install();
                AccountPage page=new AccountPage(null,s->{},()->{});page.setSize(com.formdev.flatlaf.util.UIScale.scale(1200),com.formdev.flatlaf.util.UIScale.scale(760));layout(page);
                java.awt.image.BufferedImage image=new java.awt.image.BufferedImage(page.getWidth(),page.getHeight(),java.awt.image.BufferedImage.TYPE_INT_RGB);
                Graphics2D g=image.createGraphics();page.printAll(g);g.dispose();javax.imageio.ImageIO.write(image,"png",new File(root,"account-page.png"));
            }catch(Exception e){throw new RuntimeException(e);}});
            System.out.println("PASS: guest/account identity, privacy allowlist, original-identity offline queue, cross-server isolation, preferences contain no login secret, Swing login renders");
        }finally{first.close();}
        System.exit(0);
    }
    private static void layout(Container c){c.doLayout();for(Component child:c.getComponents())if(child instanceof Container)layout((Container)child);}
}

package com.company.aicoding.ui;
import com.company.aicoding.office.OnlineOffice;
import com.sun.jna.Native;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

final class OnlineOfficeHost extends JPanel {
    interface User32 extends com.sun.jna.win32.StdCallLibrary {User32 API=Native.load("user32",User32.class);com.sun.jna.Pointer SetFocus(com.sun.jna.Pointer p);boolean SetForegroundWindow(com.sun.jna.Pointer p);}
    private AWTEventListener focusBridge;
    private final Canvas surface=new Canvas();private Process browser;private volatile boolean closed;private boolean externalShown;private final Consumer<String> unavailable;
    private OnlineOffice.Session session;private ScheduledExecutorService sync;
    OnlineOfficeHost(File file,Consumer<String> status,Consumer<String> unavailable){super(new BorderLayout());this.unavailable=unavailable;add(surface);surface.setBackground(Color.WHITE);
        SwingUtilities.invokeLater(()->new SwingWorker<OnlineOffice.Session,Void>(){
            protected OnlineOffice.Session doInBackground()throws Exception{return OnlineOffice.open(file);}
            protected void done(){try{session=get();if(closed)return;
                String home=System.getenv("CODEWISE_PLUGIN_HOME");if(home==null)home=new File("portable-payload").getAbsolutePath();
                File helper=new File(home,"tools/webview/OfficeWebHost-v2.exe");
                if(helper.isFile()&&surface.isDisplayable()){
                    ProcessBuilder builder=new ProcessBuilder(helper.getPath(),session.url,String.valueOf(com.sun.jna.Pointer.nativeValue(Native.getComponentPointer(surface)))).redirectErrorStream(true);String runtime=com.company.aicoding.market.PluginManager.installedPath("webview2");if(!runtime.isEmpty())builder.environment().put("WEBVIEW2_BROWSER_EXECUTABLE_FOLDER",new File(runtime).isDirectory()?runtime:new File(runtime).getParent());browser=builder.start();
                    focusBridge=event->{if(!(event instanceof MouseEvent)||event.getID()!=MouseEvent.MOUSE_PRESSED)return;Component target=((MouseEvent)event).getComponent();Window owner=SwingUtilities.getWindowAncestor(OnlineOfficeHost.this);if(owner==null||SwingUtilities.getWindowAncestor(target)!=owner||SwingUtilities.isDescendingFrom(target,OnlineOfficeHost.this))return;com.sun.jna.Pointer hwnd=Native.getComponentPointer(owner);User32.API.SetForegroundWindow(hwnd);User32.API.SetFocus(hwnd);SwingUtilities.invokeLater(()->{target.requestFocus();target.requestFocusInWindow();});};Toolkit.getDefaultToolkit().addAWTEventListener(focusBridge,AWTEvent.MOUSE_EVENT_MASK);
                    Process active=browser;Thread reader=new Thread(()->{boolean failed=false;try(BufferedReader in=new BufferedReader(new InputStreamReader(active.getInputStream(),"UTF-8"))){String line;while((line=in.readLine())!=null){final String s=line;if(s.startsWith("ERROR")){failed=true;SwingUtilities.invokeLater(()->fallback(s,status));}}}catch(IOException ignored){}finally{if(!closed&&!failed)SwingUtilities.invokeLater(()->fallback("内嵌浏览器已退出，可在浏览器继续编辑",status));}},"online-office-host");reader.setDaemon(true);reader.start();
                }else fallback("当前系统无内嵌浏览器，已使用浏览器编辑",status);
                sync=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"online-office-sync");t.setDaemon(true);return t;});sync.scheduleWithFixedDelay(()->{try{String text=session.synchronize();if(text!=null)SwingUtilities.invokeLater(()->status.accept(text));}catch(IOException ex){SwingUtilities.invokeLater(()->status.accept("在线保存尚未同步："+ex.getMessage()));}},2,2,TimeUnit.SECONDS);
                status.accept("在线编辑 · 点击编辑器保存或 Ctrl+S 后同步至本地");
            }catch(Exception ex){if(closed)return;Throwable cause=ex;while(cause.getCause()!=null)cause=cause.getCause();unavailable.accept("在线编辑不可用，已恢复内置预览："+cause.getMessage());}}
        }.execute());
    }
    private void fallback(String reason,Consumer<String> status){
        if(closed||externalShown)return;externalShown=true;
        if(reason.toLowerCase(java.util.Locale.ROOT).contains("runtime")&&com.company.aicoding.market.PluginManager.automatic())new SwingWorker<String,Void>(){protected String doInBackground()throws Exception{return com.company.aicoding.market.PluginManager.ensure("webview2");}protected void done(){try{String result=get();if(!closed)status.accept(result+"；请重新打开文档");}catch(Exception failure){if(!closed)status.accept("内嵌环境补齐失败，请在应用市场查看："+failure.getMessage());}}}.execute();
        if(focusBridge!=null){Toolkit.getDefaultToolkit().removeAWTEventListener(focusBridge);focusBridge=null;}
        if(browser!=null&&browser.isAlive())browser.destroy();
        removeAll();JButton button=new JButton("在浏览器中编辑");
        button.addActionListener(e->{button.setEnabled(false);new SwingWorker<String,Void>(){
            protected String doInBackground()throws Exception{return OfficeBrowser.open(session.url);}
            protected void done(){button.setEnabled(true);if(closed)return;try{status.accept("已用 "+get()+" 打开在线文档；保存后自动同步回本地");}catch(Exception ex){Throwable error=ex;while(error.getCause()!=null)error=error.getCause();unavailable.accept(error.getMessage()+"；已恢复内置预览");}}
        }.execute();});
        add(button,BorderLayout.NORTH);revalidate();repaint();status.accept(reason);button.doClick();
    }
    boolean finish(Component parent){
        if(session==null)return true;
        OfficeCloseProgress.Result result=OfficeCloseProgress.run(parent,"保存在线文档",()->session.flush());
        if(result.ok)return true;if(result.cancelled&&result.error==null)return false;
        String reason=result.error==null?"未完成同步":result.error.getMessage();
        return JOptionPane.showConfirmDialog(parent,"最新修改尚未确认回存："+reason+"\n是否仍关闭编辑窗口？本地副本会保留，但可能不包含最后的修改。","在线文档未完成保存",JOptionPane.YES_NO_OPTION,JOptionPane.WARNING_MESSAGE)==JOptionPane.YES_OPTION;
    }

    void close(){closed=true;if(focusBridge!=null){Toolkit.getDefaultToolkit().removeAWTEventListener(focusBridge);focusBridge=null;}if(browser!=null)browser.destroy();if(sync!=null)sync.shutdownNow();}
}

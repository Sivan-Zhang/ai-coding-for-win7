package com.company.aicoding.ui;
import com.sun.jna.*;import com.sun.jna.win32.StdCallLibrary;import com.fasterxml.jackson.databind.*;
import javax.swing.*;import java.awt.*;import java.awt.event.*;import java.io.*;import java.nio.charset.StandardCharsets;import java.nio.file.*;import java.util.*;import java.util.concurrent.*;
/** Optional Windows desktop adapter. Office stays out of the Java process. */
final class NativeOfficeHost extends JPanel {
 interface User32 extends StdCallLibrary {User32 API=Native.load("user32",User32.class);Pointer SetParent(Pointer child,Pointer parent);Pointer GetParent(Pointer child);Pointer GetWindowLongPtrW(Pointer window,int index);Pointer SetWindowLongPtrW(Pointer window,int index,Pointer style);boolean MoveWindow(Pointer window,int x,int y,int width,int height,boolean repaint);boolean ShowWindow(Pointer window,int command);boolean IsWindow(Pointer window);boolean SetForegroundWindow(Pointer window);Pointer SetFocus(Pointer window);boolean EnumWindows(WindowVisitor visitor,Pointer data);int GetWindowTextW(Pointer window,char[] text,int capacity);int GetWindowThreadProcessId(Pointer window,com.sun.jna.ptr.IntByReference pid);Pointer GetAncestor(Pointer window,int flags);boolean IsWindowVisible(Pointer window);}
 interface WindowVisitor extends StdCallLibrary.StdCallCallback {boolean callback(Pointer window,Pointer data);}
 interface Kernel32 extends StdCallLibrary {Kernel32 API=Native.load("kernel32",Kernel32.class);Pointer OpenProcess(int access,boolean inherit,int pid);boolean QueryFullProcessImageNameW(Pointer process,int flags,char[] name,com.sun.jna.ptr.IntByReference size);boolean CloseHandle(Pointer handle);}
 private static String windowTitle(Pointer window){char[] text=new char[1024];User32.API.GetWindowTextW(window,text,text.length);return Native.toString(text);}
 private static String windowProcess(Pointer window){com.sun.jna.ptr.IntByReference id=new com.sun.jna.ptr.IntByReference();User32.API.GetWindowThreadProcessId(window,id);Pointer process=Kernel32.API.OpenProcess(0x1000,false,id.getValue());if(process==null)return "";try{char[] name=new char[2048];com.sun.jna.ptr.IntByReference length=new com.sun.jna.ptr.IntByReference(name.length);if(!Kernel32.API.QueryFullProcessImageNameW(process,0,name,length))return "";return new File(Native.toString(name)).getName().toLowerCase(Locale.ROOT);}finally{Kernel32.API.CloseHandle(process);}}
 static long findDocumentWindow(File file,Path log)throws IOException{return findDocumentWindow(file,log,"auto");}
 static long findDocumentWindow(File file,Path log,String engine)throws IOException{
  String filename=file.getName().toLowerCase(Locale.ROOT),stem=filename.substring(0,filename.lastIndexOf('.'));java.util.List<Long> matches=new ArrayList<>();StringBuilder diagnostic=new StringBuilder();
  User32.API.EnumWindows((window,data)->{String title=windowTitle(window);if(!User32.API.IsWindowVisible(window)||title.isEmpty())return true;String process=windowProcess(window);if("office32".equals(engine)&&!Arrays.asList("winword.exe","excel.exe","powerpnt.exe").contains(process))return true;if(!Arrays.asList("wps.exe","wpp.exe","et.exe","powerpnt.exe","winword.exe","excel.exe").contains(process))return true;diagnostic.append(process).append(" hwnd=").append(Pointer.nativeValue(window)).append(" title=").append(title).append(System.lineSeparator());if(title.toLowerCase(Locale.ROOT).contains(stem))matches.add(Pointer.nativeValue(window));return true;},null);
  Files.write(log,diagnostic.toString().getBytes(StandardCharsets.UTF_8),StandardOpenOption.CREATE,StandardOpenOption.APPEND);
  if(matches.size()>1)throw new IOException("发现多个同名Office/WPS文档窗口，无法安全选择；窗口诊断："+log);return matches.isEmpty()?0:matches.get(0);
 }
 private final Canvas surface=new Canvas();private final JLabel message=new JLabel("正在打开本机Office编辑器…");private final ObjectMapper json=new ObjectMapper();private final BlockingQueue<String> replies=new LinkedBlockingQueue<>();
 private AWTEventListener focusBridge;
 private java.util.function.Consumer<String> onFailure;private String backend="auto";
 private long originalStyle;private Path hostFolder;private final java.util.concurrent.locks.ReentrantLock commandLock=new java.util.concurrent.locks.ReentrantLock();private final java.util.concurrent.atomic.AtomicLong commandIds=new java.util.concurrent.atomic.AtomicLong();
 private volatile Process process;private volatile boolean cancelled;private SwingWorker<Long,Void> opening;private BufferedWriter input;private Pointer child;private volatile boolean running,starting=true;private final File root,file;
 NativeOfficeHost(File root,File file,String backend,java.util.function.Consumer<String> failure){this(root,file,failure);this.backend=backend;}
 NativeOfficeHost(File root,File file,java.util.function.Consumer<String> failure){this(root,file);onFailure=failure;}
 NativeOfficeHost(File root,File file){super(new BorderLayout());this.root=root;this.file=file;surface.setBackground(Color.WHITE);add(message,BorderLayout.NORTH);add(surface);surface.addComponentListener(new ComponentAdapter(){public void componentResized(ComponentEvent e){resizeChild();}});SwingUtilities.invokeLater(()->start());}
 boolean active(){if(running&&child!=null&&!User32.API.IsWindow(child)){running=false;shutdown(false);}return running||starting;}
 boolean isOpening(){return starting;}
 void cancelOpening(){
  cancelled=true;
  starting=false;
  if(opening!=null)opening.cancel(true);
  Process helper=process;
  if(helper!=null)helper.destroy();
 }
 private void start(){if(cancelled)return;opening=new SwingWorker<Long,Void>(){protected Long doInBackground()throws Exception{
  if(!System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win"))throw new IOException("原生Office编辑仅支持Windows");Path cache=root.getCanonicalFile().toPath().resolve(".codewise-office-preview");if(Files.isSymbolicLink(cache))throw new IOException("缓存目录异常");Files.createDirectories(cache);Path folder=Files.createTempDirectory(cache,"host-");hostFolder=folder;Path script=folder.resolve("office-host.ps1"),request=folder.resolve("request.json");try(InputStream in=NativeOfficeHost.class.getResourceAsStream("/office/office-host.ps1")){if(in==null)throw new IOException("缺少Office窗口适配器");ByteArrayOutputStream b=new ByteArrayOutputStream();b.write(new byte[]{(byte)239,(byte)187,(byte)191});byte[] buffer=new byte[4096];int n;while((n=in.read(buffer))!=-1)b.write(buffer,0,n);Files.write(script,b.toByteArray());}Map<String,String> requestSpec=new LinkedHashMap<>();requestSpec.put("file",file.getCanonicalPath());requestSpec.put("engine",backend);Files.write(request,json.writeValueAsBytes(requestSpec));
  String shell=com.company.aicoding.office.OfficePowerShell.resolve("office32".equals(backend)||com.company.aicoding.office.OfficePowerShell.preferCompatibility()).getPath();Files.write(folder.resolve("launcher.txt"),("OS="+System.getProperty("os.name")+"; Java bits="+System.getProperty("sun.arch.data.model")+"; shell="+shell+"; engine="+backend).getBytes(StandardCharsets.UTF_8));process=new ProcessBuilder(shell,"-NoProfile","-NonInteractive","-STA","-WindowStyle","Hidden","-ExecutionPolicy","Bypass","-File",script.toString(),"-Request",request.toString()).redirectError(folder.resolve("host.log").toFile()).start();if(cancelled){process.destroy();throw new IOException("打开已取消");}input=new BufferedWriter(new OutputStreamWriter(process.getOutputStream(),StandardCharsets.UTF_8));Thread reader=new Thread(()->{try(BufferedReader in=new BufferedReader(new InputStreamReader(process.getInputStream(),StandardCharsets.UTF_8))){String line;while((line=in.readLine())!=null){Files.write(folder.resolve("adapter-output.log"),(line+System.lineSeparator()).getBytes(StandardCharsets.UTF_8),StandardOpenOption.CREATE,StandardOpenOption.APPEND);replies.offer(line);}}catch(IOException ignored){}finally{replies.offer("{\"ok\":false,\"error\":\"Office adapter closed\"}");}},"office-host-output");reader.setDaemon(true);reader.start();JsonNode ready;try{ready=next(15);}catch(Exception timeout){throw new IOException("Office/WPS未能在15秒内返回。请检查首次启动、权限或内网策略；诊断目录："+folder,timeout);}if(!ready.path("ok").asBoolean()){String error=ready.path("error").asText();Path hostLog=folder.resolve("host.log");if(Files.isRegularFile(hostLog)&&Files.size(hostLog)>0){String detail=new String(Files.readAllBytes(hostLog),StandardCharsets.UTF_8);error+="\n"+detail.substring(0,Math.min(1600,detail.length()));}throw new IOException(error+"\n"+com.company.aicoding.office.OfficePowerShell.explain(error)+"\n诊断目录："+folder);}long handle=ready.path("hwnd").asLong();if(handle!=0){Pointer root=User32.API.GetAncestor(Pointer.createConstant(handle),2);if(root!=null)handle=Pointer.nativeValue(root);}
  for(int attempt=0;attempt<30&&(handle==0||!User32.API.IsWindow(Pointer.createConstant(handle)));attempt++){handle=findDocumentWindow(file,folder.resolve("windows.log"),backend);if(handle==0)Thread.sleep(200);}
  if(handle==0)throw new IOException("未找到可嵌入的Office/WPS文档窗口；窗口诊断："+folder.resolve("windows.log"));String actual=windowProcess(Pointer.createConstant(handle));Files.write(folder.resolve("target-window.txt"),("process="+actual+"; title="+windowTitle(Pointer.createConstant(handle))).getBytes(StandardCharsets.UTF_8));if("office32".equals(backend)&&Arrays.asList("wps.exe","wpp.exe","et.exe").contains(actual))throw new IOException("请求Microsoft Office兼容模式，但COM入口返回了WPS（"+actual+"）。请核实Office2010注册及运行中的COM代理；或主动选择WPS原生编辑。诊断目录："+folder);return handle;
 }protected void done(){if(cancelled)return;starting=false;try{child=Pointer.createConstant(get());if(!surface.isDisplayable()||!User32.API.IsWindow(child))throw new IOException("Office窗口不可用");long style=Pointer.nativeValue(User32.API.GetWindowLongPtrW(child,-16));originalStyle=style;User32.API.SetWindowLongPtrW(child,-16,Pointer.createConstant((style&~0x80C40000L)|0x40000000L));Pointer parent=Native.getComponentPointer(surface);Native.setLastError(0);User32.API.SetParent(child,parent);int parentError=Native.getLastError();if(!parent.equals(User32.API.GetParent(child)))throw new IOException("系统未允许嵌入Office/WPS窗口（Win32错误码="+parentError+"），请核对两个程序是否使用相同权限运行");running=true;installFocusBridge();resizeChild();User32.API.ShowWindow(child,5);message.setText("本机Office原生编辑 · 保存和关闭前请结束编辑会话（试验性嵌入）");}catch(Exception ex){message.setText("无法嵌入Office，可使用基础编辑或外部打开");message.setToolTipText(reason(ex));shutdown(false);if(onFailure!=null)onFailure.accept(reason(ex));}}};opening.execute();}
 private void installFocusBridge(){
  removeFocusBridge();
  focusBridge=event->{
   if(!running||!(event instanceof MouseEvent)||event.getID()!=MouseEvent.MOUSE_PRESSED)return;
   Component target=((MouseEvent)event).getComponent();Window owner=SwingUtilities.getWindowAncestor(this);
   if(owner==null||SwingUtilities.getWindowAncestor(target)!=owner||SwingUtilities.isDescendingFrom(target,this))return;
   // Cross-process SetParent does not transfer native keyboard focus back to AWT.
   // Only reclaim focus on an explicit click outside Office, never during Office typing.
   Pointer window=Native.getComponentPointer(owner);User32.API.SetForegroundWindow(window);User32.API.SetFocus(window);
   target.requestFocusInWindow();
  };
  Toolkit.getDefaultToolkit().addAWTEventListener(focusBridge,AWTEvent.MOUSE_EVENT_MASK);
 }
 private void removeFocusBridge(){if(focusBridge!=null){Toolkit.getDefaultToolkit().removeAWTEventListener(focusBridge);focusBridge=null;}}
 @Override public void removeNotify(){removeFocusBridge();super.removeNotify();}
 private void resizeChild(){if(running&&child!=null)try{User32.API.MoveWindow(child,0,0,Math.max(100,surface.getWidth()),Math.max(100,surface.getHeight()),true);}catch(RuntimeException ignored){}}
 private JsonNode next(int seconds)throws Exception{String line=replies.poll(seconds,TimeUnit.SECONDS);if(line==null)throw new IOException("Office响应超时");return json.readTree(line);}
 private void command(String action)throws Exception{
  if(!commandLock.tryLock(3,TimeUnit.SECONDS))throw new IOException("Office正在处理上一请求，请稍后再试");
  try{if(input==null)throw new IOException("Office尚未就绪");long id=commandIds.incrementAndGet();input.write("{\"action\":\""+action+"\",\"id\":"+id+"}\n");input.flush();long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);
   while(true){long left=until-System.nanoTime();if(left<=0)throw new IOException("Office响应超过10秒");String line=replies.poll(left,TimeUnit.NANOSECONDS);if(line==null)throw new IOException("Office响应超时");JsonNode response=json.readTree(line);if(response.path("id").asLong(-1)!=id)continue;if(!response.path("ok").asBoolean())throw new IOException(response.path("error").asText());return;}
  }finally{commandLock.unlock();}
 }

 void save(){if(!running)return;new SwingWorker<Void,Void>(){protected Void doInBackground()throws Exception{command("save");return null;}protected void done(){try{get();message.setText("Office文件已保存");}catch(Exception ex){message.setText("Office保存失败，请检查文档中的提示");message.setToolTipText(reason(ex));}}}.execute();}
 boolean confirmClose(Component parent){
  if(starting){cancelOpening();return true;}if(!active())return true;
  int choice=JOptionPane.showOptionDialog(parent,"结束Office编辑会话前，是否保存文件？","Office编辑",JOptionPane.DEFAULT_OPTION,JOptionPane.QUESTION_MESSAGE,null,new String[]{"保存并关闭","放弃并关闭","取消"},"保存并关闭");if(choice<0||choice==2)return false;
  OfficeCloseProgress.Result result=OfficeCloseProgress.run(parent,"正在关闭Office",()->{command(choice==0?"save-close":"close");return null;});
  if(result.ok){running=false;removeFocusBridge();return true;}if(result.cancelled&&result.error==null)return false;
  String text=result.error==null?"未收到关闭确认":result.error.getMessage();if(JOptionPane.showConfirmDialog(parent,"Office未确认关闭："+text+"\n是否改为独立Office窗口，结束嵌入？请在独立窗口中保存或另存文档。","结束嵌入",JOptionPane.YES_NO_OPTION,JOptionPane.WARNING_MESSAGE)!=JOptionPane.YES_OPTION)return false;
  try{if(hostFolder!=null)Files.write(hostFolder.resolve("detach.flag"),new byte[]{1});if(child!=null&&User32.API.IsWindow(child)){User32.API.SetParent(child,null);User32.API.SetWindowLongPtrW(child,-16,Pointer.createConstant(originalStyle));User32.API.MoveWindow(child,100,100,950,700,true);User32.API.ShowWindow(child,5);}running=false;starting=false;removeFocusBridge();Thread release=new Thread(()->{try{if(input!=null)input.close();if(process!=null&&!process.waitFor(3,TimeUnit.SECONDS))process.destroy();}catch(Exception ignored){}},"office-detach-release");release.setDaemon(true);release.start();return true;}catch(Exception ex){JOptionPane.showMessageDialog(parent,ex.getMessage());return false;}
 }

 private void shutdown(boolean save){removeFocusBridge();Thread cleanup=new Thread(()->{try{if(input!=null)command(save?"save-close":"close");}catch(Exception ignored){}finally{running=false;if(process!=null&&process.isAlive())process.destroy();}},"office-host-close");cleanup.setDaemon(true);cleanup.start();}
 private static String reason(Exception ex){Throwable t=ex;while(t.getCause()!=null)t=t.getCause();return String.valueOf(t.getMessage());}
}

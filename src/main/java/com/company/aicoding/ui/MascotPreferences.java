package com.company.aicoding.ui;
import java.io.*;import java.nio.file.*;import java.util.*;import javax.swing.SwingUtilities;
/** Local appearance preference shared by all conversation workspaces. */
final class MascotPreferences {
 private static volatile boolean enabled=read();
 private static final Map<MascotComposer,Boolean> views=Collections.synchronizedMap(new WeakHashMap<MascotComposer,Boolean>());
 private static Path file(){return Paths.get(System.getProperty("user.home"),".ai-coding-client","appearance.properties");}
 private static boolean read(){Properties p=new Properties();try(InputStream in=Files.newInputStream(file())){p.load(in);}catch(IOException ignored){}return Boolean.parseBoolean(p.getProperty("mascot.enabled","true"));}
 static boolean enabled(){return enabled;}
 private static boolean detached;
 static boolean docked(){return enabled&&!detached;}
 static boolean detached(){return detached;}
 static boolean overDock(java.awt.Point screen) {
  if (!enabled) return false;
  synchronized (views) {
   for (MascotComposer view : views.keySet()) if (view != null && view.dockContains(screen)) return true;
  }
  return false;
 }
 static void setDetached(boolean value){detached=value;for(MascotComposer view:new ArrayList<>(views.keySet()))if(view!=null){view.setPetEnabled(docked());if(!value)view.returnToInput();}}
 static void register(MascotComposer view){views.put(view,Boolean.TRUE);view.setPetEnabled(docked());}
 static void save(boolean value)throws IOException{
  Path file=file();Files.createDirectories(file.getParent());Properties p=new Properties();try(InputStream in=Files.newInputStream(file)){p.load(in);}catch(IOException ignored){}p.setProperty("mascot.enabled",String.valueOf(value));Path temp=Files.createTempFile(file.getParent(),"appearance-",".tmp");
  try{try(OutputStream out=Files.newOutputStream(temp)){p.store(out,"Appearance");}Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING);}finally{Files.deleteIfExists(temp);}enabled=value;
  Runnable apply=()->{if(!value)DesktopMascot.returnToInput();java.util.List<MascotComposer> snapshot; synchronized(views){snapshot=new ArrayList<>(views.keySet());}for(MascotComposer view:snapshot)if(view!=null)view.setPetEnabled(docked());};if(SwingUtilities.isEventDispatchThread())apply.run();else SwingUtilities.invokeLater(apply);
 }
 private MascotPreferences(){}
}

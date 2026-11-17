package com.company.aicoding.office;
import com.sun.net.httpserver.*;import java.net.*;import java.nio.file.*;import java.io.*;import java.util.concurrent.*;
public class OnlineOfficeCloseReleaseTest {
 public static void main(String[] args)throws Exception{
  Path home=Files.createTempDirectory(Paths.get(args[0]),"online-close-");System.setProperty("user.home",home.toString());
  HttpServer server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);ExecutorService workers=Executors.newCachedThreadPool();server.setExecutor(workers);
  final int[] version={0};final boolean[] stall={false};String base="http://127.0.0.1:"+server.getAddress().getPort();
  server.createContext("/",e->{try{String path=e.getRequestURI().getPath();byte[] result;
   if(path.endsWith("/save")){if(stall[0]){try{Thread.sleep(20000);}catch(InterruptedException x){return;}}result=("{\"error\":4,\"version\":"+version[0]+"}").getBytes("UTF-8");}
   else if(path.equals("/api/sessions")){while(e.getRequestBody().read()!=-1){}result=("{\"id\":\"11111111-1111-1111-1111-111111111111\",\"editorUrl\":\""+base+"/editor/test\"}").getBytes("UTF-8");}
   else if(path.equals("/editor/test"))result=("<script src=\""+base+"/web-apps/apps/api/documents/api.js\"></script>").getBytes("UTF-8");
   else if(path.endsWith("/download"))result="PK-new-document".getBytes("UTF-8");
   else result=("{\"version\":"+version[0]+"}").getBytes("UTF-8");
   e.sendResponseHeaders(200,result.length);e.getResponseBody().write(result);
  }catch(IOException ignored){}finally{e.close();}});server.start();
  try{OnlineOffice.configure(base,"",true);Path file=home.resolve("test.docx");Files.write(file,"PK-original".getBytes("UTF-8"));OnlineOffice.Session session=OnlineOffice.open(file.toFile());version[0]=1;session.flush();if(!new String(Files.readAllBytes(file),"UTF-8").equals("PK-new-document"))throw new AssertionError("Save not synchronized");
   Files.write(file,"PK-user-edit".getBytes("UTF-8"));version[0]=2;if(!session.synchronize().contains("另存"))throw new AssertionError("Local change overwritten");
   stall[0]=true;long start=System.nanoTime();try{session.flush();throw new AssertionError("Slow save unexpectedly passed");}catch(IOException expected){}long ms=TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start);if(ms>8000)throw new AssertionError("Close request blocked "+ms+"ms");
   System.out.println("PASS: online save, local-conflict preservation, stalled close bounded to "+ms+"ms");
  }finally{server.stop(0);workers.shutdownNow();}
 }
}

package com.company.aicoding.ui;

import com.company.aicoding.office.OnlineOffice;
import com.sun.jna.platform.win32.Advapi32Util;
import com.sun.jna.platform.win32.WinReg;
import java.io.*;import java.net.URI;import java.nio.file.*;import java.util.*;import java.util.concurrent.TimeUnit;

/** Opens Office URLs directly in an installed modern browser; never changes defaults. */
public final class OfficeBrowser {
 private OfficeBrowser(){}
 static final class Candidate {final File file;final String name;final int rank;Candidate(File f,String n,int r){file=f;name=n;rank=r;}}
 static int rank(String path,String name){
  String text=(path+" "+name).toLowerCase(Locale.ROOT),exe=new File(path).getName().toLowerCase(Locale.ROOT);
  if(exe.equals("iexplore.exe")||exe.equals("microsoftedge.exe")||!exe.endsWith(".exe"))return -1;
  if(text.matches(".*(qianxin|qax|奇安信|奇安可信).*")&&exe.matches("(qaxbrowser|qaxbrowser64|qianxinbrowser|browser|chrome|qaxchrome|奇安信浏览器|奇安可信浏览器)\\.exe"))return 0;
  if(exe.equals("chrome.exe"))return 1;
  if(exe.equals("msedge.exe"))return 2;
  if(exe.equals("firefox.exe"))return 3;
  if(exe.matches("(chromium|360se|360chrome|qqbrowser|sogou|sogouexplorer|brave|vivaldi|opera)\\.exe"))return 4;
  return -1;
 }
 static String executable(String command){
  if(command==null)return "";String value=command.trim();
  if(value.startsWith("\"")){int end=value.indexOf('"',1);value=end<0?"":value.substring(1,end);}
  else{int end=value.toLowerCase(Locale.ROOT).indexOf(".exe");value=end<0?"":value.substring(0,end+4);}
  for(Map.Entry<String,String> env:System.getenv().entrySet())value=value.replace("%"+env.getKey()+"%",env.getValue());
  return value;
 }
 private static void add(Map<String,Candidate> choices,String command,String name){
  String path=executable(command);int priority=rank(path,name);File f=new File(path);
  if(priority<0||!f.isFile())return;String key=f.getAbsolutePath().toLowerCase(Locale.ROOT);Candidate previous=choices.get(key);
  if(previous==null||priority<previous.rank)choices.put(key,new Candidate(f,name.isEmpty()?f.getName():name,priority));
 }
 private static String value(WinReg.HKEY root,String key,String name){try{return Advapi32Util.registryGetStringValue(root,key,name);}catch(RuntimeException e){return "";}}
 static java.util.List<Candidate> discover(){
  Map<String,Candidate> choices=new LinkedHashMap<String,Candidate>();
  if(!System.getProperty("os.name","").toLowerCase(Locale.ROOT).contains("win"))return new ArrayList<Candidate>();
  for(WinReg.HKEY root:new WinReg.HKEY[]{WinReg.HKEY_CURRENT_USER,WinReg.HKEY_LOCAL_MACHINE}){
   for(String prefix:new String[]{"SOFTWARE\\","SOFTWARE\\WOW6432Node\\"}){
    String clients=prefix+"Clients\\StartMenuInternet";
    try{for(String entry:Advapi32Util.registryGetKeys(root,clients)){
     String key=clients+"\\"+entry,name=value(root,key,"")+" "+value(root,key+"\\Capabilities","ApplicationName");
     add(choices,value(root,key+"\\shell\\open\\command",""),name);
    }}catch(RuntimeException ignored){}
    String apps=prefix+"Microsoft\\Windows\\CurrentVersion\\App Paths";
    try{for(String app:Advapi32Util.registryGetKeys(root,apps))add(choices,value(root,apps+"\\"+app,""),app);}catch(RuntimeException ignored){}
   }
  }
  for(String env:new String[]{"ProgramFiles","ProgramFiles(x86)","LOCALAPPDATA"}){
   String root=System.getenv(env);if(root==null)continue;
   for(String relative:new String[]{"QiAnXin\\QAXBrowser\\Application\\qaxbrowser.exe","QAXBrowser\\Application\\QAXBrowser.exe","QiAnXin\\Browser\\Application\\chrome.exe","Google\\Chrome\\Application\\chrome.exe","Microsoft\\Edge\\Application\\msedge.exe","Mozilla Firefox\\firefox.exe","360\\360Chrome\\Chrome\\Application\\360chrome.exe"})add(choices,new File(root,relative).getPath(),relative);
   File[] qaxFolders=new File(root).listFiles(f->f.isDirectory()&&f.getName().toLowerCase(Locale.ROOT).matches(".*(qax|qianxin|奇安信|奇安可信).*"));
   if(qaxFolders!=null)for(File folder:qaxFolders)try(java.util.stream.Stream<Path> paths=Files.walk(folder.toPath(),5)){
    Iterator<Path> it=paths.limit(5000).iterator();while(it.hasNext()){File file=it.next().toFile();if(file.isFile()&&file.getName().toLowerCase(Locale.ROOT).matches("(qaxbrowser|qianxinbrowser|browser|chrome)\\.exe"))add(choices,file.getPath(),"奇安信浏览器");}
   }catch(IOException|RuntimeException ignored){}
  }
  java.util.List<Candidate> result=new ArrayList<Candidate>(choices.values());result.sort(Comparator.comparingInt(c->c.rank));return result;
 }
 public static String open(String url)throws IOException{
  URI uri=URI.create(url);if(!Arrays.asList("http","https").contains(uri.getScheme()))throw new IOException("不支持的文档地址");
  java.util.List<Candidate> candidates=discover();String configured=OnlineOffice.config().getProperty("browserPath","").trim();
  if(!configured.isEmpty()){
   File file=new File(configured);if(file.isFile()&&!file.getName().equalsIgnoreCase("iexplore.exe")&&!file.getName().equalsIgnoreCase("MicrosoftEdge.exe"))candidates.add(0,new Candidate(file,"指定浏览器",-1));
  }
  for(Candidate candidate:candidates)try{
   Process p=new ProcessBuilder(candidate.file.getAbsolutePath(),url).redirectOutput(new File("NUL")).redirectError(new File("NUL")).start();
   if(!p.waitFor(250,TimeUnit.MILLISECONDS)||p.exitValue()==0)return candidate.name;
  }catch(IOException ignored){}catch(InterruptedException e){Thread.currentThread().interrupt();throw new IOException("打开浏览器已中断",e);}
  throw new IOException("未找到可用的奇安信、Chrome、Edge或Firefox浏览器；可在文档服务设置中指定浏览器路径");
 }
}

package com.company.aicoding.account;
import java.nio.file.*;import java.nio.charset.StandardCharsets;import java.io.*;import java.util.*;import java.util.concurrent.TimeUnit;
/** Windows CurrentUser DPAPI. No saved plaintext and no password in process arguments. */
public final class RememberedCredential {
 private static Path path(){return Paths.get(System.getProperty("user.home"),".ai-coding-client","credential.properties");}
 private static Properties metadata(){Properties p=new Properties();try(InputStream in=Files.newInputStream(path())){p.load(in);}catch(IOException ignored){}return p;}
 public static boolean exists(String server,String user){Properties p=metadata();return server.equals(p.getProperty("server"))&&user.equals(p.getProperty("user"))&&p.containsKey("protected");}
 public static void clear()throws IOException{Files.deleteIfExists(path());}
 public static void save(String server,String user,char[] secret)throws IOException{byte[] raw=new String(secret).getBytes(StandardCharsets.UTF_8);try{String encoded=transform(Base64.getEncoder().encodeToString(raw),true);Properties p=new Properties();p.setProperty("server",server);p.setProperty("user",user);p.setProperty("protected",encoded);Files.createDirectories(path().getParent());Path tmp=Files.createTempFile(path().getParent(),"credential-",".tmp");try{try(OutputStream out=Files.newOutputStream(tmp)){p.store(out,"Windows CurrentUser DPAPI");}Files.move(tmp,path(),StandardCopyOption.REPLACE_EXISTING);}finally{Files.deleteIfExists(tmp);}}finally{Arrays.fill(raw,(byte)0);}}
 public static char[] load(String server,String user)throws IOException{if(!exists(server,user))throw new IOException("记住的密码与当前账号或服务不匹配，请重新输入");byte[] raw=Base64.getDecoder().decode(transform(metadata().getProperty("protected"),false));try{return new String(raw,StandardCharsets.UTF_8).toCharArray();}finally{Arrays.fill(raw,(byte)0);}}
 private static String transform(String value,boolean protect)throws IOException{
  if(!System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win"))throw new IOException("记住密码仅支持Windows当前用户加密");
  String action=protect?"Protect":"Unprotect";String script="$ErrorActionPreference='Stop';Add-Type -AssemblyName System.Security;$b=[Convert]::FromBase64String([Console]::ReadLine());$r=[Security.Cryptography.ProtectedData]::"+action+"($b,$null,[Security.Cryptography.DataProtectionScope]::CurrentUser);[Console]::WriteLine([Convert]::ToBase64String($r))";
  Process p=new ProcessBuilder(new File(System.getenv("WINDIR"),"System32/WindowsPowerShell/v1.0/powershell.exe").getPath(),"-NoProfile","-NonInteractive","-WindowStyle","Hidden","-Command",script).redirectError(new File("NUL")).start();
  try{try(Writer out=new OutputStreamWriter(p.getOutputStream(),StandardCharsets.US_ASCII)){out.write(value+"\n");}if(!p.waitFor(15,TimeUnit.SECONDS)){p.destroyForcibly();throw new IOException("Windows密码保护超时");}if(p.exitValue()!=0)throw new IOException("Windows密码保护不可用，请重新输入密码");try(BufferedReader in=new BufferedReader(new InputStreamReader(p.getInputStream(),StandardCharsets.US_ASCII))){String line=in.readLine();if(line==null||line.isEmpty())throw new IOException("Windows未返回密码保护结果");return line;}}catch(InterruptedException ex){p.destroyForcibly();Thread.currentThread().interrupt();throw new IOException("密码保护已中断",ex);}
 }
}

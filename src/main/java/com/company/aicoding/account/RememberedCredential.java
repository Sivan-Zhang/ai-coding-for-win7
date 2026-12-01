package com.company.aicoding.account;
import java.nio.file.*;import java.nio.charset.StandardCharsets;import java.io.*;import java.util.*;
import com.sun.jna.platform.win32.Crypt32Util;import com.sun.jna.platform.win32.WinCrypt;
/** Windows CurrentUser DPAPI. No saved plaintext and no password in process arguments. */
public final class RememberedCredential {
 private static Path path(){return Paths.get(System.getProperty("user.home"),".ai-coding-client","credential.properties");}
 private static Properties metadata(){Properties p=new Properties();try(InputStream in=Files.newInputStream(path())){p.load(in);}catch(IOException ignored){}return p;}
 public static boolean exists(String server,String user){Properties p=metadata();return server.equals(p.getProperty("server"))&&user.equals(p.getProperty("user"))&&p.containsKey("protected");}
 public static void clear()throws IOException{Files.deleteIfExists(path());}
 public static void save(String server,String user,char[] secret)throws IOException{byte[] raw=new String(secret).getBytes(StandardCharsets.UTF_8);try{String encoded=transform(Base64.getEncoder().encodeToString(raw),true);Properties p=new Properties();p.setProperty("server",server);p.setProperty("user",user);p.setProperty("protected",encoded);Files.createDirectories(path().getParent());Path tmp=Files.createTempFile(path().getParent(),"credential-",".tmp");try{try(OutputStream out=Files.newOutputStream(tmp)){p.store(out,"Windows CurrentUser DPAPI");}Files.move(tmp,path(),StandardCopyOption.REPLACE_EXISTING);}finally{Files.deleteIfExists(tmp);}}finally{Arrays.fill(raw,(byte)0);}}
 public static char[] load(String server,String user)throws IOException{if(!exists(server,user))throw new IOException("记住的密码与当前账号或服务不匹配，请重新输入");byte[] raw=Base64.getDecoder().decode(transform(metadata().getProperty("protected"),false));try{return new String(raw,StandardCharsets.UTF_8).toCharArray();}finally{Arrays.fill(raw,(byte)0);}}
 public static String protectText(String value)throws IOException {
  return transform(Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8)),true);
 }
 public static String unprotectText(String value)throws IOException {
  return new String(Base64.getDecoder().decode(transform(value,false)),StandardCharsets.UTF_8);
 }
 private static String transform(String value,boolean protect)throws IOException{
  if(!System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win"))throw new IOException("当前系统暂不支持保存登录信息");
  byte[] input=Base64.getDecoder().decode(value),output=null;
  try{output=protect?Crypt32Util.cryptProtectData(input,WinCrypt.CRYPTPROTECT_UI_FORBIDDEN):Crypt32Util.cryptUnprotectData(input,WinCrypt.CRYPTPROTECT_UI_FORBIDDEN);return Base64.getEncoder().encodeToString(output);}
  catch(RuntimeException|LinkageError ex){throw new IOException(protect?"本机暂时无法保存登录信息":"保存的登录信息已失效，请重新输入密码",ex);}
  finally{Arrays.fill(input,(byte)0);if(output!=null)Arrays.fill(output,(byte)0);}
 }
}

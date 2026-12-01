package com.company.aicoding.market;
import com.fasterxml.jackson.databind.*;import com.company.aicoding.update.UpdateManifest;import java.io.*;import java.nio.charset.StandardCharsets;import java.nio.file.*;import java.security.*;import java.util.*;
public final class PluginManifest {
 @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY) public String purpose="";
 public boolean manualDownload(){return "manual-download".equals(capability)&&"".equals(signature);}
 public static PluginManifest parseCatalog(byte[] bytes)throws IOException{
  if(bytes.length>32000)throw new IOException("插件清单过大");
  PluginManifest manifest=new ObjectMapper().readValue(bytes,PluginManifest.class);
  if(!manifest.manualDownload())return parse(bytes);
  manifest.validate();
  if(manifest.automatic||!"installer".equals(manifest.type)||!manifest.arguments.isEmpty()
     ||!manifest.id.startsWith("manual-")||manifest.purpose==null||manifest.purpose.length()>300)
   throw new IOException("手动下载条目无效");
  return manifest;
 }
 public String id,name,version,platform,capability,file,sha256,type="zip",entry="",signature="";public long size;public boolean automatic;public List<String> arguments=new ArrayList<>();
 public void validate()throws IOException{if(id==null||!id.matches("[a-z0-9][a-z0-9.-]{0,59}")||id.contains("..")||version==null||!version.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,39}")||version.contains("..")||name==null||name.trim().isEmpty()||name.length()>100||name.chars().anyMatch(Character::isISOControl)||!Arrays.asList("win7-x64","windows-x64","linux-x64").contains(platform)||capability==null||!capability.matches("[a-z0-9-]{1,50}")||file==null||!file.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,120}\\.(zip|exe)")||file.contains("..")||size<1||size>512L*1024*1024||sha256==null||!sha256.matches("[a-f0-9]{64}")||!Arrays.asList("zip","installer").contains(type)||entry==null||entry.length()>200||entry.startsWith("/")||entry.contains("\\")||entry.contains(":")||Arrays.asList(entry.split("/")).contains("..")||arguments==null||arguments.size()>20)throw new IOException("插件清单字段无效");if(type.equals("zip")&&entry.isEmpty())throw new IOException("ZIP环境必须指定入口文件");if(type.equals("installer")&&!file.endsWith(".exe")||type.equals("zip")&&!file.endsWith(".zip"))throw new IOException("插件包类型不匹配");for(String arg:arguments)if(arg==null||arg.length()>300||arg.indexOf(0)>=0)throw new IOException("安装参数无效");}
 public byte[] canonical()throws IOException{validate();return ("CODEWISE_PLUGIN_V1\n"+id+"\n"+name+"\n"+version+"\n"+platform+"\n"+capability+"\n"+file+"\n"+size+"\n"+sha256+"\n"+type+"\n"+entry+"\n"+automatic+"\n"+new ObjectMapper().writeValueAsString(arguments)).getBytes(StandardCharsets.UTF_8);}
 public byte[] json()throws IOException{return new ObjectMapper().writerWithDefaultPrettyPrinter().writeValueAsBytes(this);}
 public static PluginManifest parse(byte[] bytes)throws IOException{if(bytes.length>32000)throw new IOException("插件清单过大");try{PluginManifest p=new ObjectMapper().readValue(bytes,PluginManifest.class);if(!verifySignature(p,UpdateManifest.publicKey())&&!verifyMarketSignature(p))throw new IOException("插件签名不匹配");return p;}catch(IOException e){throw e;}catch(Exception e){throw new IOException("插件签名或字段无效",e);}}
 private static boolean verifySignature(PluginManifest p,PublicKey key)throws Exception{
  Signature verifier=Signature.getInstance("SHA256withRSA");
  verifier.initVerify(key);
  verifier.update(p.canonical());
  try{return verifier.verify(Base64.getDecoder().decode(p.signature));}
  catch(SignatureException ex){return false;}
 }
 private static boolean verifyMarketSignature(PluginManifest p)throws Exception{
  String file=System.getProperty("codewise.marketPublicKey",System.getenv("CODEWISE_MARKET_PUBLIC_KEY"));
  byte[] encoded;
  if(file!=null&&!file.trim().isEmpty()){
   encoded=Files.readAllBytes(Paths.get(file));
  }else{
   try(InputStream input=PluginManifest.class.getResourceAsStream("/market-public-key.der")){
    if(input==null)return false;
    ByteArrayOutputStream bytes=new ByteArrayOutputStream();
    byte[] buffer=new byte[1024];
    for(int count;(count=input.read(buffer))!=-1;)bytes.write(buffer,0,count);
    encoded=bytes.toByteArray();
   }
  }
  PublicKey key=KeyFactory.getInstance("RSA").generatePublic(
    new java.security.spec.X509EncodedKeySpec(encoded));
  return verifySignature(p,key);
 }
 public void verify(Path path)throws IOException{if(Files.size(path)!=size||!sha256.equals(UpdateManifest.hash(path)))throw new IOException("插件大小或SHA256不匹配");}
}

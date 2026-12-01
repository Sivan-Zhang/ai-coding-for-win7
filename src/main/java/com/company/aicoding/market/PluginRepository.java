package com.company.aicoding.market;
import java.io.*;import java.nio.file.*;import java.util.*;import com.fasterxml.jackson.databind.*;import com.fasterxml.jackson.databind.node.*;import com.sun.net.httpserver.*;
public final class PluginRepository{
 private final Path root;public PluginRepository(Path root){this.root=root.toAbsolutePath().normalize();}
 private Path folder(PluginManifest p){return root.resolve(p.id).resolve(p.version+"-"+p.platform);}
 public void publish(InputStream input,byte[] manifest)throws IOException{
  PluginManifest metadata=PluginManifest.parse(manifest);
  Path temporary=receive(input,metadata.size);
  try{
   metadata.verify(temporary);
   commit(temporary,metadata,manifest);
  }finally{Files.deleteIfExists(temporary);}
 }

 public PluginManifest publishSoftware(InputStream input, byte[] fields) throws IOException {
  JsonNode form = new ObjectMapper().readTree(fields);
  String name = form.path("name").asText().trim();
  String purpose = form.path("purpose").asText().trim();
  if (!name.toLowerCase(Locale.ROOT).endsWith(".exe") || purpose.length() > 300) {
   throw new IOException("请选择 EXE 文件，软件用途最多 300 字。");
  }
  PluginManifest metadata = new PluginManifest();
  metadata.id = "manual-" + UUID.randomUUID();
  metadata.name = name;
  metadata.purpose = purpose;
  metadata.version = "1";
  metadata.platform = "win7-x64";
  metadata.capability = "manual-download";
  metadata.file = "installer.exe";
  metadata.type = "installer";
  metadata.size = form.path("size").asLong();
  metadata.sha256 = String.join("", Collections.nCopies(64, "0"));
  metadata.validate();
  Path temporary = receive(input, metadata.size);
  try {
   if (Files.size(temporary) != metadata.size) throw new IOException("上传文件大小不完整");
   try (InputStream bytes = Files.newInputStream(temporary)) {
    if (bytes.read() != 'M' || bytes.read() != 'Z') throw new IOException("文件不是 Windows EXE");
   }
   metadata.sha256 = com.company.aicoding.update.UpdateManifest.hash(temporary);
   commit(temporary, metadata, metadata.json());
   return metadata;
  } finally {
   Files.deleteIfExists(temporary);
  }
 }

 private Path receive(InputStream input,long limit)throws IOException{
  Files.createDirectories(root);
  Path temporary=Files.createTempFile(root,"plugin-",".part");
  try{
   try(OutputStream output=Files.newOutputStream(temporary)){
    byte[] buffer=new byte[65536];
    long total=0;
    for(int count;(count=input.read(buffer))!=-1;){
     total+=count;
     if(total>limit)throw new IOException("软件包超过声明大小");
     output.write(buffer,0,count);
    }
   }
   return temporary;
  }catch(IOException ex){
   Files.deleteIfExists(temporary);
   throw ex;
  }
 }

 private synchronized void commit(Path temporary,PluginManifest metadata,byte[] manifest)throws IOException{
  Path target=folder(metadata);
  if(Files.exists(target)){
   PluginManifest old=PluginManifest.parse(Files.readAllBytes(target.resolve("plugin.json")));
   if(!Arrays.equals(old.canonical(),metadata.canonical()))throw new IOException("该版本已存在，请提高版本号或先下架");
   return;
  }
  Files.createDirectories(target.getParent());
  Path stage=Files.createTempDirectory(root,"stage-");
  try{
   Files.move(temporary,stage.resolve(metadata.file));
   Files.write(stage.resolve("plugin.json"),manifest);
   Files.move(stage,target);
  }finally{
   if(Files.exists(stage)){
    Files.deleteIfExists(stage.resolve(metadata.file));
    Files.deleteIfExists(stage.resolve("plugin.json"));
    Files.deleteIfExists(stage);
   }
  }
 }
 public synchronized byte[] catalog()throws IOException{return catalog(false);}
 public synchronized byte[] catalog(boolean includeManual)throws IOException{ArrayNode result=new ObjectMapper().createArrayNode();if(Files.isDirectory(root))try(java.util.stream.Stream<Path> paths=Files.walk(root,3)){Iterator<Path> it=paths.filter(p->p.getFileName().toString().equals("plugin.json")).iterator();while(it.hasNext()){if(result.size()>=500)break;Path p=it.next();PluginManifest manifest=PluginManifest.parseCatalog(Files.readAllBytes(p));if(!includeManual&&manifest.manualDownload())continue;result.add(new ObjectMapper().readTree(manifest.json()));}}return new ObjectMapper().writeValueAsBytes(result);}
 public synchronized void remove(String id,String version,String platform)throws IOException{PluginManifest chosen=null;JsonNode list=new ObjectMapper().readTree(catalog(true));for(JsonNode n:list){PluginManifest p=PluginManifest.parseCatalog(new ObjectMapper().writeValueAsBytes(n));if(p.id.equals(id)&&p.version.equals(version)&&p.platform.equals(platform))chosen=p;}if(chosen==null)throw new IOException("插件不存在");Path dir=folder(chosen);Files.deleteIfExists(dir.resolve("plugin.json"));Files.deleteIfExists(dir.resolve(chosen.file));Files.deleteIfExists(dir);}
 public void download(HttpExchange exchange,String path)throws IOException{String[] parts=path.split("/");if(parts.length!=3||!parts[0].matches("[a-z0-9][a-z0-9.-]{0,59}")||parts[0].contains("..")||!parts[1].matches("[A-Za-z0-9._-]{1,80}")||parts[1].contains("..")||parts[2].contains("..")||!parts[2].matches("[A-Za-z0-9][A-Za-z0-9._-]{0,120}\\.(zip|exe)"))throw new IOException("插件路径无效");Path file=root.resolve(path).normalize();if(!file.startsWith(root)||!Files.isRegularFile(file)||Files.isSymbolicLink(file)||!file.toRealPath().startsWith(root.toRealPath()))throw new IOException("插件包不存在");exchange.getResponseHeaders().set("Content-Type","application/octet-stream");exchange.sendResponseHeaders(200,Files.size(file));try(OutputStream out=exchange.getResponseBody()){Files.copy(file,out);}}
}

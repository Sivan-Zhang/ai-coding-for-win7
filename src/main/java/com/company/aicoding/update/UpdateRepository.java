package com.company.aicoding.update;
import com.sun.net.httpserver.HttpExchange;import java.io.*;import java.nio.file.*;import java.security.PublicKey;import java.util.Base64;import java.util.concurrent.Semaphore;
public final class UpdateRepository {
 private final Path root;private final PublicKey key;private final Semaphore downloads=new Semaphore(2);
 public UpdateRepository(Path root){this(root,null);}
 public UpdateRepository(Path root,PublicKey key){this.root=root.toAbsolutePath().normalize();this.key=key;}
 private PublicKey key()throws IOException{return key==null?UpdateManifest.publicKey():key;}
 public byte[] latest()throws IOException{Path file=root.resolve("latest.json");if(!Files.isRegularFile(file))return null;byte[] bytes=Files.readAllBytes(file);UpdateManifest.parse(bytes,key());return bytes;}
 public synchronized UpdateManifest preflight(byte[] manifest)throws IOException{
  UpdateManifest m=UpdateManifest.parse(manifest,key());Files.createDirectories(root);
  if(!Files.isWritable(root))throw new IOException("更新目录不可写，请检查后台服务用户权限");
  byte[] old=latest();if(old!=null){UpdateManifest current=UpdateManifest.parse(old,key());
   if(current.build==m.build)throw new IOException("构建 "+m.build+" 已经发布，无需重复上传；刷新页面确认当前发布版本");
   if(current.build>m.build)throw new IOException("当前已有更高构建 "+current.build+"，不能发布旧构建 "+m.build);
  }
  if(Files.exists(root.resolve(m.file)))throw new IOException("同名更新文件已存在，请联系发布人员检查上次上传结果");
  return m;
 }
 public void download(HttpExchange exchange,String name)throws IOException{
  if(!name.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,120}\\.exe")||name.contains("..")){exchange.sendResponseHeaders(400,-1);return;}Path path=root.resolve(name);if(Files.isSymbolicLink(path)||!Files.isRegularFile(path)){exchange.sendResponseHeaders(404,-1);return;}
  if(!downloads.tryAcquire()){exchange.getResponseHeaders().set("Retry-After","15");exchange.sendResponseHeaders(429,-1);return;}
  try{exchange.getResponseHeaders().set("Content-Type","application/octet-stream");exchange.sendResponseHeaders(200,Files.size(path));try(InputStream in=Files.newInputStream(path);OutputStream out=exchange.getResponseBody()){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}}finally{downloads.release();}
 }
 public synchronized void publish(InputStream body,byte[] manifest)throws IOException{
  UpdateManifest m=preflight(manifest);
  Path temp=Files.createTempFile(root,"upload-",".part");try{try(OutputStream out=Files.newOutputStream(temp)){byte[] b=new byte[65536];long count=0;int n;while((n=body.read(b))!=-1){count+=n;if(count>m.size)throw new IOException("上传大小超过清单");out.write(b,0,n);}}m.verifyPackage(temp);Path target=root.resolve(m.file);if(Files.exists(target))throw new IOException("发布文件已存在，请使用新的构建编号和文件名");Files.move(temp,target);Path json=Files.createTempFile(root,"manifest-",".tmp");try{Files.write(json,manifest);try{Files.move(json,root.resolve("latest.json"),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException e){Files.move(json,root.resolve("latest.json"),StandardCopyOption.REPLACE_EXISTING);}}finally{Files.deleteIfExists(json);}}finally{Files.deleteIfExists(temp);}
 }
}

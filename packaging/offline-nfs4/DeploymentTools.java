import com.company.aicoding.update.*;
import java.io.*;import java.net.*;import java.nio.file.*;
public final class DeploymentTools {
 static UpdateManifest manifest(Path path)throws Exception{return UpdateManifest.parse(Files.readAllBytes(path),UpdateManifest.publicKey());}
 static byte[] get(String address,int limit)throws Exception{
  HttpURLConnection c=(HttpURLConnection)new URL(address).openConnection();c.setConnectTimeout(4000);c.setReadTimeout(10000);c.setInstanceFollowRedirects(false);
  try{if(c.getResponseCode()!=200)throw new IOException(address+" HTTP "+c.getResponseCode());try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(out.size()+n>limit)throw new IOException("Response too large");out.write(b,0,n);}return out.toByteArray();}}finally{c.disconnect();}
 }
 public static void main(String[] a)throws Exception{
  if(a.length==3&&a[0].equals("verify-release")){UpdateManifest m=manifest(Paths.get(a[1]));m.verifyPackage(Paths.get(a[2]));System.out.println("Verified signed release: "+m.version+" build="+m.build+" bytes="+m.size);return;}
  if(a.length==4&&a[0].equals("seed")){
   Path root=Paths.get(a[1]);byte[] bytes=Files.readAllBytes(Paths.get(a[2]));UpdateManifest m=UpdateManifest.parse(bytes,UpdateManifest.publicKey());m.verifyPackage(Paths.get(a[3]));UpdateRepository repo=new UpdateRepository(root);byte[] old=repo.latest();
   if(old!=null){UpdateManifest previous=UpdateManifest.parse(old,UpdateManifest.publicKey());if(previous.build>m.build){System.out.println("Kept newer existing release: "+previous.version);return;}if(previous.build==m.build){if(!previous.sha256.equals(m.sha256))throw new IOException("Existing build has different bytes");previous.verifyPackage(root.resolve(previous.file));System.out.println("Release already installed and verified");return;}}
   try(InputStream in=Files.newInputStream(Paths.get(a[3]))){repo.publish(in,bytes);}System.out.println("Published "+m.version+" build="+m.build);return;
  }
  if(a.length==2&&a[0].equals("http")){String text=new String(get(a[1],1000000),"UTF-8");if(a[1].endsWith("/healthcheck")&&!text.trim().equals("true"))throw new IOException("Office not ready");System.out.println("OK: "+a[1]);return;}
  if(a.length==2&&a[0].equals("check-update")){UpdateManifest m=UpdateManifest.parse(get(a[1]+"/api/updates/latest?platform=windows-x86_64&channel=stable",32000),UpdateManifest.publicKey());System.out.println("Signed server release: "+m.version+" build="+m.build+" bytes="+m.size);return;}
  throw new IllegalArgumentException("verify-release manifest exe | seed repo manifest exe | http URL | check-update BASE_URL");
 }
}

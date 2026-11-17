package com.company.aicoding.market;
import com.company.aicoding.office.*;
import com.company.aicoding.update.UpdateManifest;
import com.fasterxml.jackson.databind.*;
import java.io.*;import java.nio.file.*;import java.security.*;import java.security.spec.*;import java.util.*;import java.util.zip.*;
public final class MarketOfficeReleaseTest {
 interface Checked {void run()throws Exception;}
 static void rejected(Checked op)throws Exception{try{op.run();}catch(IOException good){return;}throw new AssertionError("Invalid input accepted");}
 static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 static void sign(PluginManifest p,PrivateKey key)throws Exception{Signature s=Signature.getInstance("SHA256withRSA");s.initSign(key);s.update(p.canonical());p.signature=Base64.getEncoder().encodeToString(s.sign());}
 public static void main(String[] args)throws Exception {
  Path home=Files.createTempDirectory(Paths.get(args[1]),"market-office-");System.setProperty("user.home",home.toString());
  PrivateKey key=KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(Files.readAllBytes(Paths.get(args[0]))));
  Path archive=home.resolve("demo.zip");try(ZipOutputStream z=new ZipOutputStream(Files.newOutputStream(archive))){z.putNextEntry(new ZipEntry("bin/demo.txt"));z.write("test".getBytes("UTF-8"));z.closeEntry();}
  PluginManifest p=new PluginManifest();p.id="test-tool";p.name="Test";p.version="1.0";p.platform="win7-x64";p.capability="test-tool";p.file="demo.zip";p.size=Files.size(archive);p.sha256=UpdateManifest.hash(archive);p.entry="bin/demo.txt";sign(p,key);
  PluginManifest.parse(p.json());PluginRepository repo=new PluginRepository(home.resolve("repo"));try(InputStream in=Files.newInputStream(archive)){repo.publish(in,p.json());}
  check(new ObjectMapper().readTree(repo.catalog()).size()==1,"Catalog missing");try(InputStream in=Files.newInputStream(archive)){repo.publish(in,p.json());}
  byte[] changed=p.json();p.name="Tampered";rejected(()->PluginManifest.parse(p.json()));p.name="Test";
  rejected(()->repo.publish(new ByteArrayInputStream(new byte[]{1}),changed));
  Path unpack=Files.createDirectory(home.resolve("unpack"));PluginManager.extract(archive,unpack);check(Files.isRegularFile(unpack.resolve("bin/demo.txt")),"ZIP entry missing");
  Path bad=home.resolve("bad.zip");try(ZipOutputStream z=new ZipOutputStream(Files.newOutputStream(bad))){z.putNextEntry(new ZipEntry("../escaped.txt"));z.write(1);z.closeEntry();}
  rejected(()->PluginManager.extract(bad,Files.createDirectory(home.resolve("bad-unpack"))));check(!Files.exists(home.resolve("escaped.txt")),"ZIP escaped root");
  check(PluginManager.compareVersions("1.10","1.9")>0,"Version ordering");check(!PluginManager.automatic(),"Automatic install unexpectedly enabled");check(PluginManager.ensure("test-tool").contains("未开启"),"Automatic guard missing");
  repo.remove(p.id,p.version,p.platform);check(new ObjectMapper().readTree(repo.catalog()).size()==0,"Remove failed");
  OfficeTools tools=new OfficeTools();File original=home.resolve("original.docx").toFile();tools.write(home.toFile(),original,"{\"create\":true,\"operations\":[{\"op\":\"paragraph\",\"text\":\"Original\"}]}");String hash=OfficeEditSession.hash(original);
  String result=tools.write(home.toFile(),original,"{\"operations\":[{\"op\":\"paragraph\",\"text\":\"Added\"}]}");check(hash.equals(OfficeEditSession.hash(original)),"Original changed during default edit");
  long copies;try(java.util.stream.Stream<Path> f=Files.list(home)){copies=f.filter(x->x.getFileName().toString().contains("-智码副本-")).count();}check(copies==1,"Working copy missing: "+result);
  tools.write(home.toFile(),original,"{\"inPlace\":true,\"operations\":[{\"op\":\"paragraph\",\"text\":\"Explicit\"}]}");check(!hash.equals(OfficeEditSession.hash(original)),"Explicit edit not applied");
  boolean backup;try(java.util.stream.Stream<Path> f=Files.walk(home)){backup=f.filter(Files::isRegularFile).anyMatch(x->{try{return hash.equals(OfficeEditSession.hash(x.toFile()));}catch(IOException e){return false;}});}check(backup,"Original backup missing");
  Class<?> c=Class.forName("com.company.aicoding.config.AppConfig");java.lang.reflect.Method migration=c.getDeclaredMethod("migrateInternalUrl",String.class);migration.setAccessible(true);
  check("http://20.14.3.131:12000/v1".equals(migration.invoke(null,"http://20.14.3.131/v1")),"Default migration failed");check("https://custom.example/v1".equals(migration.invoke(null,"https://custom.example/v1")),"Custom URL overwritten");
  System.out.println("PASS: signed catalog, tamper/hash rejection, ZIP containment, auto-install guard, version ordering, Word working copy and backup, URL migration");
 }
}

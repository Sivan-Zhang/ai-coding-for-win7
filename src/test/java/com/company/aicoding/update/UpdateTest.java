package com.company.aicoding.update;

import org.junit.*;
import org.junit.rules.TemporaryFolder;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.io.*;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import static org.junit.Assert.*;

public class UpdateTest {
 @Rule public TemporaryFolder folder=new TemporaryFolder();
 private KeyPair keys; private Path exe; private UpdateManifest manifest;
 @Before public void setup()throws Exception{
  KeyPairGenerator generator=KeyPairGenerator.getInstance("RSA");generator.initialize(2048);keys=generator.generateKeyPair();
  exe=folder.newFile("new.exe").toPath();Files.write(exe,new byte[]{'M','Z',0,1,2,3});
  manifest=new UpdateManifest();manifest.version="1.9.2";manifest.build=BuildInfo.BUILD+1;manifest.platform=BuildInfo.PLATFORM;manifest.channel=BuildInfo.CHANNEL;manifest.file="codewise-next.exe";manifest.size=Files.size(exe);manifest.sha256=UpdateManifest.hash(exe);manifest.notes="更新测试";sign();
 }
 private void sign()throws Exception{Signature signer=Signature.getInstance("SHA256withRSA");signer.initSign(keys.getPrivate());signer.update(manifest.canonical());manifest.signature=Base64.getEncoder().encodeToString(signer.sign());}
 private interface Checked {void run()throws Exception;}
 private void rejects(Checked action)throws Exception{try{action.run();fail("Expected update rejection");}catch(IOException expected){}}
 @Test public void acceptsSignedReleaseAndRejectsModifiedNotes()throws Exception{
  assertEquals(manifest.build,UpdateManifest.parse(manifest.json(),keys.getPublic()).build);
  manifest.notes="被修改";rejects(()->UpdateManifest.parse(manifest.json(),keys.getPublic()));
 }
 @Test public void rejectsTraversalAndWrongPlatformEvenIfSigned()throws Exception{
  manifest.file="../bad.exe";sign();rejects(()->UpdateManifest.parse(manifest.json(),keys.getPublic()));
  manifest.file="good.exe";manifest.platform="linux";sign();rejects(()->UpdateManifest.parse(manifest.json(),keys.getPublic()));
 }
 @Test public void verifiesActualFileBytes()throws Exception{
  manifest.verifyPackage(exe);Files.write(exe,new byte[]{'M','Z',0,1,2,4});rejects(()->manifest.verifyPackage(exe));
 }
 @Test public void publishesOnlyVerifiedAndMonotonicVersions()throws Exception{
  Path root=folder.newFolder("repository").toPath();UpdateRepository repo=new UpdateRepository(root,keys.getPublic());assertNull(repo.latest());
  repo.publish(Files.newInputStream(exe),manifest.json());assertNotNull(repo.latest());assertTrue(Files.exists(root.resolve(manifest.file)));
  rejects(()->repo.publish(Files.newInputStream(exe),manifest.json()));
  manifest.build++;manifest.file="second.exe";sign();rejects(()->repo.publish(new ByteArrayInputStream(new byte[]{'M','Z'}),manifest.json()));
  assertFalse(Files.exists(root.resolve(manifest.file)));assertEquals(BuildInfo.BUILD+1,UpdateManifest.parse(repo.latest(),keys.getPublic()).build);
  try(java.util.stream.Stream<Path> paths=Files.list(root)){assertEquals(2,paths.count());}
 }
 @Test public void downloadsVerifiedPackageAndRejectsCorruption()throws Exception{
  HttpServer server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);final byte[][] body={Files.readAllBytes(exe)};
  server.createContext("/api/updates/latest",e->{byte[] bytes=manifest.json();e.sendResponseHeaders(200,bytes.length);try(OutputStream out=e.getResponseBody()){out.write(bytes);}});
  server.createContext("/api/updates/packages/",e->{e.sendResponseHeaders(200,body[0].length);try(OutputStream out=e.getResponseBody()){out.write(body[0]);}});server.start();
  try{UpdateClient client=new UpdateClient("http://127.0.0.1:"+server.getAddress().getPort(),keys.getPublic());assertNotNull(client.check());Path download=folder.newFolder("download").toPath();Path path=client.download(manifest,download,p->{});manifest.verifyPackage(path);Files.delete(path);body[0]=new byte[]{'M','Z',0,1,2,9};rejects(()->client.download(manifest,download,p->{}));assertFalse(Files.exists(path));try(java.util.stream.Stream<Path> files=Files.list(download)){assertFalse(files.anyMatch(p->p.toString().endsWith(".part")));}
  manifest.build=BuildInfo.BUILD;sign();assertNull(client.check());manifest.build++;sign();manifest.notes="tamper";rejects(()->client.check());
  }finally{server.stop(0);}
 }
 @Test public void doesNotFollowRedirects()throws Exception{
  HttpServer server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);server.createContext("/api/updates/latest",e->{e.getResponseHeaders().set("Location","http://127.0.0.1:1/other");e.sendResponseHeaders(302,-1);e.close();});server.start();
  try{rejects(()->new UpdateClient("http://127.0.0.1:"+server.getAddress().getPort(),keys.getPublic()).check());}finally{server.stop(0);}
 }
 @Test public void bundledTrustKeyAndBuildMetadataAreAvailable()throws Exception{assertNotNull(UpdateManifest.publicKey());assertTrue(BuildInfo.BUILD>0);}
 @Test public void installerTypeIsCoveredBySignature()throws Exception{manifest.packageType="installer";sign();assertEquals("installer",UpdateManifest.parse(manifest.json(),keys.getPublic()).packageType);manifest.packageType="portable";rejects(()->UpdateManifest.parse(manifest.json(),keys.getPublic()));}
}

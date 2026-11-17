package com.company.aicoding.office;
import java.io.*;import java.nio.file.*;import java.text.SimpleDateFormat;import java.util.*;
/** Original documents remain intact; edits go to an explicitly named working copy. */
public final class OfficeSafety {
 public static File workingCopy(File original)throws IOException{
  File file=original.getCanonicalFile();if(!file.isFile())throw new IOException("文档不存在："+file.getName());if(file.getName().contains("-智码副本-"))return file;
  String name=file.getName();int dot=name.lastIndexOf('.');String stem=dot<0?name:name.substring(0,dot),ext=dot<0?"":name.substring(dot);String tag=new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date());
  for(int i=0;i<100;i++){Path target=file.toPath().resolveSibling(stem+"-智码副本-"+tag+(i==0?"":"-"+i)+ext);try{Files.copy(file.toPath(),target);if(!OfficeEditSession.hash(file).equals(OfficeEditSession.hash(target.toFile()))){Files.deleteIfExists(target);throw new IOException("原文档在创建副本期间发生变化，请重试");}return target.toFile();}catch(FileAlreadyExistsException occupied){}}
  throw new IOException("无法创建文档副本");
 }
 public static Path backup(File original)throws IOException{Path dir=original.getCanonicalFile().toPath().getParent().resolve(".codewise-office-backups");if(Files.isSymbolicLink(dir))throw new IOException("备份目录异常");Files.createDirectories(dir);Path target=dir.resolve(UUID.randomUUID()+"-"+original.getName());Files.copy(original.toPath(),target);return target;}
 private OfficeSafety(){}
}

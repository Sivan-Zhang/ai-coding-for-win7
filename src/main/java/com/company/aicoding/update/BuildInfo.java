package com.company.aicoding.update;
import java.io.*;import java.util.Properties;
public final class BuildInfo {
 private static final Properties VALUES=new Properties();static{try(InputStream in=BuildInfo.class.getResourceAsStream("/release.properties")){if(in!=null)VALUES.load(in);}catch(IOException ignored){}}
 public static final String VERSION=VALUES.getProperty("version","1.10.5");
 public static final long BUILD=Long.parseLong(VALUES.getProperty("build","2026111107"));
 public static final String PLATFORM="windows-x86_64",CHANNEL="stable";
 private BuildInfo(){}
}

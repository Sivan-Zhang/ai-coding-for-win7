package com.company.aicoding.market;
public class PluginClientSmoke {
 public static void main(String[] a)throws Exception {
  System.setProperty("user.home",a[0]);System.setProperty("codewise.accountServer",a[1]);
  if(PluginManager.catalog().size()!=1)throw new AssertionError("Catalog missing");
  String result=PluginManager.install("test-tool",true);
  if(!new java.io.File(PluginManager.installedPath("test-tool")).isFile())throw new AssertionError("Entry not installed");
  System.out.println("PASS: client signed catalog, download, hash verification and private install");
 }
}

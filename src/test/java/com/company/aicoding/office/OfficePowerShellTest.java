package com.company.aicoding.office;
import org.junit.Test;
import static org.junit.Assert.*;
public class OfficePowerShellTest {
 @Test public void compatibilityModeAndErrorsAreExplicit(){
  String os=System.getProperty("os.name");try{System.setProperty("os.name","Windows 7");assertTrue(OfficePowerShell.preferCompatibility());System.setProperty("os.name","Windows 11");assertFalse(OfficePowerShell.preferCompatibility());}finally{System.setProperty("os.name",os);}
  assertTrue(OfficePowerShell.explain("HRESULT=80040154").contains("未注册"));assertTrue(OfficePowerShell.explain("80070005").contains("权限"));
  assertTrue(OfficePowerShell.resolve(true).getName().equals("powershell.exe"));
 }
}

package com.company.aicoding.database;
import com.company.aicoding.config.AppConfig;
import org.junit.*;
import java.util.Properties;
import static org.junit.Assert.*;
public class DatabaseRoleTest {
    @Rule public org.junit.rules.TemporaryFolder folder=new org.junit.rules.TemporaryFolder();
    @Test public void mapsOracleRolesWithoutChangingCredentials()throws Exception{
        for(String role:new String[]{"NORMAL","SYSDBA","SYSOPER"}){
            Properties p=new Properties();p.setProperty("user","sys");
            DatabaseQueryService.applyConnectionRole(p,"jdbc:oracle:thin:@localhost:1521:test",role);
            assertEquals("sys",p.getProperty("user"));
            assertEquals("NORMAL".equals(role)?null:role.toLowerCase(java.util.Locale.ROOT),p.getProperty("internal_logon"));
        }
    }
    @Test(expected=java.io.IOException.class)public void rejectsAdministrativeRoleOnOtherDatabases()throws Exception{DatabaseQueryService.applyConnectionRole(new Properties(),"jdbc:h2:mem:test","SYSDBA");}
    @Test public void savesRoleAcrossAllConfigurationCopies()throws Exception{
        AppConfig c=new AppConfig("http://localhost/v1","","test",30,.2,8192,true,1,1).withDatabaseRole("SYSOPER");
        c=c.withThinking(false,"qwen",null).withContextBudget(8192,32768,false).withDigitalGenericTemplateSvnUrl("http://svn/template");
        java.io.File file=folder.newFile("role.properties");c.save(file);assertEquals("SYSOPER",AppConfig.load(file).getDatabaseRole());
        assertEquals("NORMAL",new AppConfig("http://localhost/v1","","test",30,.2,8192,true,1,1).getDatabaseRole());
    }
}

package com.company.aicoding.database;

import org.junit.Assert;
import org.junit.Test;

import java.io.File;
import java.net.URLClassLoader;
import java.sql.Driver;

public class DatabaseConnectionProfileTest {
    @Test
    public void buildsOracleServiceNameUrl() {
        String url = DatabaseConnectionProfile.of(DatabaseConnectionProfile.Type.ORACLE_12C,
                "10.0.0.8", "1521", "ORCL", false, "").buildJdbcUrl("");
        Assert.assertEquals("jdbc:oracle:thin:@//10.0.0.8:1521/ORCL", url);
    }

    @Test
    public void buildsOracleSidUrl() {
        String url = DatabaseConnectionProfile.of(DatabaseConnectionProfile.Type.ORACLE_11G,
                "10.0.0.8", "1521", "ORCL", true, "").buildJdbcUrl("");
        Assert.assertEquals("jdbc:oracle:thin:@10.0.0.8:1521:ORCL", url);
    }

    @Test
    public void buildsDamengUrlWithOptionalProperties() {
        String url = DatabaseConnectionProfile.of(DatabaseConnectionProfile.Type.DAMENG_8,
                "10.0.0.9", "5236", "", false, "compatibleMode=oracle").buildJdbcUrl("");
        Assert.assertEquals("jdbc:dm://10.0.0.9:5236?compatibleMode=oracle", url);
    }

    @Test
    public void restoresOracleServiceConnection() {
        DatabaseConnectionProfile profile = DatabaseConnectionProfile.fromStored("oracle.jdbc.OracleDriver",
                "jdbc:oracle:thin:@//10.0.0.8:1521/ORCL");
        Assert.assertEquals(DatabaseConnectionProfile.Type.ORACLE_12C, profile.getType());
        Assert.assertEquals("10.0.0.8", profile.getHost());
        Assert.assertEquals("1521", profile.getPort());
        Assert.assertEquals("ORCL", profile.getTarget());
        Assert.assertFalse(profile.isOracleSid());
    }

    @Test
    public void keepsExplicitOracle11gSelection() {
        DatabaseConnectionProfile profile = DatabaseConnectionProfile.fromStored("ORACLE_11G",
                "oracle.jdbc.OracleDriver", "C:/drivers/ojdbc6-11.2.0.4.jar",
                "jdbc:oracle:thin:@//10.0.0.8:1521/ORCL");
        Assert.assertEquals(DatabaseConnectionProfile.Type.ORACLE_11G, profile.getType());
    }

    @Test
    public void migratesOjdbc6PathToOracle11g() {
        DatabaseConnectionProfile profile = DatabaseConnectionProfile.fromStored("",
                "oracle.jdbc.OracleDriver", "C:/drivers/oracle-11g/ojdbc6-11.2.0.4.jar",
                "jdbc:oracle:thin:@//10.0.0.8:1521/ORCL");
        Assert.assertEquals(DatabaseConnectionProfile.Type.ORACLE_11G, profile.getType());
    }

    @Test
    public void bundledVendorDriversLoadOnJava8() throws Exception {
        org.junit.Assume.assumeTrue("Optional vendor JDBC drivers are not distributed with source",
                new File("portable-payload/drivers/oracle-11g/ojdbc6-11.2.0.4.jar").isFile()
                && new File("portable-payload/drivers/oracle-12c/ojdbc8-12.2.0.1.jar").isFile()
                && new File("portable-payload/drivers/dameng-dm8/DmJdbcDriver8-8.1.5.45.jar").isFile());
        assertDriverLoads("portable-payload/drivers/oracle-11g/ojdbc6-11.2.0.4.jar",
                "oracle.jdbc.OracleDriver");
        assertDriverLoads("portable-payload/drivers/oracle-12c/ojdbc8-12.2.0.1.jar",
                "oracle.jdbc.OracleDriver");
        assertDriverLoads("portable-payload/drivers/dameng-dm8/DmJdbcDriver8-8.1.5.45.jar",
                "dm.jdbc.driver.DmDriver");
    }

    private void assertDriverLoads(String path, String className) throws Exception {
        File jar = new File(path).getCanonicalFile();
        Assert.assertTrue("Missing bundled driver: " + jar, jar.isFile());
        URLClassLoader loader = new URLClassLoader(new java.net.URL[]{jar.toURI().toURL()}, getClass().getClassLoader());
        try {
            Assert.assertTrue(Driver.class.isAssignableFrom(Class.forName(className, true, loader)));
        } finally {
            loader.close();
        }
    }
}

package com.company.aicoding.agent;

import org.junit.Test;
import java.io.File;
import java.nio.file.Files;
import static org.junit.Assert.*;

public class PythonHealthCheckTest {
    @Test public void importsAreTestedAndMissingExecutableHasUsefulFallback()throws Exception {
        String home=System.getProperty("user.home");File temp=Files.createTempDirectory("python-health").toFile();
        try{
            System.setProperty("user.home",temp.getAbsolutePath());
            String report=PythonHealthCheck.report(true);
            assertTrue(report,report.contains("docx：可导入"));assertTrue(report,report.contains("openpyxl：可导入"));
            assertTrue(report,report.contains("libopenblas"));assertEquals(report,PythonHealthCheck.report(false));
            PythonRuntime.configure(new File(temp,"missing-python.exe").getAbsolutePath());
            String missing=PythonHealthCheck.report(true);assertTrue(missing,missing.contains("未找到解释器"));assertTrue(missing,missing.contains("Java"));
        }finally{System.setProperty("user.home",home);}
    }
}

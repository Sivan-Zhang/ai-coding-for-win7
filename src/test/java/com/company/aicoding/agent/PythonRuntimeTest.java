package com.company.aicoding.agent;

import org.junit.Test;
import java.io.File;
import java.nio.file.Files;
import static org.junit.Assert.*;

public class PythonRuntimeTest {
    @Test public void privateInterpreterDoesNotChangeParentEnvironment()throws Exception {
        String home=System.getProperty("user.home");File temp=Files.createTempDirectory("python-config").toFile();
        String systemPath=System.getenv("PATH");
        try{
            System.setProperty("user.home",temp.getAbsolutePath());
            File payload=new File("portable-payload/tools/python/python.exe");assertTrue(payload.isFile());
            ProcessBuilder b=new ProcessBuilder(payload.getAbsolutePath(),"-c","import docx,pptx,openpyxl;print('private-ok')");
            PythonRuntime.apply(b);assertEquals(systemPath,System.getenv("PATH"));
            assertTrue(b.environment().get("PIP_TARGET").startsWith(temp.getAbsolutePath()));
            Process p=b.redirectErrorStream(true).start();assertTrue(p.waitFor(30,java.util.concurrent.TimeUnit.SECONDS));assertEquals(0,p.exitValue());
            PythonRuntime.configure(payload.getAbsolutePath());ProcessBuilder external=new ProcessBuilder("cmd.exe");String pythonPath=external.environment().get("PYTHONPATH");PythonRuntime.apply(external);
            assertNull(external.environment().get("PIP_TARGET"));assertEquals(pythonPath,external.environment().get("PYTHONPATH"));
        }finally{System.setProperty("user.home",home);}
    }
}

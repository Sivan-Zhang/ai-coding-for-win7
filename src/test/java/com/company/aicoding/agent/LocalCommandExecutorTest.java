package com.company.aicoding.agent;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class LocalCommandExecutorTest {
    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void executesInProjectRootAndReturnsOutput() throws Exception {
        File root = temporaryFolder.newFolder("project");
        LocalCommandExecutor.CommandResult result = new LocalCommandExecutor()
                .execute(root, "echo hello", 10);

        assertEquals(0, result.getExitCode());
        assertFalse(result.isTimedOut());
        assertTrue(result.getOutput().toLowerCase().contains("hello"));
    }

    @Test
    public void publishesCommandOutputToListener() throws Exception {
        File root = temporaryFolder.newFolder("listener-project");
        final StringBuilder streamed = new StringBuilder();

        LocalCommandExecutor.CommandResult result = new LocalCommandExecutor().execute(
                root, "echo streamed-output", 10, new LocalCommandExecutor.OutputListener() {
                    @Override
                    public void onOutput(String delta) {
                        streamed.append(delta);
                    }
                });

        assertEquals(0, result.getExitCode());
        assertTrue(streamed.toString().contains("streamed-output"));
    }

    @Test(expected = java.io.IOException.class)
    public void rejectsUnsafeCommandBeforeStartingProcess() throws Exception {
        new LocalCommandExecutor().execute(temporaryFolder.newFolder("project"), "del file.txt", 10);
    }

    @Test
    public void interactiveSessionAcceptsInputAndReturnsIncrementalOutput() throws Exception {
        File root = temporaryFolder.newFolder("interactive-project");
        File script = new File(root, "interactive-test.bat");
        Files.write(script.toPath(), ("@echo off\r\n"
                + "set /p ANSWER=READY:\r\n"
                + "echo GOT:%ANSWER%\r\n").getBytes(Charset.defaultCharset()));
        LocalCommandExecutor executor = new LocalCommandExecutor();

        LocalCommandExecutor.SessionResult started = executor.startSession(
                root, "interactive-test.bat", 10, 1000);
        LocalCommandExecutor.SessionResult completed = executor.writeSessionInput(
                started.getSessionId(), "hello", true, 2000);

        assertTrue((started.getOutput() + completed.getOutput()).contains("READY:"));
        assertTrue(completed.getOutput().contains("GOT:hello"));
        assertFalse(completed.isRunning());
        assertEquals(Integer.valueOf(0), completed.getExitCode());
        executor.stopAllSessions();
    }
}

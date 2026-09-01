package com.company.aicoding.agent;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.Assert.assertTrue;

public class AgentToolRegistryTest {
    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void dispatchesRegisteredReadTool() throws Exception {
        File root = temporaryFolder.newFolder("project");
        Files.write(new File(root, "README.md").toPath(), "hello registry".getBytes(StandardCharsets.UTF_8));
        AgentAction action = new AgentAction();
        action.setAction("readFiles");
        action.getPaths().add("README.md");

        String result = new AgentToolRegistry(new ProjectAgentTools(200000L)).execute(root, action);

        assertTrue(result.contains("hello registry"));
    }

    @Test(expected = java.io.IOException.class)
    public void rejectsUnknownTool() throws Exception {
        AgentAction action = new AgentAction();
        action.setAction("runCommand");
        new AgentToolRegistry(new ProjectAgentTools(200000L)).execute(temporaryFolder.newFolder(), action);
    }
}

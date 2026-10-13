package com.company.aicoding.agent;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;

public class AgentRuntimeTest {
    @Test
    public void prioritizesExplicitFileAndBoundsHugeSelection() {
        java.util.List<String> paths = new java.util.ArrayList<String>();
        for (int i = 0; i < 3000; i++) paths.add("src/File" + i + ".java");
        String hints = AgentRuntime.describeHints(paths, "解释File2999.java的内容");
        org.junit.Assert.assertTrue(hints.startsWith("src/File2999.java"));
        org.junit.Assert.assertTrue(hints.contains("共选中3000个"));
        org.junit.Assert.assertTrue(hints.length() < 8500);
    }
    private final AgentRuntime runtime = new AgentRuntime(null, null, null, null, null, null, null);

    @Test
    public void choosesDirectPathFor2048Game() {
        assertEquals(Arrays.asList("2048-game.html"),
                runtime.inferStandaloneCreationPaths("帮我生成一个2048小游戏"));
    }

    @Test
    public void respectsExplicitFileName() {
        assertEquals(Arrays.asList("demo/index.html"),
                runtime.inferStandaloneCreationPaths("请创建 demo/index.html"));
    }

    @Test
    public void doesNotInventPathForUnrelatedQuestion() {
        assertEquals(Collections.emptyList(), runtime.inferStandaloneCreationPaths("解释一下这段代码"));
    }
}

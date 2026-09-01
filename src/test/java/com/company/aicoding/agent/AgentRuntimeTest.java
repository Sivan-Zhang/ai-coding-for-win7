package com.company.aicoding.agent;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;

public class AgentRuntimeTest {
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

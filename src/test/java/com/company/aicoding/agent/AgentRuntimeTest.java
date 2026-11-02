package com.company.aicoding.agent;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;

public class AgentRuntimeTest {
    @org.junit.Rule public org.junit.rules.TemporaryFolder temp=new org.junit.rules.TemporaryFolder();
    @Test public void userDeclinedCommandCanFinishWithoutRepeatedConfirmation()throws Exception{
        com.company.aicoding.config.AppConfig config=new com.company.aicoding.config.AppConfig("http://localhost/v1","","qwen",30,.2,4096,true,0,0);
        java.util.concurrent.atomic.AtomicInteger calls=new java.util.concurrent.atomic.AtomicInteger();
        com.company.aicoding.ai.OpenAiCompatibleClient client=new com.company.aicoding.ai.OpenAiCompatibleClient(config){
            public AgentAction decideAgentAction(AgentSession s,String goal,String context,String observations){AgentAction a=new AgentAction();if(calls.getAndIncrement()==0){a.setAction("runCommand");a.setCommand("echo ok");}else{a.setAction("finish");a.setMessage("用户未授权，本次未执行命令。");}return a;}
        };
        AgentRuntime worker=new AgentRuntime(config,client,new AgentToolRegistry(new ProjectAgentTools(0)),temp.newFolder(),a->"未执行 runCommand：用户拒绝了本次命令执行。",(p,m)->Collections.emptyList(),null);
        AgentRuntime.Result result=worker.run("请运行这个项目","","execute",Collections.emptyList(),null);
        org.junit.Assert.assertTrue(result.getAnswer().contains("未授权"));assertEquals(2,calls.get());
    }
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
    @Test public void fileDeletionIsNotConfusedWithCodeModification(){
        assertEquals(false,AgentIntentResolver.isExplicitModificationRequest("帮我删除 old.txt 文件"));
        assertEquals(true,AgentIntentResolver.isExplicitModificationRequest("帮我删除 Demo.java 中的过时代码"));
    }
    @Test public void pollingIsNotDeduplicatedButFileReadsAre()throws Exception{
        java.lang.reflect.Method method=AgentRuntime.class.getDeclaredMethod("shouldDeduplicate",String.class);method.setAccessible(true);
        assertEquals(false,method.invoke(runtime,"readCommandOutput"));assertEquals(true,method.invoke(runtime,"readFileRange"));
    }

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

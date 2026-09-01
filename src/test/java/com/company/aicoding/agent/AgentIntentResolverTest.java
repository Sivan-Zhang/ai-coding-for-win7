package com.company.aicoding.agent;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class AgentIntentResolverTest {
    @Test
    public void explicitRunRequestOverridesWrongModelClassification() {
        AgentIntent intent = new AgentIntent();
        intent.setIntent("modify");

        assertEquals("execute", AgentIntentResolver.resolve(intent, "请调用 runCommand 工具执行此 py 文件"));
        assertEquals("execute", AgentIntentResolver.resolve(intent, "不是我运行，是你来运行这个文件"));
    }

    @Test
    public void howToQuestionDoesNotForceExecution() {
        AgentIntent intent = new AgentIntent();
        intent.setIntent("chat");

        assertEquals("chat", AgentIntentResolver.resolve(intent, "这个项目该如何打包运行"));
        assertFalse(AgentIntentResolver.isExecutionRequest("怎么运行这个 Java 项目"));
    }

    @Test
    public void directCommandAndImperativeTestRequestAreExecutionRequests() {
        assertTrue(AgentIntentResolver.isExecutionRequest("mvn test"));
        assertTrue(AgentIntentResolver.isExecutionRequest("帮我测试一下这个项目"));
    }

    @Test
    public void onlyClearWriteRequestsRequireModificationPreview() {
        assertTrue(AgentIntentResolver.isExplicitModificationRequest("请在 UserService.java 中新增一个参数校验方法"));
        assertTrue(AgentIntentResolver.isExplicitModificationRequest("帮我修复当前文件里的空指针问题"));
        assertFalse(AgentIntentResolver.isExplicitModificationRequest("这个项目应该如何修改参数校验"));
        assertFalse(AgentIntentResolver.isExplicitModificationRequest("介绍一下这个项目的代码结构"));
    }
}

package com.company.aicoding.database;

import com.company.aicoding.session.AgentTraceStep;
import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertFalse;

public class DatabaseSessionStateTest {
    @Test
    public void keepsJoinedTablesSqlAndConclusionForTheNextTurn() {
        DatabaseSessionState state = new DatabaseSessionState();
        state.beginUserGoal("只看研发部的员工，并按部门汇总");
        state.recordTrace(Arrays.asList(
                new AgentTraceStep(2, "databaseSql", "",
                        "SELECT d.NAME, COUNT(*) FROM EMPLOYEE e JOIN DEPARTMENT d ON e.DEPT_ID=d.ID "
                                + "WHERE d.NAME='研发部' GROUP BY d.NAME"),
                new AgentTraceStep(2, "databaseResult", "", "列：[NAME, COUNT]；第 1 行：NAME=研发部 | COUNT=12")));
        state.recordAssistantConclusion("研发部共有 12 名员工。");

        String prompt = state.toPromptText();
        assertTrue(prompt.contains("EMPLOYEE"));
        assertTrue(prompt.contains("DEPARTMENT"));
        assertTrue(prompt.contains("AGGREGATE"));
        assertTrue(prompt.contains("研发部共有 12 名员工"));
    }

    @Test
    public void doesNotTreatAnUnexecutedWriteAsAConversationFact() {
        DatabaseSessionState state = new DatabaseSessionState();
        state.recordTrace(Arrays.asList(new AgentTraceStep(1, "databaseSql", "未执行",
                "DELETE FROM EMPLOYEE WHERE ID=1")));

        assertFalse(state.toPromptText().contains("DELETE FROM EMPLOYEE"));
    }
}

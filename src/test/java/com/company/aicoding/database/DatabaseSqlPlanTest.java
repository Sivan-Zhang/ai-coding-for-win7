package com.company.aicoding.database;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.assertEquals;

public class DatabaseSqlPlanTest {
    @Test
    public void infersSqlActionForLegacyModelResponse() {
        assertEquals(DatabaseSqlPlan.ACTION_SQL,
                new DatabaseSqlPlan("SELECT 1", "").getAction());
    }

    @Test
    public void supportsExplicitNonSqlActions() {
        DatabaseSqlPlan plan = new DatabaseSqlPlan();
        plan.setAction(DatabaseSqlPlan.ACTION_TEST_CONNECTION);
        assertEquals(DatabaseSqlPlan.ACTION_TEST_CONNECTION, plan.getAction());

        plan.setAction(DatabaseSqlPlan.ACTION_DESCRIBE_SCHEMA);
        assertEquals(DatabaseSqlPlan.ACTION_DESCRIBE_SCHEMA, plan.getAction());

        plan.setAction(DatabaseSqlPlan.ACTION_REPLY);
        plan.setResponse("你好");
        assertEquals("你好", plan.getResponse());

        plan.setAction(DatabaseSqlPlan.ACTION_FIND_TABLES);
        plan.setTables(Arrays.asList("DA_WORKPERSON"));
        assertEquals(DatabaseSqlPlan.ACTION_FIND_TABLES, plan.getAction());
        assertEquals("DA_WORKPERSON", plan.getTables().get(0));
    }
}

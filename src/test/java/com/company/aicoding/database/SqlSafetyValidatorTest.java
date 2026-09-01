package com.company.aicoding.database;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class SqlSafetyValidatorTest {
    @Test
    public void acceptsSingleReadOnlySelect() {
        assertEquals("SELECT name FROM people WHERE id = 1",
                SqlSafetyValidator.validateReadOnly(" SELECT name FROM people WHERE id = 1 "));
    }

    @Test
    public void normalizesOneTrailingSemicolonAndCodeFence() {
        assertEquals("SELECT name FROM people",
                SqlSafetyValidator.validateReadOnly("```sql\nSELECT name FROM people;\n```"));
    }

    @Test
    public void acceptsReadOnlyWithQuery() {
        assertEquals("WITH recent AS (SELECT * FROM leave_record) SELECT * FROM recent",
                SqlSafetyValidator.validateReadOnly(
                        "WITH recent AS (SELECT * FROM leave_record) SELECT * FROM recent"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsWriteStatement() {
        SqlSafetyValidator.validateReadOnly("UPDATE people SET name = 'x'");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsMultipleStatements() {
        SqlSafetyValidator.validateReadOnly("SELECT 1; DELETE FROM people");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsLockingRead() {
        SqlSafetyValidator.validateReadOnly("SELECT * FROM people FOR UPDATE");
    }

    @Test
    public void classifiesSupportedWriteOperationsAndBuildsPreview() {
        DatabaseOperation insert = SqlSafetyValidator.validateOperation(
                "INSERT INTO people (id, name) VALUES (3, '王芳')");
        assertEquals(DatabaseOperation.Type.INSERT, insert.getType());
        assertTrue(insert.requiresConfirmation());

        DatabaseOperation update = SqlSafetyValidator.validateOperation(
                "UPDATE people SET name = '李四' WHERE id = 3");
        assertEquals(DatabaseOperation.Type.UPDATE, update.getType());
        assertTrue(update.getImpactPreviewSql().contains("COUNT(*)"));

        DatabaseOperation delete = SqlSafetyValidator.validateOperation("DELETE FROM people WHERE id = 3");
        assertEquals(DatabaseOperation.Type.DELETE, delete.getType());
        assertTrue(delete.requiresTypedConfirmation());
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsUnboundedUpdate() {
        SqlSafetyValidator.validateOperation("UPDATE people SET name = 'x'");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsUnboundedDelete() {
        SqlSafetyValidator.validateOperation("DELETE FROM people WHERE 1 = 1");
    }

    @Test
    public void acceptsSupportedDdlAndMarksDestructiveOperations() {
        DatabaseOperation create = SqlSafetyValidator.validateOperation(
                "CREATE TABLE people (id INTEGER PRIMARY KEY, name VARCHAR(100))");
        assertEquals(DatabaseOperation.Type.CREATE, create.getType());
        assertTrue(create.requiresConfirmation());

        DatabaseOperation alter = SqlSafetyValidator.validateOperation(
                "ALTER TABLE people ADD email VARCHAR(200)");
        assertEquals(DatabaseOperation.Type.ALTER, alter.getType());

        DatabaseOperation alterDrop = SqlSafetyValidator.validateOperation(
                "ALTER TABLE people DROP COLUMN email");
        assertTrue(alterDrop.requiresTypedConfirmation());

        DatabaseOperation drop = SqlSafetyValidator.validateOperation("DROP TABLE people");
        assertEquals(DatabaseOperation.Type.DROP, drop.getType());
        assertTrue(drop.requiresTypedConfirmation());
        assertEquals("删除", drop.getTypedConfirmationText());

        DatabaseOperation truncate = SqlSafetyValidator.validateOperation("TRUNCATE TABLE people");
        assertEquals(DatabaseOperation.Type.TRUNCATE, truncate.getType());
        assertTrue(truncate.requiresTypedConfirmation());
        assertEquals("清空", truncate.getTypedConfirmationText());
    }

    @Test(expected = IllegalArgumentException.class)
    public void stillRejectsPermissionOperations() {
        SqlSafetyValidator.validateOperation("GRANT SELECT ON people TO guest");
    }
}

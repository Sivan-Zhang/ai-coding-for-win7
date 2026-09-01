package com.company.aicoding.diff;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;

public class LineDiffTest {
    @Test
    public void detectsEqualChangeAndInsertRows() {
        List<LineDiffRow> rows = new LineDiff().diff("a\nb\nc", "a\nB\nc\nd");

        assertEquals(4, rows.size());
        assertEquals(LineDiffRow.Type.EQUAL, rows.get(0).getType());
        assertEquals(LineDiffRow.Type.CHANGE, rows.get(1).getType());
        assertEquals("b", rows.get(1).getLeft());
        assertEquals("B", rows.get(1).getRight());
        assertEquals(LineDiffRow.Type.EQUAL, rows.get(2).getType());
        assertEquals(LineDiffRow.Type.INSERT, rows.get(3).getType());
        assertEquals("d", rows.get(3).getRight());
    }

    @Test
    public void detectsDeleteRows() {
        List<LineDiffRow> rows = new LineDiff().diff("a\nb\nc", "a\nc");

        assertEquals(3, rows.size());
        assertEquals(LineDiffRow.Type.EQUAL, rows.get(0).getType());
        assertEquals(LineDiffRow.Type.DELETE, rows.get(1).getType());
        assertEquals("b", rows.get(1).getLeft());
        assertEquals(LineDiffRow.Type.EQUAL, rows.get(2).getType());
    }
}

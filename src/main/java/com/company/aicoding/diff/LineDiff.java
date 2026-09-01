package com.company.aicoding.diff;

import java.util.ArrayList;
import java.util.List;

public class LineDiff {
    private enum OpType {
        EQUAL,
        INSERT,
        DELETE
    }

    private static class Op {
        private final OpType type;
        private final String value;

        private Op(OpType type, String value) {
            this.type = type;
            this.value = value;
        }
    }

    public List<LineDiffRow> diff(String original, String modified) {
        String[] leftLines = splitLines(original);
        String[] rightLines = splitLines(modified);
        int[][] lcs = buildLcs(leftLines, rightLines);
        List<Op> operations = buildOperations(leftLines, rightLines, lcs);
        return compactOperations(operations);
    }

    private int[][] buildLcs(String[] leftLines, String[] rightLines) {
        int[][] lcs = new int[leftLines.length + 1][rightLines.length + 1];
        for (int i = leftLines.length - 1; i >= 0; i--) {
            for (int j = rightLines.length - 1; j >= 0; j--) {
                if (leftLines[i].equals(rightLines[j])) {
                    lcs[i][j] = lcs[i + 1][j + 1] + 1;
                } else {
                    lcs[i][j] = Math.max(lcs[i + 1][j], lcs[i][j + 1]);
                }
            }
        }
        return lcs;
    }

    private List<Op> buildOperations(String[] leftLines, String[] rightLines, int[][] lcs) {
        List<Op> operations = new ArrayList<Op>();
        int i = 0;
        int j = 0;
        while (i < leftLines.length && j < rightLines.length) {
            if (leftLines[i].equals(rightLines[j])) {
                operations.add(new Op(OpType.EQUAL, leftLines[i]));
                i++;
                j++;
            } else if (lcs[i + 1][j] >= lcs[i][j + 1]) {
                operations.add(new Op(OpType.DELETE, leftLines[i]));
                i++;
            } else {
                operations.add(new Op(OpType.INSERT, rightLines[j]));
                j++;
            }
        }
        while (i < leftLines.length) {
            operations.add(new Op(OpType.DELETE, leftLines[i++]));
        }
        while (j < rightLines.length) {
            operations.add(new Op(OpType.INSERT, rightLines[j++]));
        }
        return operations;
    }

    private List<LineDiffRow> compactOperations(List<Op> operations) {
        List<LineDiffRow> rows = new ArrayList<LineDiffRow>();
        int index = 0;
        while (index < operations.size()) {
            Op operation = operations.get(index);
            if (operation.type == OpType.EQUAL) {
                rows.add(new LineDiffRow(operation.value, operation.value, LineDiffRow.Type.EQUAL));
                index++;
                continue;
            }

            List<String> deletes = new ArrayList<String>();
            List<String> inserts = new ArrayList<String>();
            while (index < operations.size() && operations.get(index).type != OpType.EQUAL) {
                Op current = operations.get(index);
                if (current.type == OpType.DELETE) {
                    deletes.add(current.value);
                } else {
                    inserts.add(current.value);
                }
                index++;
            }

            int paired = Math.min(deletes.size(), inserts.size());
            for (int i = 0; i < paired; i++) {
                rows.add(new LineDiffRow(deletes.get(i), inserts.get(i), LineDiffRow.Type.CHANGE));
            }
            for (int i = paired; i < deletes.size(); i++) {
                rows.add(new LineDiffRow(deletes.get(i), "", LineDiffRow.Type.DELETE));
            }
            for (int i = paired; i < inserts.size(); i++) {
                rows.add(new LineDiffRow("", inserts.get(i), LineDiffRow.Type.INSERT));
            }
        }
        return rows;
    }

    private String[] splitLines(String value) {
        String normalized = value == null ? "" : value.replace("\r\n", "\n").replace('\r', '\n');
        String[] lines = normalized.split("\n", -1);
        if (lines.length > 1 && lines[lines.length - 1].length() == 0) {
            String[] trimmed = new String[lines.length - 1];
            System.arraycopy(lines, 0, trimmed, 0, trimmed.length);
            return trimmed;
        }
        return lines;
    }
}

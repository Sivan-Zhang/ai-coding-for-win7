package com.company.aicoding.diff;

public class LineDiffRow {
    public enum Type {
        EQUAL,
        INSERT,
        DELETE,
        CHANGE
    }

    private final String left;
    private final String right;
    private final Type type;

    public LineDiffRow(String left, String right, Type type) {
        this.left = left == null ? "" : left;
        this.right = right == null ? "" : right;
        this.type = type;
    }

    public String getLeft() {
        return left;
    }

    public String getRight() {
        return right;
    }

    public Type getType() {
        return type;
    }
}

package com.company.aicoding.session;

public class AgentTraceStep {
    private int turn;
    private String action;
    private String inputSummary;
    private String resultSummary;

    public AgentTraceStep() {
    }

    public AgentTraceStep(int turn, String action, String inputSummary, String resultSummary) {
        this.turn = turn;
        this.action = action;
        this.inputSummary = inputSummary;
        this.resultSummary = resultSummary;
    }

    public int getTurn() {
        return turn;
    }

    public void setTurn(int turn) {
        this.turn = turn;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getInputSummary() {
        return inputSummary;
    }

    public void setInputSummary(String inputSummary) {
        this.inputSummary = inputSummary;
    }

    public String getResultSummary() {
        return resultSummary;
    }

    public void setResultSummary(String resultSummary) {
        this.resultSummary = resultSummary;
    }

    public String toDisplayText() {
        StringBuilder builder = new StringBuilder();
        if (turn > 0) {
            builder.append("第 ").append(turn).append(" 轮：");
        }
        builder.append(action == null ? "step" : action);
        if (inputSummary != null && inputSummary.trim().length() > 0) {
            builder.append(" ").append(inputSummary.trim());
        }
        if (resultSummary != null && resultSummary.trim().length() > 0) {
            builder.append("；").append(resultSummary.trim());
        }
        return builder.toString();
    }
}

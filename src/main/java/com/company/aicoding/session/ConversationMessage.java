package com.company.aicoding.session;

import java.util.ArrayList;
import java.util.List;

public class ConversationMessage {
    private java.util.List<com.company.aicoding.ui.KnowledgeLibrary.Citation> knowledgeCitations=new java.util.ArrayList<com.company.aicoding.ui.KnowledgeLibrary.Citation>();
    public java.util.List<com.company.aicoding.ui.KnowledgeLibrary.Citation> getKnowledgeCitations(){return knowledgeCitations==null?java.util.Collections.emptyList():knowledgeCitations;}
    public void setKnowledgeCitations(java.util.List<com.company.aicoding.ui.KnowledgeLibrary.Citation> value){knowledgeCitations=value;}
    private String role;
    private String content;
    private long timestamp;
    private List<String> selectedPaths = new ArrayList<String>();
    private List<String> changedPaths = new ArrayList<String>();
    private List<String> agentSteps = new ArrayList<String>();
    private List<AgentTraceStep> agentTrace = new ArrayList<AgentTraceStep>();
    private boolean applied;
    private String taskStatus = "idle";
    private String taskAction = "";
    private String thinkingContent = "";
    private boolean thinkingRequested;
    private boolean thinkingRunning;
    public String getThinkingContent() { return thinkingContent == null ? "" : thinkingContent; }
    public void setThinkingContent(String value) { thinkingContent = value == null ? "" : value; }
    public boolean isThinkingRequested() { return thinkingRequested; }
    public void setThinkingRequested(boolean value) { thinkingRequested = value; }
    public boolean isThinkingRunning() { return thinkingRunning; }
    public void setThinkingRunning(boolean value) { thinkingRunning = value; }

    public ConversationMessage() {
    }

    public ConversationMessage(String role, String content, long timestamp) {
        this.role = role;
        this.content = content;
        this.timestamp = timestamp;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    public List<String> getSelectedPaths() {
        return selectedPaths;
    }

    public void setSelectedPaths(List<String> selectedPaths) {
        this.selectedPaths = selectedPaths == null ? new ArrayList<String>() : selectedPaths;
    }

    public List<String> getChangedPaths() {
        return changedPaths;
    }

    public void setChangedPaths(List<String> changedPaths) {
        this.changedPaths = changedPaths == null ? new ArrayList<String>() : changedPaths;
    }

    public List<String> getAgentSteps() {
        return agentSteps;
    }

    public void setAgentSteps(List<String> agentSteps) {
        this.agentSteps = agentSteps == null ? new ArrayList<String>() : agentSteps;
    }

    public List<AgentTraceStep> getAgentTrace() {
        return agentTrace;
    }

    public void setAgentTrace(List<AgentTraceStep> agentTrace) {
        this.agentTrace = agentTrace == null ? new ArrayList<AgentTraceStep>() : agentTrace;
    }

    public boolean isApplied() {
        return applied;
    }

    public void setApplied(boolean applied) {
        this.applied = applied;
    }

    public String getTaskStatus() {
        return taskStatus;
    }

    public void setTaskStatus(String taskStatus) {
        this.taskStatus = taskStatus == null ? "idle" : taskStatus;
    }

    public String getTaskAction() {
        return taskAction;
    }

    public void setTaskAction(String taskAction) {
        this.taskAction = taskAction == null ? "" : taskAction;
    }
}

package com.company.aicoding.agent;

import java.util.ArrayList;
import java.util.List;

public class AgentAction {
    private String action;
    private List<String> paths = new ArrayList<String>();
    @com.fasterxml.jackson.databind.annotation.JsonDeserialize(using=QueryDeserializer.class)
    private String query;
    public static final class QueryDeserializer extends com.fasterxml.jackson.databind.JsonDeserializer<String>{
        public String deserialize(com.fasterxml.jackson.core.JsonParser parser,com.fasterxml.jackson.databind.DeserializationContext context)throws java.io.IOException{if(parser.currentToken()==com.fasterxml.jackson.core.JsonToken.START_OBJECT||parser.currentToken()==com.fasterxml.jackson.core.JsonToken.START_ARRAY)return parser.readValueAsTree().toString();return parser.getValueAsString();}
    }
    private String pattern;
    private Integer startLine;
    private Integer endLine;
    private String message;
    private String command;
    private Integer timeoutSeconds;
    private String sessionId;
    private String input;
    private Boolean appendNewline;
    private Integer waitMillis;
    private boolean nativeToolCall;
    private boolean isStream;

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public List<String> getPaths() {
        return paths;
    }

    public void setPaths(List<String> paths) {
        this.paths = paths == null ? new ArrayList<String>() : paths;
    }

    public String getQuery() {
        return query;
    }

    public void setQuery(String query) {
        this.query = query;
    }

    public String getPattern() {
        return pattern;
    }

    public void setPattern(String pattern) {
        this.pattern = pattern;
    }

    public Integer getStartLine() {
        return startLine;
    }

    public void setStartLine(Integer startLine) {
        this.startLine = startLine;
    }

    public Integer getEndLine() {
        return endLine;
    }

    public void setEndLine(Integer endLine) {
        this.endLine = endLine;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getCommand() {
        return command;
    }

    public void setCommand(String command) {
        this.command = command;
    }

    public Integer getTimeoutSeconds() {
        return timeoutSeconds;
    }

    public void setTimeoutSeconds(Integer timeoutSeconds) {
        this.timeoutSeconds = timeoutSeconds;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getInput() {
        return input;
    }

    public void setInput(String input) {
        this.input = input;
    }

    public Boolean getAppendNewline() {
        return appendNewline;
    }

    public void setAppendNewline(Boolean appendNewline) {
        this.appendNewline = appendNewline;
    }

    public Integer getWaitMillis() {
        return waitMillis;
    }

    public void setWaitMillis(Integer waitMillis) {
        this.waitMillis = waitMillis;
    }

    public boolean isNativeToolCall() {
        return nativeToolCall;
    }

    public void setNativeToolCall(boolean nativeToolCall) {
        this.nativeToolCall = nativeToolCall;
    }

    public boolean isStream() {
        return isStream;
    }

    public void setStream(boolean stream) {
        isStream = stream;
    }
}

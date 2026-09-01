package com.company.aicoding.agent;

import java.util.ArrayList;
import java.util.List;

public class AgentIntent {
    private String intent;
    private String reason;
    private List<String> targetHints = new ArrayList<String>();
    private boolean needsFileContent;

    public String getIntent() {
        return intent;
    }

    public void setIntent(String intent) {
        this.intent = intent;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public List<String> getTargetHints() {
        return targetHints;
    }

    public void setTargetHints(List<String> targetHints) {
        this.targetHints = targetHints == null ? new ArrayList<String>() : targetHints;
    }

    public boolean isNeedsFileContent() {
        return needsFileContent;
    }

    public void setNeedsFileContent(boolean needsFileContent) {
        this.needsFileContent = needsFileContent;
    }
}

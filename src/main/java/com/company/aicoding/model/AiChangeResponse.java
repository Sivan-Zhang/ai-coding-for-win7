package com.company.aicoding.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.ArrayList;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public class AiChangeResponse {
    private String summary;
    private List<AiFileChange> changes = new ArrayList<AiFileChange>();

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public List<AiFileChange> getChanges() {
        return changes;
    }

    public void setChanges(List<AiFileChange> changes) {
        this.changes = changes == null ? new ArrayList<AiFileChange>() : changes;
    }
}

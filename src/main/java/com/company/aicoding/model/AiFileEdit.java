package com.company.aicoding.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** A deterministic search/replace edit returned by the model. */
@JsonIgnoreProperties(ignoreUnknown = true)
public class AiFileEdit {
    private String oldText;
    private String newText;

    public String getOldText() {
        return oldText;
    }

    public void setOldText(String oldText) {
        this.oldText = oldText;
    }

    public String getNewText() {
        return newText;
    }

    public void setNewText(String newText) {
        this.newText = newText;
    }
}

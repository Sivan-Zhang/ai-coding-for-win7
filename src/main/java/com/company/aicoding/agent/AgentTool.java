package com.company.aicoding.agent;

import java.io.File;
import java.io.IOException;

public interface AgentTool {
    String getName();

    String getDescription();

    String execute(File projectRoot, AgentAction action) throws IOException;
}

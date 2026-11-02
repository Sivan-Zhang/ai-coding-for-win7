package com.company.aicoding.extension;

import com.company.aicoding.agent.AgentAction;
import java.io.*;
import java.util.*;

public final class ExtensionTools implements Closeable {
    private McpClient mcp;
    public synchronized String execute(AgentAction action)throws IOException{
        switch(action.getAction()){
            case "skillList":return new SkillStore().list().toString();
            case "skillRead":return new SkillStore().read(action.getQuery(),action.getInput());
            case "mcpList":if(mcp==null)mcp=new McpClient();return mcp.list(action.getQuery());
            case "mcpCall":if(mcp==null)mcp=new McpClient();return mcp.call(action.getQuery());
            default:throw new IOException("扩展工具不存在");
        }
    }
    public synchronized void close(){if(mcp!=null)mcp.close();mcp=null;}
}

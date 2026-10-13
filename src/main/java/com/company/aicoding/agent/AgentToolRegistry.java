package com.company.aicoding.agent;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

public class AgentToolRegistry {
    private final Map<String, AgentTool> tools = new LinkedHashMap<String, AgentTool>();

    public AgentToolRegistry(final ProjectAgentTools projectTools) {
        register(new AgentTool() {
            @Override
            public String getName() {
                return "projectSummary";
            }

            @Override
            public String getDescription() {
                return "获取项目类型、关键文件、入口候选和文件类型分布";
            }

            @Override
            public String execute(File root, AgentAction action) throws IOException {
                return projectTools.projectSummary(root);
            }
        });
        register(new AgentTool() {
            @Override
            public String getName() {
                return "listProjectTree";
            }

            @Override
            public String getDescription() {
                return "查看项目目录树";
            }

            @Override
            public String execute(File root, AgentAction action) throws IOException {
                return projectTools.listProjectTree(root, 3, 160);
            }
        });
        register(new AgentTool() {
            @Override
            public String getName() {
                return "findFiles";
            }

            @Override
            public String getDescription() {
                return "使用 glob 模式查找文件";
            }

            @Override
            public String execute(File root, AgentAction action) throws IOException {
                return projectTools.findFiles(root, action.getPattern());
            }
        });
        register(new AgentTool() {
            @Override
            public String getName() {
                return "fileOutline";
            }

            @Override
            public String getDescription() {
                return "读取文件结构和类、方法、配置节点大纲";
            }

            @Override
            public String execute(File root, AgentAction action) throws IOException {
                return projectTools.fileOutline(root, action.getPaths());
            }
        });
        register(new AgentTool() {
            @Override
            public String getName() {
                return "readSymbol";
            }

            @Override
            public String getDescription() {
                return "读取指定文件中的符号或方法代码块";
            }

            @Override
            public String execute(File root, AgentAction action) throws IOException {
                return projectTools.readSymbol(root, action.getPaths(), action.getQuery());
            }
        });
        register(new AgentTool() {
            @Override
            public String getName() {
                return "readFiles";
            }

            @Override
            public String getDescription() {
                return "读取少量文件的完整内容，图片以视觉附件发送，不使用 OCR";
            }

            @Override
            public String execute(File root, AgentAction action) throws IOException {
                return projectTools.readFiles(root, action.getPaths());
            }
        });
        register(new AgentTool() {
            @Override
            public String getName() {
                return "readFileRange";
            }

            @Override
            public String getDescription() {
                return "按行读取文件片段";
            }

            @Override
            public String execute(File root, AgentAction action) throws IOException {
                String path = action.getPaths().isEmpty() ? null : action.getPaths().get(0);
                return projectTools.readFileRange(root, path, action.getStartLine(), action.getEndLine());
            }
        });
        register(new AgentTool() {
            @Override
            public String getName() {
                return "readAroundText";
            }

            @Override
            public String getDescription() {
                return "读取关键词命中位置附近的代码";
            }

            @Override
            public String execute(File root, AgentAction action) throws IOException {
                return projectTools.readAroundText(root, action.getPaths(), action.getQuery(), action.getStartLine());
            }
        });
        register(new AgentTool() {
            @Override
            public String getName() {
                return "searchText";
            }

            @Override
            public String getDescription() {
                return "在项目文本内容中搜索关键词";
            }

            @Override
            public String execute(File root, AgentAction action) throws IOException {
                return projectTools.searchText(root, action.getQuery());
            }
        });
    }

    public void register(AgentTool tool) {
        if (tool == null || tool.getName() == null || tool.getName().trim().length() == 0) {
            throw new IllegalArgumentException("Agent tool name cannot be empty.");
        }
        tools.put(tool.getName(), tool);
    }

    public String execute(File projectRoot, AgentAction action) throws IOException {
        if (action == null || action.getAction() == null) {
            throw new IOException("模型没有返回工具名称。");
        }
        AgentTool tool = tools.get(action.getAction().trim());
        if (tool == null) {
            throw new IOException("未知 Agent 工具：" + action.getAction());
        }
        return tool.execute(projectRoot, action);
    }

    public String describeForPrompt() {
        StringBuilder builder = new StringBuilder();
        for (AgentTool tool : tools.values()) {
            builder.append("- ").append(tool.getName()).append("：")
                    .append(tool.getDescription()).append('\n');
        }
        return builder.toString();
    }
}

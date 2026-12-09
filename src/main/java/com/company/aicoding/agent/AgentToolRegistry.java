package com.company.aicoding.agent;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

public class AgentToolRegistry {
    private final com.company.aicoding.extension.ExtensionTools extensions=new com.company.aicoding.extension.ExtensionTools();
    public void closeExtensions(){Thread close=new Thread(()->extensions.close(),"mcp-close");close.setDaemon(true);close.start();}
    private java.util.List<String> referencePaths=java.util.Collections.emptyList();
    public void setReferencePaths(java.util.List<String> paths){referencePaths=new java.util.ArrayList<String>(paths);}
    private final Map<String, AgentTool> tools = new LinkedHashMap<String, AgentTool>();

    public AgentToolRegistry(final ProjectAgentTools projectTools) {
        register(new AgentTool() {
            public String getName() { return com.company.aicoding.extension.SkillDraft.TOOL; }
            public String getDescription() { return com.company.aicoding.extension.SkillDraft.HELP; }
            public String execute(File root, AgentAction action) throws IOException {
                return com.company.aicoding.extension.SkillDraft.create(root, action);
            }
        });
        for(final String name:new String[]{"skillList","skillRead","mcpList","mcpCall"})register(new AgentTool(){
            public String getName(){return name;}public String getDescription(){return "skillList列出本地Skill；skillRead(query=编号,input=资源相对路径，默认SKILL.md)；mcpList(query=配置的服务名，可空)发现工具和inputSchema；mcpCall(query=JSON字符串{server,tool,arguments})调用已配置服务。先发现真实工具，不猜测参数。";}
            public String execute(File root,AgentAction action)throws IOException{return extensions.execute(action);}
        });
        for(final String name:new String[]{"officeRead","officeWrite","officePreview","officeRender","officeAssets","officeTemplates","officeCreateFromTemplate","officeCom","officeRenderPages","officePresentation"})register(new AgentTool(){
            public String getName(){return name;}
            public String getDescription(){return java.util.Arrays.asList(com.company.aicoding.office.OfficeCreationTools.NAMES).contains(name)?com.company.aicoding.office.OfficeCreationTools.description(name):name.equals("officeWrite")?com.company.aicoding.office.OfficeTools.HELP:"办公结构读取/基础预览/可选PDF渲染，paths一个文件，officeRead以startLine/endLine指定对象编号，从0起";}
            public String execute(File root,AgentAction action)throws IOException{return new com.company.aicoding.office.OfficeTools().execute(root,action);}
        });
        for(final String name:new String[]{"deleteFile","moveFile","copyFile","restoreFile","createDirectory","listFileOperations"})register(new AgentTool(){
            public String getName(){return name;}public String getDescription(){return "项目内文件操作，经客户端授权；deleteFile可恢复，moveFile/copyFile的paths=[源,目标]；listFileOperations分页查看记录，restoreFile的query=记录ID";}
            public String execute(File root,AgentAction action)throws IOException{return new AgentFileOperations().execute(root,action);}
        });
        register(new AgentTool(){public String getName(){return "environmentInfo";}public String getDescription(){return "探测本机系统、Java、PATH 中可用开发命令和项目构建文件，不执行安装";}public String execute(File root,AgentAction action){
            StringBuilder out=new StringBuilder("OS="+System.getProperty("os.name")+"; Java="+System.getProperty("java.version")+"\n");
            String path=System.getenv("PATH");
            out.append(PythonRuntime.describe()).append('\n');
            out.append(PythonHealthCheck.report(false)).append('\n');
            for(String name:new String[]{"java","javac","mvn","gradle","node","npm","python","py","git","svn","powershell","dotnet","cmake","gcc"}){
                boolean found=false;if(path!=null)for(String directory:path.split(java.util.regex.Pattern.quote(File.pathSeparator))){for(String ext:new String[]{".exe",".cmd",".bat",""})if(new File(directory.replace("\"",""),name+ext).isFile()){out.append(name).append(" 可用\n");found=true;break;}if(found)break;}if(!found)out.append(name).append(" 未在PATH找到（不等于未安装）\n");
            }
            for(String name:new String[]{"pom.xml","mvnw.cmd","gradlew.bat","package.json","requirements.txt","Makefile"})if(new File(root,name).isFile())out.append("项目配置：").append(name).append('\n');return out.toString();
        }});
        register(new AgentTool(){public String getName(){return "listReferences";}public String getDescription(){return "分页检索用户勾选的候选文件，query 可筛选路径，startLine 为起始序号，每次最多40个";}public String execute(File root,AgentAction action){
            String q=action.getQuery()==null?"":action.getQuery().toLowerCase(java.util.Locale.ROOT);int start=Math.max(0,action.getStartLine()==null?0:action.getStartLine()-1),index=0,count=0;StringBuilder out=new StringBuilder("勾选仅是参考范围，不代表已读取正文。\n");
            for(String path:referencePaths)if(path.toLowerCase(java.util.Locale.ROOT).contains(q)){if(index++<start)continue;if(count>=40||out.length()+path.length()>5000)break;out.append(index).append(". ").append(path).append('\n');count++;}
            return out+"\n参考总数="+referencePaths.size()+"；本页="+count+"；下一页 startLine="+(start+count+1)+"。按需读取，不能声称已读完未读取的文件。";
        }});
        register(new AgentTool(){public String getName(){return "pluginList";}public String getDescription(){return "查询内网软件市场已签名的兼容插件和环境，不访问互联网";}public String execute(File root,AgentAction action)throws IOException{StringBuilder result=new StringBuilder("内网软件市场兼容软件（为空表示无可用软件）：\n");for(com.company.aicoding.market.PluginManifest p:com.company.aicoding.market.PluginManager.catalog())result.append(p.id).append(" | capability=").append(p.capability).append(" | ").append(p.name).append(" | ").append(p.version).append(p.automatic?" | 允许自动安装":" | 仅手动安装").append('\n');return result.toString();}});
        register(new AgentTool(){public String getName(){return "pluginInstall";}public String getDescription(){return "补齐内网环境，query=能力名；仅用户已开启自动补齐且后台允许自动安装时执行";}public String execute(File root,AgentAction action)throws IOException{return com.company.aicoding.market.PluginManager.ensure(action.getQuery());}});
        register(new AgentTool(){public String getName(){return "fetchWebPage";}public String getDescription(){return "仅访问任务中已确认的内部 HTTP(S) 网页正文和链接，query=内网网址；环境未接通互联网，不执行脚本，不携带浏览器账号";}public String execute(File root,AgentAction action)throws IOException{return new WebPageReader().read(root,action.getQuery());}});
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

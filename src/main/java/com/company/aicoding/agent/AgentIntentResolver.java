package com.company.aicoding.agent;

import java.util.Locale;
import java.util.regex.Pattern;

/** Applies deterministic routing for requests that must not depend on model classification alone. */
public final class AgentIntentResolver {
    private static final Pattern DIRECT_COMMAND = Pattern.compile(
            "(?i)^\\s*(mvn|gradle|gradlew|npm|pnpm|yarn|python|py|java|git)\\s+.+");
    private static final Pattern EXECUTION_REQUEST = Pattern.compile(
            "(请|你|帮我|替我|开始|现在|立即|直接).{0,8}(运行|执行|测试|构建|编译|打包|跑一下)"
                    + "|(运行|执行|测试|构建|编译|打包|跑一下).{0,8}(此|这个|该|代码|文件|项目|命令|测试)"
                    + "|调用.{0,20}(runcommand|命令工具).{0,12}(运行|执行)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern EXPLICIT_MODIFICATION_REQUEST = Pattern.compile(
            "(?i)(?:请|帮我|替我|现在|直接).{0,16}(?:修改|新增|创建|生成|实现|重构|修复|删除|替换|写入|添加|改成)"
                    + "|(?:修改|新增|创建|生成|实现|重构|修复|删除|替换|写入|添加|改成).{0,24}"
                    + "(?:文件|代码|类|方法|接口|页面|功能|\\.[a-z0-9]+)",
            Pattern.CASE_INSENSITIVE);

    private AgentIntentResolver() {
    }

    public static String resolve(AgentIntent intent, String requirement) {
        if (isExecutionRequest(requirement)) {
            return "execute";
        }
        String value = intent == null || intent.getIntent() == null
                ? "" : intent.getIntent().trim().toLowerCase(Locale.ENGLISH);
        if ("modify".equals(value) || "inspect".equals(value)
                || "chat".equals(value) || "execute".equals(value)) {
            return value;
        }
        return "inspect";
    }

    public static boolean isExecutionRequest(String requirement) {
        String value = requirement == null ? "" : requirement.trim();
        if (value.length() == 0) {
            return false;
        }
        String lower = value.toLowerCase(Locale.ENGLISH);
        if (lower.contains("runcommand")) {
            return true;
        }
        if ((value.contains("如何") || value.contains("怎么") || value.contains("怎样"))
                && !value.contains("帮我") && !value.contains("你来") && !value.contains("请执行")
                && !value.contains("请运行")) {
            return false;
        }
        return DIRECT_COMMAND.matcher(value).matches() || EXECUTION_REQUEST.matcher(value).find();
    }

    /**
     * This is only a safety guard for an explicit write request. General task planning remains
     * model-driven, but the client must not accept a plain-text "finished" reply as a code change.
     */
    public static boolean isFileOperationRequest(String requirement){
        String value=requirement==null?"":requirement;
        return value.matches("(?is).*(删除|剪切|移动|重命名|复制|恢复).*(文件|目录|文件夹|[\\w-]+\\.[a-z0-9]+).*")&&!value.matches("(?s).*(代码|方法|函数|字段|内容|语句|注释|属性|文件中).*" );
    }
    public static boolean isExplicitModificationRequest(String requirement) {
        String value = requirement == null ? "" : requirement.trim();
        if (value.length() == 0 || value.contains("如何") || value.contains("怎么")
                || value.contains("为什么") || value.contains("解释") || value.contains("介绍")) {
            return false;
        }
        if(isFileOperationRequest(value))return false;
        return EXPLICIT_MODIFICATION_REQUEST.matcher(value).find();
    }
}

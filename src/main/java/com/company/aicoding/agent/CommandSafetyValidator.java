package com.company.aicoding.agent;

import java.util.Locale;
import java.util.regex.Pattern;

/** Validates commands before they are offered to the local Windows shell. */
public final class CommandSafetyValidator {
    private static final int MAX_COMMAND_LENGTH = 2000;
    private static final Pattern DANGEROUS_COMMAND = Pattern.compile(
            "(^|[\\s\\\\/])(?:del|erase|rd|rmdir|format|diskpart|shutdown|restart-computer|" +
                    "taskkill|takeown|icacls|cipher|reg|regedit|sc|schtasks)(?=\\s|$|[\\\\/])",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern DANGEROUS_SEQUENCE = Pattern.compile(
            "(?i)(git\\s+reset\\s+--hard|git\\s+clean(?:\\s|$)|svn\\s+(?:commit|delete|revert)|" +
                    "rm\\s+-[^\\r\\n]*r|chmod\\s+|chown\\s+|powershell(?:\\.exe)?\\s|" +
                    "pwsh(?:\\.exe)?\\s|wscript(?:\\.exe)?\\s|cscript(?:\\.exe)?\\s|" +
                    "mshta(?:\\.exe)?\\s|rundll32(?:\\.exe)?\\s|cmd(?:\\.exe)?\\s|call\\s)");

    private CommandSafetyValidator() {
    }
    /** This is a review boundary, NOT an operating-system sandbox. Call only with UI authorization. */
    public static String validateConfirmedCommand(String command){
        if(command==null||command.trim().isEmpty())return "命令不能为空。";
        if(command.length()>16000)return "命令超过16000字符，请拆分执行。";
        for(char c:command.toCharArray())if(Character.isISOControl(c)&&c!='\t')return "命令包含控制字符，请拆成独立命令。";
        if(Pattern.compile("(?i)(?:^|[\\s;&|/\\\\])(?:format|diskpart|shutdown|restart-computer|bcdedit|cipher)(?:[\\s.]|$)").matcher(command).find())return "禁止磁盘、启动配置或关机等系统危险命令。";
        if(Pattern.compile("(?i)(?:^|[\\s;&|])(?:del|erase|rd|rmdir|rm|remove-item)(?:[\\s.]|$)|git\\s+(?:clean|reset\\s+--hard)").matcher(command).find())return "删除请使用可恢复 deleteFile 工具；不通过终端执行不可恢复删除或清理。";
        return "";
    }

    public static String validate(String command) {
        return validate(command, false);
    }

    /** Shell composition is enabled only after the UI displays the command for approval. */
    public static String validate(String command, boolean allowShellFeatures) {
        if (command == null || command.trim().length() == 0) {
            return "命令不能为空。";
        }
        if (command.length() > MAX_COMMAND_LENGTH) {
            return "命令过长，最多允许 " + MAX_COMMAND_LENGTH + " 个字符。";
        }
        for (int i = 0; i < command.length(); i++) {
            char ch = command.charAt(i);
            if (Character.isISOControl(ch) && ch != '\t' && ch != ' ') {
                return "命令包含不允许的控制字符。";
            }
        }

        String normalized = command.trim().toLowerCase(Locale.ENGLISH);
        if (!allowShellFeatures && (normalized.indexOf("&&") >= 0 || normalized.indexOf("||") >= 0
                || normalized.indexOf('&') >= 0 || normalized.indexOf('|') >= 0
                || normalized.indexOf(';') >= 0 || normalized.indexOf('>') >= 0
                || normalized.indexOf('<') >= 0)) {
            return "暂不允许命令串联、管道或重定向。每次只执行一条直接命令。";
        }
        if (normalized.indexOf("..") >= 0 || normalized.indexOf("\\\\") >= 0
                || Pattern.compile("[a-z]:[\\\\/]").matcher(normalized).find()) {
            return "命令不能通过绝对路径或上级路径访问项目目录之外的内容。";
        }
        if (DANGEROUS_COMMAND.matcher(normalized).find()) {
            return "该命令可能删除文件、修改系统或终止进程，已被安全策略禁止。";
        }
        if (DANGEROUS_SEQUENCE.matcher(normalized).find()) {
            return "该命令可能执行危险操作或再次启动不受控脚本，已被安全策略禁止。";
        }
        return "";
    }
}

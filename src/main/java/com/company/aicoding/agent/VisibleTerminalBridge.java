package com.company.aicoding.agent;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * A Windows 7 compatible terminal bridge. The command runs once in a visible cmd window while
 * PowerShell mirrors its stdout/stderr to a local log that the Agent can read as tool evidence.
 */
public final class VisibleTerminalBridge {
    private static final int MAX_OUTPUT_CHARS = 24000;
    private static final int MAX_TIMEOUT_SECONDS = 1800;
    private static final int MAX_WAIT_MILLIS = 5000;

    public interface OutputListener {
        void onOutput(String delta);
    }

    private final Map<String, Session> sessions = new LinkedHashMap<String, Session>();

    public synchronized CommandResult execute(File projectRoot, String command, int timeoutSeconds,
                                              OutputListener listener) throws IOException, InterruptedException {
        Session session = createSession(projectRoot, command, timeoutSeconds, listener);
        long deadline = System.currentTimeMillis() + session.timeoutSeconds * 1000L;
        while (System.currentTimeMillis() < deadline) {
            refreshOutput(session);
            Integer exitCode = readExitCode(session);
            if (exitCode != null) {
                return new CommandResult(session.root, session.command, exitCode, false, outputText(session));
            }
            Thread.sleep(80L);
        }
        stopProcessTree(session.terminal);
        refreshOutput(session);
        return new CommandResult(session.root, session.command, -1, true, outputText(session));
    }

    public synchronized SessionResult startSession(File projectRoot, String command, int timeoutSeconds,
                                                   int waitMillis, OutputListener listener)
            throws IOException, InterruptedException {
        Session session = createSession(projectRoot, command, timeoutSeconds, listener);
        sessions.put(session.id, session);
        return snapshot(session, waitMillis);
    }

    public synchronized SessionResult readSession(String sessionId, int waitMillis)
            throws IOException, InterruptedException {
        return snapshot(requiredSession(sessionId), waitMillis);
    }

    /** The visible terminal owns stdin; the user interacts directly in that window. */
    public synchronized SessionResult writeSessionInput(String sessionId, String input, boolean appendNewline,
                                                         int waitMillis)
            throws IOException, InterruptedException {
        SessionResult result = snapshot(requiredSession(sessionId), waitMillis);
        return result.withNotice("输入由可见终端中的用户直接完成；客户端没有伪造键盘输入。");
    }

    public synchronized SessionResult stopSession(String sessionId) throws IOException, InterruptedException {
        Session session = requiredSession(sessionId);
        stopProcessTree(session.terminal);
        session.stopped = true;
        return snapshot(session, 0);
    }

    public synchronized void stopAllSessions() {
        for (Session session : sessions.values()) {
            stopProcessTree(session.terminal);
            session.stopped = true;
        }
        sessions.clear();
    }

    private Session createSession(File projectRoot, String command, int requestedTimeout,
                                  OutputListener listener) throws IOException {
        if (projectRoot == null || !projectRoot.isDirectory()) {
            throw new IOException("当前项目目录不存在或不是目录。");
        }
        String validation = CommandSafetyValidator.validateConfirmedCommand(command);
        if (validation.length() > 0) {
            throw new IOException(validation);
        }
        File root = projectRoot.getCanonicalFile();
        Path base = new File(System.getProperty("java.io.tmpdir"), "ai-coding-client-terminal").toPath();
        Files.createDirectories(base);
        Path directory = Files.createTempDirectory(base, "session-");
        Path commandFile = directory.resolve("command.cmd");
        Path logFile = directory.resolve("terminal.log");
        Path statusFile = directory.resolve("status.txt");
        Path scriptFile = directory.resolve("run.ps1");
        writeCommandFile(commandFile, command.trim());
        writePowerShellFile(scriptFile, root, commandFile, logFile, statusFile);

        String launch = "powershell.exe -NoProfile -ExecutionPolicy Bypass -File \""
                + scriptFile.toAbsolutePath().toString() + "\"";
        // javaw/Swing has no parent console. START forces a new foreground cmd window,
        // rather than letting the command inherit an invisible background host.
        String visibleCommand = "start \"AI Coding for Win7命令\" /wait cmd.exe /d /k " + launch;
        Process terminal = new ProcessBuilder("cmd.exe", "/d", "/c", visibleCommand)
                .directory(root).start();
        return new Session(UUID.randomUUID().toString(), root, command.trim(), terminal, normalizeTimeout(requestedTimeout),
                logFile, statusFile, listener);
    }

    private void writeCommandFile(Path commandFile, String command) throws IOException {
        String body = "@echo off\r\n" + command + "\r\nexit /b %errorlevel%\r\n";
        Files.write(commandFile, body.getBytes(Charset.defaultCharset()));
    }

    private void writePowerShellFile(Path scriptFile, File root, Path commandFile, Path logFile,
                                     Path statusFile) throws IOException {
        String script = "$ErrorActionPreference = 'Continue'\r\n"
                + "Set-Location -LiteralPath '" + ps(root.getAbsolutePath()) + "'\r\n"
                + "& cmd.exe /d /s /c ('call \"" + ps(commandFile.toAbsolutePath().toString())
                + "\"') 2>&1 | Tee-Object -FilePath '" + ps(logFile.toAbsolutePath().toString()) + "'\r\n"
                + "$code = $LASTEXITCODE\r\n"
                + "Set-Content -LiteralPath '" + ps(statusFile.toAbsolutePath().toString())
                + "' -Value ('exitCode=' + $code) -Encoding ASCII\r\n"
                + "Write-Host ('[AI Coding for Win7] 命令已结束，退出码：' + $code)\r\n"
                + "exit $code\r\n";
        byte[] content = script.getBytes(StandardCharsets.UTF_16LE);
        OutputStream output = Files.newOutputStream(scriptFile);
        try {
            output.write(0xff);
            output.write(0xfe);
            output.write(content);
        } finally {
            output.close();
        }
    }

    private String ps(String value) {
        return value == null ? "" : value.replace("'", "''");
    }

    private SessionResult snapshot(Session session, int requestedWaitMillis) throws IOException, InterruptedException {
        int waitMillis = Math.max(0, Math.min(requestedWaitMillis, MAX_WAIT_MILLIS));
        long deadline = System.currentTimeMillis() + waitMillis;
        do {
            refreshOutput(session);
            if (readExitCode(session) != null) {
                break;
            }
            if (System.currentTimeMillis() >= deadline) {
                break;
            }
            Thread.sleep(80L);
        } while (true);
        if (System.currentTimeMillis() - session.startedAt > session.timeoutSeconds * 1000L
                && readExitCode(session) == null) {
            stopProcessTree(session.terminal);
            session.timedOut = true;
        }
        refreshOutput(session);
        Integer exitCode = readExitCode(session);
        boolean running = exitCode == null && !session.timedOut && !session.stopped;
        return new SessionResult(session.id, session.root, session.command, running, session.timedOut,
                session.stopped, exitCode, consumeDelta(session)).withNotice("完整终端日志："+session.logFile+"；较早输出不持续放入模型上下文，必要时经授权按需查询。");
    }

    private void refreshOutput(Session session) throws IOException {
        if (!Files.isRegularFile(session.logFile)) {
            return;
        }
        long length=Files.size(session.logFile);if(length==session.logBytes||length<2)return;
        String delta;
        try(java.io.RandomAccessFile input=new java.io.RandomAccessFile(session.logFile.toFile(),"r")){
            if(session.logBytes==0||length<session.logBytes){
                int a=input.read(),b=input.read();session.logCharset=a==255&&b==254?StandardCharsets.UTF_16LE:a==254&&b==255?StandardCharsets.UTF_16BE:Charset.defaultCharset();
                session.logBytes=(a==255&&b==254)||(a==254&&b==255)?2:0;
                if(a==239&&b==187&&input.read()==191){session.logCharset=StandardCharsets.UTF_8;session.logBytes=3;}
            }
            long start=Math.max(session.logBytes,length-262144);
            boolean unicode=session.logCharset.equals(StandardCharsets.UTF_16LE)||session.logCharset.equals(StandardCharsets.UTF_16BE);
            if(unicode&&start%2!=0)start++;
            long end=unicode?length-length%2:length;int count=(int)Math.max(0,end-start);byte[] bytes=new byte[count];input.seek(start);input.readFully(bytes);
            delta=(start>session.logBytes?"[日志增长较快，本次只展示最近部分；完整内容保存在本地日志]\n":"")+new String(bytes,session.logCharset);session.logBytes=end;
        }
        session.output.append(delta);int excess=Math.max(0,session.output.length()-MAX_OUTPUT_CHARS);
        if(excess>0){session.output.delete(0,excess);session.readOffset=Math.max(0,session.readOffset-excess);}
        if(session.listener!=null&&!delta.isEmpty())session.listener.onOutput(delta);
    }

    private String consumeDelta(Session session) {
        int end = session.output.length();
        String delta = session.readOffset >= end ? "" : session.output.substring(session.readOffset, end);
        session.readOffset = end;
        return delta;
    }

    private Integer readExitCode(Session session) throws IOException {
        if (!Files.isRegularFile(session.statusFile)) {
            return null;
        }
        String value = new String(Files.readAllBytes(session.statusFile), StandardCharsets.US_ASCII).trim();
        if (!value.startsWith("exitCode=")) {
            return null;
        }
        try {
            return Integer.valueOf(value.substring("exitCode=".length()).trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private Session requiredSession(String sessionId) throws IOException {
        Session session = sessions.get(sessionId == null ? "" : sessionId.trim());
        if (session == null) {
            throw new IOException("命令会话不存在或已经结束：" + sessionId);
        }
        return session;
    }

    private int normalizeTimeout(int requested) {
        return requested <= 0 ? 120 : Math.min(requested, MAX_TIMEOUT_SECONDS);
    }

    private void stopProcessTree(Process process) {
        if (process == null || !process.isAlive()) {
            return;
        }
        // Process#pid is unavailable on Java 8. Closing this cmd host is the safe, portable
        // fallback; the visible terminal also tells the user they can use Ctrl+C if needed.
        process.destroyForcibly();
    }

    private String outputText(Session session) {
        return (session.output.length() == 0 ? "（命令尚未产生输出）" : session.output.toString())+"\n[仅供快速查看，长日志可能只保留尾部；完整日志："+session.logFile+"]";
    }

    public static final class CommandResult {
        private final File root;
        private final String command;
        private final int exitCode;
        private final boolean timedOut;
        private final String output;

        private CommandResult(File root, String command, int exitCode, boolean timedOut, String output) {
            this.root = root;
            this.command = command;
            this.exitCode = exitCode;
            this.timedOut = timedOut;
            this.output = output;
        }

        public String toToolResult() {
            String state = timedOut ? "timed_out" : (exitCode == 0 ? "completed" : "failed");
            return "COMMAND_RESULT state=" + state + "\n工作目录：" + root.getAbsolutePath()
                    + "\n命令：" + command + "\n退出码：" + exitCode + "\n输出：\n" + output;
        }
    }

    public static final class SessionResult {
        private final String sessionId;
        private final File root;
        private final String command;
        private final boolean running;
        private final boolean timedOut;
        private final boolean stopped;
        private final Integer exitCode;
        private final String output;
        private final String notice;

        private SessionResult(String sessionId, File root, String command, boolean running, boolean timedOut,
                              boolean stopped, Integer exitCode, String output) {
            this(sessionId, root, command, running, timedOut, stopped, exitCode, output, "");
        }

        private SessionResult(String sessionId, File root, String command, boolean running, boolean timedOut,
                              boolean stopped, Integer exitCode, String output, String notice) {
            this.sessionId = sessionId;
            this.root = root;
            this.command = command;
            this.running = running;
            this.timedOut = timedOut;
            this.stopped = stopped;
            this.exitCode = exitCode;
            this.output = output == null ? "" : output;
            this.notice = notice == null ? "" : notice;
        }

        private SessionResult withNotice(String value) {
            return new SessionResult(sessionId, root, command, running, timedOut, stopped, exitCode, output, value);
        }

        public String toToolResult() {
            String state = timedOut ? "timed_out" : stopped ? "stopped"
                    : running ? "running" : (exitCode != null && exitCode.intValue() == 0 ? "completed" : "failed");
            return "COMMAND_SESSION state=" + state + " id=" + sessionId + "\n工作目录：" + root.getAbsolutePath()
                    + "\n命令：" + command + (exitCode == null ? "" : "\n退出码：" + exitCode)
                    + "\n本次新增输出：\n" + (output.length() == 0 ? "（暂无新输出）" : output)
                    + (notice.length() == 0 ? "" : "\n说明：" + notice);
        }
    }

    private static final class Session {
        private final String id;
        private final File root;
        private final String command;
        private final Process terminal;
        private final int timeoutSeconds;
        private final Path logFile;
        private final Path statusFile;
        private final OutputListener listener;
        private final long startedAt = System.currentTimeMillis();
        private final StringBuilder output = new StringBuilder();
        private int readOffset;
        private long logBytes;
        private Charset logCharset=Charset.defaultCharset();
        private boolean timedOut;
        private boolean stopped;

        private Session(String id, File root, String command, Process terminal, int timeoutSeconds,
                        Path logFile, Path statusFile, OutputListener listener) {
            this.id = id;
            this.root = root;
            this.command = command;
            this.terminal = terminal;
            this.timeoutSeconds = timeoutSeconds;
            this.logFile = logFile;
            this.statusFile = statusFile;
            this.listener = listener;
        }
    }
}

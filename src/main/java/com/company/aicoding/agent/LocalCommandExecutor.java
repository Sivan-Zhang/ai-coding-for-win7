package com.company.aicoding.agent;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/** Executes confirmed commands and manages short-lived interactive command sessions. */
public class LocalCommandExecutor {
    private static final int MAX_OUTPUT_CHARS = 20000;
    private static final int MAX_INPUT_CHARS = 4000;
    private static final int MAX_TIMEOUT_SECONDS = 1800;
    private final boolean reviewedCommands;
    public LocalCommandExecutor(){this(false);}
    public LocalCommandExecutor(boolean reviewedCommands){this.reviewedCommands=reviewedCommands;}
    private static final int MAX_WAIT_MILLIS = 5000;

    private final Map<String, CommandSession> sessions = new LinkedHashMap<String, CommandSession>();

    public interface OutputListener {
        void onOutput(String delta);
    }

    public CommandResult execute(File projectRoot, String command, int requestedTimeoutSeconds)
            throws IOException, InterruptedException {
        return execute(projectRoot, command, requestedTimeoutSeconds, null);
    }

    public CommandResult execute(File projectRoot, String command, int requestedTimeoutSeconds,
                                 OutputListener listener) throws IOException, InterruptedException {
        Process process = startProcess(projectRoot, command);
        int timeoutSeconds = normalizeTimeout(requestedTimeoutSeconds);
        StringBuilder output = new StringBuilder();
        Thread reader = startOutputReader(process.getInputStream(), output, "ai-command-output-reader", listener);

        boolean completed;
        try {
            completed = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
        } catch (InterruptedException ex) {
            process.destroyForcibly();
            throw ex;
        }
        if (!completed) {
            process.destroyForcibly();
            joinReader(reader, 2000L);
            return new CommandResult(-1, true, outputText(output));
        }
        joinReader(reader, 2000L);
        return new CommandResult(process.exitValue(), false, outputText(output));
    }

    public synchronized SessionResult startSession(File projectRoot, String command, int requestedTimeoutSeconds,
                                                   int waitMillis) throws IOException, InterruptedException {
        return startSession(projectRoot, command, requestedTimeoutSeconds, waitMillis, null);
    }

    public synchronized SessionResult startSession(File projectRoot, String command, int requestedTimeoutSeconds,
                                                   int waitMillis, OutputListener listener)
            throws IOException, InterruptedException {
        Process process = startProcess(projectRoot, command);
        String id = UUID.randomUUID().toString();
        CommandSession session = new CommandSession(id, projectRoot.getCanonicalFile(), command.trim(), process,
                normalizeTimeout(requestedTimeoutSeconds));
        session.reader = startOutputReader(process.getInputStream(), session.output,
                "ai-command-session-" + id.substring(0, 8), listener,trim->{session.readOffset=Math.max(0,session.readOffset-trim);session.truncated=true;});
        sessions.put(id, session);
        return readSession(id, waitMillis);
    }

    public synchronized SessionResult writeSessionInput(String sessionId, String input, boolean appendNewline,
                                                        int waitMillis) throws IOException, InterruptedException {
        CommandSession session = requiredSession(sessionId);
        enforceTimeout(session);
        if (!session.process.isAlive()) {
            return snapshot(session);
        }
        String value = input == null ? "" : input;
        if (value.length() > MAX_INPUT_CHARS) {
            throw new IOException("单次命令输入过长，最多允许 " + MAX_INPUT_CHARS + " 个字符。");
        }
        OutputStream stream = session.process.getOutputStream();
        stream.write(value.getBytes(Charset.defaultCharset()));
        if (appendNewline) {
            stream.write(System.lineSeparator().getBytes(Charset.defaultCharset()));
        }
        stream.flush();
        return readSession(sessionId, waitMillis);
    }

    /** Human input must not consume the model's unread output cursor. */
    public synchronized void writeUserInput(String sessionId,String value)throws IOException{
        CommandSession session=requiredSession(sessionId);enforceTimeout(session);
        if(!session.process.isAlive())throw new IOException("命令会话已结束");
        if(value.length()>MAX_INPUT_CHARS)throw new IOException("单次输入超过4000字符");
        OutputStream stream=session.process.getOutputStream();stream.write((value+System.lineSeparator()).getBytes(Charset.defaultCharset()));stream.flush();
    }

    public synchronized SessionResult readSession(String sessionId, int waitMillis)
            throws IOException, InterruptedException {
        CommandSession session = requiredSession(sessionId);
        int boundedWait = Math.max(0, Math.min(waitMillis, MAX_WAIT_MILLIS));
        long deadline = System.currentTimeMillis() + boundedWait;
        while (System.currentTimeMillis() < deadline) {
            enforceTimeout(session);
            synchronized (session.output) {
                if (session.output.length() > session.readOffset) {
                    break;
                }
            }
            if (!session.process.isAlive()) {
                break;
            }
            Thread.sleep(50L);
        }
        enforceTimeout(session);
        return snapshot(session);
    }

    public synchronized SessionResult stopSession(String sessionId) throws IOException, InterruptedException {
        CommandSession session = requiredSession(sessionId);
        if (session.process.isAlive()) {
            session.process.destroyForcibly();
            session.stopped = true;
        }
        joinReader(session.reader, 1000L);
        return snapshot(session);
    }

    public synchronized void stopAllSessions() {
        for (CommandSession session : sessions.values()) {
            if (session.process.isAlive()) {
                session.process.destroyForcibly();
                session.stopped = true;
            }
        }
        sessions.clear();
    }

    private Process startProcess(File projectRoot, String command) throws IOException {
        if (projectRoot == null || !projectRoot.isDirectory()) {
            throw new IOException("当前项目目录不存在或不是目录。");
        }
        String validationError = reviewedCommands?CommandSafetyValidator.validateConfirmedCommand(command):CommandSafetyValidator.validate(command, true);
        if (validationError.length() > 0) {
            throw new IOException(validationError);
        }
        ProcessBuilder builder = new ProcessBuilder("cmd.exe", "/d", "/s", "/c", command.trim());
        builder.directory(projectRoot.getCanonicalFile());
        builder.redirectErrorStream(true);
        PythonRuntime.apply(builder);
        return builder.start();
    }

    private int normalizeTimeout(int requestedTimeoutSeconds) {
        return requestedTimeoutSeconds <= 0 ? 120 : Math.min(requestedTimeoutSeconds, MAX_TIMEOUT_SECONDS);
    }

    private CommandSession requiredSession(String sessionId) throws IOException {
        String id = sessionId == null ? "" : sessionId.trim();
        CommandSession session = sessions.get(id);
        if (session == null) {
            throw new IOException("命令会话不存在或已经结束：" + id);
        }
        return session;
    }

    /** Read state without consuming output needed by the model. */
    public synchronized String sessionState(String sessionId) throws IOException {
        CommandSession session=requiredSession(sessionId);enforceTimeout(session);
        if(session.timedOut)return "超时";
        if(session.stopped)return "已停止";
        return session.process.isAlive()?"运行中":"退出码 "+session.process.exitValue();
    }

    private void enforceTimeout(CommandSession session) {
        if (session.process.isAlive()
                && System.currentTimeMillis() - session.startedAt > session.timeoutSeconds * 1000L) {
            session.process.destroyForcibly();
            session.timedOut = true;
        }
    }

    private SessionResult snapshot(CommandSession session) throws InterruptedException {
        if (!session.process.isAlive()) {
            joinReader(session.reader, 500L);
        }
        String delta;
        synchronized (session.output) {
            int end = session.output.length();
            delta = session.readOffset >= end ? "" : session.output.substring(session.readOffset, end);
            if(session.truncated){delta="[内存仅保留最近输出；较早内容请查本地命令日志]\n"+delta;session.truncated=false;}
            session.readOffset = end;
        }
        Integer exitCode = null;
        if (!session.process.isAlive()) {
            try {
                exitCode = session.process.exitValue();
            } catch (IllegalThreadStateException ignored) {
            }
        }
        return new SessionResult(session.id, session.root, session.command, session.process.isAlive(),
                session.timedOut, session.stopped, exitCode, delta);
    }

    private Thread startOutputReader(InputStream stream, StringBuilder output, String name, OutputListener listener) {
        return startOutputReader(stream,output,name,listener,null);
    }
    private Thread startOutputReader(InputStream stream,StringBuilder output,String name,OutputListener listener,java.util.function.IntConsumer trim){
        Thread reader = new Thread(new OutputReader(stream, output, listener,trim), name);
        reader.setDaemon(true);
        reader.start();
        return reader;
    }

    private void joinReader(Thread reader, long millis) throws InterruptedException {
        if (reader != null) {
            reader.join(millis);
        }
    }

    private String outputText(StringBuilder output) {
        synchronized (output) {
            if (output.length() == 0) {
                return "（命令没有输出）";
            }
            if (output.length() <= MAX_OUTPUT_CHARS) {
                return output.toString();
            }
            return output.substring(0, MAX_OUTPUT_CHARS) + "\n...（输出已截断）";
        }
    }

    public static final class CommandResult {
        private final int exitCode;
        private final boolean timedOut;
        private final String output;

        private CommandResult(int exitCode, boolean timedOut, String output) {
            this.exitCode = exitCode;
            this.timedOut = timedOut;
            this.output = output;
        }

        public int getExitCode() {
            return exitCode;
        }

        public boolean isTimedOut() {
            return timedOut;
        }

        public String getOutput() {
            return output;
        }

        public String toToolResult(File projectRoot, String command) {
            StringBuilder result = new StringBuilder();
            result.append("COMMAND_RESULT state=").append(timedOut?"timed_out":exitCode==0?"completed":"failed").append('\n');
            result.append("工作目录：").append(projectRoot.getAbsolutePath()).append('\n');
            result.append("命令：").append(command).append('\n');
            if (timedOut) {
                result.append("状态：执行超时，进程已终止\n");
            } else {
                result.append("退出码：").append(exitCode).append('\n');
            }
            result.append("输出：\n").append(output);
            return result.toString();
        }
    }

    public static final class SessionResult {
        private final String sessionId;
        private final File projectRoot;
        private final String command;
        private final boolean running;
        private final boolean timedOut;
        private final boolean stopped;
        private final Integer exitCode;
        private final String output;

        private SessionResult(String sessionId, File projectRoot, String command, boolean running,
                              boolean timedOut, boolean stopped, Integer exitCode, String output) {
            this.sessionId = sessionId;
            this.projectRoot = projectRoot;
            this.command = command;
            this.running = running;
            this.timedOut = timedOut;
            this.stopped = stopped;
            this.exitCode = exitCode;
            this.output = output == null ? "" : output;
        }

        public String getSessionId() {
            return sessionId;
        }

        public boolean isRunning() {
            return running;
        }

        public String getOutput() {
            return output;
        }

        public Integer getExitCode() {
            return exitCode;
        }

        public String toToolResult() {
            StringBuilder result = new StringBuilder();
            result.append("COMMAND_SESSION state=").append(timedOut?"timed_out":stopped?"stopped":running?"running":exitCode!=null&&exitCode==0?"completed":"failed").append('\n');
            result.append("命令会话：").append(sessionId).append('\n');
            result.append("工作目录：").append(projectRoot.getAbsolutePath()).append('\n');
            result.append("命令：").append(command).append('\n');
            if (timedOut) {
                result.append("状态：执行超时，进程已终止\n");
            } else if (stopped) {
                result.append("状态：已停止\n");
            } else if (running) {
                result.append("状态：运行中，可继续读取输出或写入 stdin\n");
            } else {
                result.append("状态：已结束，退出码=").append(exitCode).append('\n');
            }
            result.append("本次新增输出：\n")
                    .append(output.length() == 0 ? "（暂无新输出）" : output);
            return result.toString();
        }
    }

    private static final class CommandSession {
        private final String id;
        private final File root;
        private final String command;
        private final Process process;
        private final int timeoutSeconds;
        private final long startedAt = System.currentTimeMillis();
        private final StringBuilder output = new StringBuilder();
        private Thread reader;
        private int readOffset;
        private boolean timedOut;
        private boolean stopped;
        private boolean truncated;

        private CommandSession(String id, File root, String command, Process process, int timeoutSeconds) {
            this.id = id;
            this.root = root;
            this.command = command;
            this.process = process;
            this.timeoutSeconds = timeoutSeconds;
        }
    }

    private static final class OutputReader implements Runnable {
        private final InputStream inputStream;
        private final StringBuilder output;
        private final OutputListener listener;
        private final java.util.function.IntConsumer trim;

        private OutputReader(InputStream inputStream, StringBuilder output, OutputListener listener,java.util.function.IntConsumer trim) {
            this.inputStream = inputStream;
            this.output = output;
            this.listener = listener;
            this.trim=trim;
        }

        @Override
        public void run() {
            BufferedReader reader = null;
            try {
                reader = new BufferedReader(new InputStreamReader(inputStream, Charset.defaultCharset()));
                char[] buffer = new char[1024];
                int length;
                while ((length = reader.read(buffer)) >= 0) {
                    String delta = new String(buffer,0,length);
                    synchronized (output) {
                        if(trim!=null){
                            output.append(buffer,0,length);int excess=Math.max(0,output.length()-MAX_OUTPUT_CHARS);
                            if(excess>0){output.delete(0,excess);trim.accept(excess);}
                        }else if (output.length() < MAX_OUTPUT_CHARS + 256) {
                            int accepted = Math.min(length, MAX_OUTPUT_CHARS + 256 - output.length());
                            output.append(buffer, 0, accepted);
                        }
                    }
                    if (listener != null && delta.length() > 0) {
                        listener.onOutput(delta);
                    }
                }
            } catch (IOException ignored) {
                synchronized (output) {
                    if (output.length() == 0) {
                        output.append("读取命令输出失败。");
                    }
                }
            } finally {
                if (reader != null) {
                    try {
                        reader.close();
                    } catch (IOException ignored) {
                    }
                }
            }
        }
    }
}

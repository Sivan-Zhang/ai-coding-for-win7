package com.company.aicoding.ui;

import com.company.aicoding.office.OfficePowerShell;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.Kernel32Util;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinUser;
import com.sun.jna.ptr.IntByReference;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/** Reads the active browser document through Windows accessibility. */
final class BrowserDocumentCapture {
    static String readActiveTab() throws IOException {
        if (!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("windows")) {
            throw new IOException("自动提取目前支持 Windows。");
        }
        long handle = findBrowserWindow();
        if (handle == 0) throw new IOException("请打开网页所在的浏览器窗口，再切回灵犀提取。");
        Path job = Files.createTempDirectory("codewise-browser-");
        Path script = job.resolve("read-document.ps1");
        Path output = job.resolve("document.txt");
        Process process = null;
        try {
            try (InputStream source = BrowserDocumentCapture.class.getResourceAsStream("/read-browser-document.ps1")) {
                if (source == null) throw new IOException("网页自动提取组件缺失。");
                Files.copy(source, script);
            }
            File shell = OfficePowerShell.resolve(false);
            File discard = new File("NUL");
            process = new ProcessBuilder(shell.getPath(), "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden",
                    "-File", script.toString(), "-WindowHandle", Long.toString(handle), "-OutputFile", output.toString())
                    .redirectOutput(discard).redirectError(discard).start();
            if (!process.waitFor(12, TimeUnit.SECONDS)) throw new IOException("读取网页超时，请确认页面已加载后重试。");
            int code = process.exitValue();
            if (code == 3 || code == 4) throw new IOException("浏览器未提供可读取的正文。请确认当前标签页已加载。");
            if (code != 0 || !Files.isRegularFile(output) || Files.size(output) > 200_000) {
                throw new IOException("Windows 无法读取此标签页，请检查浏览器或 PowerShell 是否受限。");
            }
            return previewText(new String(Files.readAllBytes(output), StandardCharsets.UTF_8));
        } catch (InterruptedException cancelled) {
            Thread.currentThread().interrupt();
            throw new IOException("网页提取已取消。", cancelled);
        } finally {
            if (process != null && process.isAlive()) process.destroyForcibly();
            Files.deleteIfExists(output);
            Files.deleteIfExists(script);
            Files.deleteIfExists(job);
        }
    }

    static String previewText(String result) throws IOException {
        String[] fields = result.split("\n", 3);
        if (fields.length != 3 || !("COMPLETE".equals(fields[0]) || "PARTIAL".equals(fields[0]))
                || fields[2].trim().isEmpty()) {
            throw new IOException("浏览器未提供可读取的正文。");
        }
        return fields[1] + "\n\n" + fields[2].trim()
                + ("PARTIAL".equals(fields[0]) ? "\n\n[网页较长，本次提取了前部内容。]" : "");
    }

    private static long findBrowserWindow() {
        long[] result = {0};
        User32 user = User32.INSTANCE;
        user.EnumWindows((window, unused) -> {
            if (!user.IsWindowVisible(window) || user.GetWindowTextLength(window) == 0) return true;
            char[] className = new char[100];
            user.GetClassName(window, className, className.length);
            String type = com.sun.jna.Native.toString(className);
            boolean ie = type.equals("IEFrame");
            if (!ie && !type.startsWith("Chrome_WidgetWin_") && !type.equals("MozillaWindowClass")) return true;
            WinUser.WINDOWPLACEMENT placement = new WinUser.WINDOWPLACEMENT();
            if (!user.GetWindowPlacement(window, placement).booleanValue() || placement.showCmd == WinUser.SW_SHOWMINIMIZED) return true;
            IntByReference pid = new IntByReference();
            user.GetWindowThreadProcessId(window, pid);
            try {
                String image = Kernel32Util.QueryFullProcessImageName(pid.getValue(), 0);
                if (!(ie && new File(image).getName().equalsIgnoreCase("iexplore.exe")) && OfficeBrowser.rank(image, "") < 0) return true;
            } catch (RuntimeException denied) {
                return true;
            }
            result[0] = Pointer.nativeValue(window.getPointer());
            return false;
        }, null);
        return result[0];
    }
}

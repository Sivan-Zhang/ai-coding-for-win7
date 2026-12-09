package com.company.aicoding.ui;

import com.company.aicoding.config.AppConfig;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HWND;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.function.Supplier;

/** Reads an exposed Windows text selection after a completed mouse drag. */
final class WindowsSelectionToolbar {
    private static final String SCRIPT = "$ErrorActionPreference='Stop';"
            + "Add-Type -AssemblyName UIAutomationClient; Add-Type -AssemblyName UIAutomationTypes; Add-Type -AssemblyName WindowsBase;"
            + "while ($null -ne ($line=[Console]::ReadLine())) { try {"
            + "$t='';$q=$line.Split(',');$pt=New-Object Windows.Point;$pt.X=[int]$q[0];$pt.Y=[int]$q[1];$focus=[Windows.Automation.AutomationElement]::FocusedElement;$hit=[Windows.Automation.AutomationElement]::FromPoint($pt);foreach($node in @($focus,$hit)){$e=$node;"
            + "for($i=0;$e -and $i -lt 5;$i++){"
            + "if($e.Current.IsPassword){break};$p=$null;"
            + "if($e.TryGetCurrentPattern([Windows.Automation.TextPattern]::Pattern,[ref]$p)){"
            + "$t=($p.GetSelection() | ForEach-Object { $_.GetText(2000) }) -join [Environment]::NewLine;"
            + "if($t.Trim()){[Console]::WriteLine([Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($t)));break};"
            + "};$e=[Windows.Automation.TreeWalker]::ControlViewWalker.GetParent($e);"
            + "};if($t -and $t.Trim()){break}};}catch{};[Console]::WriteLine('.');}";

    private final JFrame owner;
    private final Supplier<AppConfig> config;
    private final ExecutorService reader = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "Windows text selection");
        thread.setDaemon(true);
        return thread;
    });
    private Process helper;
    private BufferedReader replies;
    private BufferedWriter requests;
    private JWindow popup;
    private Point pressedAt;
    private boolean pressed;
    private boolean reading;
    private String selection = "";

    static void start(JFrame owner, Supplier<AppConfig> config) {
        if (System.getProperty("os.name").startsWith("Windows")) {
            new WindowsSelectionToolbar(owner, config).startPolling();
        }
    }

    private WindowsSelectionToolbar(JFrame owner, Supplier<AppConfig> config) {
        this.owner = owner;
        this.config = config;
    }

    private void startPolling() {
        new Timer(45, e -> poll()).start();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            Process running = helper;
            if (running != null) running.destroy();
        }));
    }

    private void poll() {
        boolean down = (User32.INSTANCE.GetAsyncKeyState(1) & 0x8000) != 0;
        if (down == pressed) return;
        pressed = down;
        PointerInfo pointer = MouseInfo.getPointerInfo();
        if (pointer == null) return;
        Point cursor = pointer.getLocation();
        if (down) {
            boolean inside = popup != null && popup.isShowing() && popup.getBounds().contains(cursor);
            pressedAt = inside ? null : cursor;
            if (!inside && popup != null) popup.setVisible(false);
            return;
        }
        if (pressedAt == null || pressedAt.distance(cursor) < 6 || reading
                || !owner.isShowing() || !DesktopMascot.selectionToolbarEnabled()) return;
        HWND foreground = User32.INSTANCE.GetForegroundWindow();
        if (foreground == null) return;
        com.sun.jna.ptr.IntByReference processId = new com.sun.jna.ptr.IntByReference();
        User32.INSTANCE.GetWindowThreadProcessId(foreground, processId);
        if (processId.getValue() == com.sun.jna.platform.win32.Kernel32.INSTANCE.GetCurrentProcessId()) return;
        reading = true;
        reader.execute(() -> {
            String text = "";
            try {
                text = readSelection(cursor);
            } catch (IOException | IllegalArgumentException ex) {
                if (helper != null) helper.destroy();
                helper = null;
            }
            String captured = text;
            SwingUtilities.invokeLater(() -> {
                reading = false;
                if (!captured.isEmpty() && !pressed && DesktopMascot.selectionToolbarEnabled()
                        && foreground.equals(User32.INSTANCE.GetForegroundWindow())) show(cursor, captured);
            });
        });
    }

    private String readSelection(Point cursor) throws IOException {
        if (helper == null || !helper.isAlive()) {
            String executable = new File(System.getenv("SystemRoot"),
                    "System32/WindowsPowerShell/v1.0/powershell.exe").getPath();
            String command = Base64.getEncoder().encodeToString(SCRIPT.getBytes(StandardCharsets.UTF_16LE));
            helper = new ProcessBuilder(executable, "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden",
                    "-EncodedCommand", command).redirectErrorStream(true).start();
            replies = new BufferedReader(new InputStreamReader(helper.getInputStream(), StandardCharsets.UTF_8));
            requests = new BufferedWriter(new OutputStreamWriter(helper.getOutputStream(), StandardCharsets.UTF_8));
        }
        requests.write(cursor.x + "," + cursor.y + "\n");
        requests.flush();
        String result = "";
        String line;
        while ((line = replies.readLine()) != null && !".".equals(line.trim())) {
            if (line.length() <= 20000 && line.matches("[A-Za-z0-9+/]+={0,2}")) {
                result = new String(Base64.getDecoder().decode(line), StandardCharsets.UTF_8);
            }
        }
        return result.trim();
    }

    private void show(Point anchor, String text) {
        selection = text;
        if (popup == null) buildPopup();
        popup.pack();
        Rectangle screen = owner.getGraphicsConfiguration().getBounds();
        for (GraphicsDevice device : GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices()) {
            Rectangle candidate = device.getDefaultConfiguration().getBounds();
            if (candidate.contains(anchor)) { screen = candidate; break; }
        }
        int x = Math.max(screen.x + 8, Math.min(anchor.x - popup.getWidth()/2,
                screen.x + screen.width - popup.getWidth() - 8));
        int y = anchor.y - popup.getHeight() - 20;
        popup.setLocation(x, y < screen.y ? anchor.y + 20 : y);
        popup.setVisible(true);
    }

    private void buildPopup() {
        popup = new JWindow(owner);
        popup.setAlwaysOnTop(true);
        popup.setFocusableWindowState(false);
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 4));
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(215, 224, 236)),
                BorderFactory.createEmptyBorder(2, 4, 2, 4)));
        JPopupMenu options = new JPopupMenu();
        JMenuItem once = new JMenuItem("关闭本次");
        once.addActionListener(e -> popup.setVisible(false));
        JMenuItem disable = new JMenuItem("关闭自动操作条");
        disable.addActionListener(e -> { DesktopMascot.setSelectionToolbarEnabled(false); popup.setVisible(false); });
        options.add(once);
        options.add(disable);
        MouseAdapter rightClick = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { if (e.isPopupTrigger()) options.show(e.getComponent(), e.getX(), e.getY()); }
            @Override public void mouseReleased(MouseEvent e) { if (e.isPopupTrigger()) options.show(e.getComponent(), e.getX(), e.getY()); }
        };
        DesktopMascot.styleSelectionBar(bar);
        bar.addMouseListener(rightClick);
        for (String action : new String[]{"解释", "提问", "翻译", "×"}) {
            JButton button = new JButton(action);
            DesktopMascot.styleSelectionButton(button);
            button.addMouseListener(rightClick);
            button.addActionListener(e -> {
                if ("×".equals(action)) { popup.setVisible(false); return; }
                String text = selection;
                selection = "";
                popup.setVisible(false);
                DesktopMascot.runSelection(config, action, text);
            });
            bar.add(button);
        }
        popup.add(bar);
    }
}

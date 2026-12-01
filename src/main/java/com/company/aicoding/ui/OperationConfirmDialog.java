package com.company.aicoding.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;

/** Keeps long operation details scrollable while leaving the actions visible. */
public final class OperationConfirmDialog {
    private OperationConfirmDialog() {}

    public static boolean show(Component owner, String title, String detail) {
        return show(owner, title, detail, JOptionPane.QUESTION_MESSAGE);
    }

    public static boolean show(Component owner, String title, String detail, int messageType) {
        Object value = display(owner, title, detail, messageType, false);
        return Integer.valueOf(JOptionPane.YES_OPTION).equals(value);
    }

    public static String requestText(Component owner, String title, String detail) {
        Object value = display(owner, title, detail, JOptionPane.WARNING_MESSAGE, true);
        return value instanceof String ? (String) value : null;
    }

    private static Object display(Component owner, String title, String detail, int messageType, boolean input) {
        Rectangle screen = usableBounds(owner);
        JTextArea text = new JTextArea(detail);
        text.setEditable(false);
        text.setLineWrap(true);
        text.setCaretPosition(0);
        text.setMargin(new Insets(8, 8, 8, 8));
        JScrollPane scroll = new JScrollPane(text);
        scroll.setPreferredSize(new Dimension(Math.min(760, Math.max(120, screen.width - 140)),
                Math.min(360, Math.max(60, screen.height / 2))));
        JOptionPane pane = new JOptionPane(scroll, messageType,
                input ? JOptionPane.OK_CANCEL_OPTION : JOptionPane.YES_NO_OPTION);
        pane.setWantsInput(input);
        if (!input) pane.setInitialValue(UIManager.getString("OptionPane.noButtonText"));
        JDialog dialog = pane.createDialog(owner, title);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        dialog.getRootPane().registerKeyboardAction(event -> dialog.dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialog.setSize(Math.min(dialog.getWidth(), screen.width), Math.min(dialog.getHeight(), screen.height));
        dialog.setLocation(screen.x + (screen.width - dialog.getWidth()) / 2,
                screen.y + (screen.height - dialog.getHeight()) / 2);
        try {
            dialog.setVisible(true);
            if (!input) return pane.getValue();
            return Integer.valueOf(JOptionPane.OK_OPTION).equals(pane.getValue()) ? pane.getInputValue() : null;
        } finally {
            dialog.dispose();
        }
    }

    private static Rectangle usableBounds(Component owner) {
        GraphicsConfiguration configuration = owner == null ? null : owner.getGraphicsConfiguration();
        if (configuration == null) {
            return GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        }
        Rectangle bounds = configuration.getBounds();
        Insets insets = Toolkit.getDefaultToolkit().getScreenInsets(configuration);
        return new Rectangle(bounds.x + insets.left, bounds.y + insets.top,
                bounds.width - insets.left - insets.right, bounds.height - insets.top - insets.bottom);
    }
}

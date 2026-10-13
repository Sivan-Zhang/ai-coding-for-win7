package com.company.aicoding.ui;

import javax.swing.AbstractAction;
import javax.swing.ActionMap;
import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.event.UndoableEditEvent;
import javax.swing.event.UndoableEditListener;
import javax.swing.text.JTextComponent;
import javax.swing.undo.UndoManager;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;

/** Installs the standard Windows editing shortcuts on an editable text component. */
public final class TextEditingActions {
    private static final String UNDO_MANAGER_PROPERTY = TextEditingActions.class.getName() + ".undoManager";

    private TextEditingActions() {
    }

    public static void install(final JTextComponent component) {
        final UndoManager undoManager = new UndoManager();
        component.putClientProperty(UNDO_MANAGER_PROPERTY, undoManager);
        component.getDocument().addUndoableEditListener(new UndoableEditListener() {
            @Override
            public void undoableEditHappened(UndoableEditEvent event) {
                if (event.getEdit() instanceof javax.swing.event.DocumentEvent
                        && ((javax.swing.event.DocumentEvent) event.getEdit()).getType() == javax.swing.event.DocumentEvent.EventType.CHANGE) return;
                undoManager.addEdit(event.getEdit());
            }
        });

        InputMap inputMap = component.getInputMap(JComponent.WHEN_FOCUSED);
        ActionMap actionMap = component.getActionMap();
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_Z, InputEvent.CTRL_DOWN_MASK), "aic-undo");
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_Y, InputEvent.CTRL_DOWN_MASK), "aic-redo");
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_C, InputEvent.CTRL_DOWN_MASK), "aic-copy");
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_X, InputEvent.CTRL_DOWN_MASK), "aic-cut");
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_V, InputEvent.CTRL_DOWN_MASK), "aic-paste");
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_A, InputEvent.CTRL_DOWN_MASK), "aic-select-all");

        actionMap.put("aic-undo", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                if (undoManager.canUndo()) {
                    undoManager.undo();
                }
            }
        });
        actionMap.put("aic-redo", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                if (undoManager.canRedo()) {
                    undoManager.redo();
                }
            }
        });
        actionMap.put("aic-copy", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                component.copy();
            }
        });
        actionMap.put("aic-cut", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                component.cut();
            }
        });
        actionMap.put("aic-paste", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                component.paste();
            }
        });
        actionMap.put("aic-select-all", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                component.selectAll();
            }
        });
    }

    public static void discardUndoHistory(JTextComponent component) {
        if (component == null) {
            return;
        }
        Object value = component.getClientProperty(UNDO_MANAGER_PROPERTY);
        if (value instanceof UndoManager) {
            ((UndoManager) value).discardAllEdits();
        }
    }
}

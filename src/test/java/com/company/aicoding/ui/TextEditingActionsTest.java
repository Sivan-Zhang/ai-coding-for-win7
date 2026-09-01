package com.company.aicoding.ui;

import org.junit.Test;

import javax.swing.Action;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

public class TextEditingActionsTest {
    @Test
    public void supportsUndoRedoAndStandardCtrlBindings() {
        JTextArea area = new JTextArea("original");
        TextEditingActions.install(area);
        area.append(" content");

        invoke(area, KeyEvent.VK_Z);
        assertEquals("original", area.getText());
        invoke(area, KeyEvent.VK_Y);
        assertEquals("original content", area.getText());

        assertNotNull(area.getActionMap().get(actionKey(area, KeyEvent.VK_C)));
        assertNotNull(area.getActionMap().get(actionKey(area, KeyEvent.VK_X)));
        assertNotNull(area.getActionMap().get(actionKey(area, KeyEvent.VK_V)));
        assertNotNull(area.getActionMap().get(actionKey(area, KeyEvent.VK_A)));
    }

    private void invoke(JTextArea area, int keyCode) {
        Object key = actionKey(area, keyCode);
        Action action = area.getActionMap().get(key);
        assertNotNull(action);
        action.actionPerformed(new ActionEvent(area, ActionEvent.ACTION_PERFORMED, "test"));
    }

    private Object actionKey(JTextArea area, int keyCode) {
        return area.getInputMap().get(KeyStroke.getKeyStroke(keyCode, InputEvent.CTRL_DOWN_MASK));
    }
}

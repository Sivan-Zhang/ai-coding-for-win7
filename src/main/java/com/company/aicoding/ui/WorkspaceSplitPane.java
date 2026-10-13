package com.company.aicoding.ui;

import javax.swing.JSplitPane;
import java.awt.Component;

/** Apply the initial ratio only after layout knows the real height; keep later user adjustments. */
final class WorkspaceSplitPane extends JSplitPane {
    private boolean initialLayout = true;
    WorkspaceSplitPane(Component preview, Component conversation) {
        super(VERTICAL_SPLIT, preview, conversation);
        setResizeWeight(0.36d);
    }
    @Override public void doLayout() {
        if (initialLayout && getHeight() > 100) {
            initialLayout = false;
            setDividerLocation(0.36d);
        }
        super.doLayout();
    }
}

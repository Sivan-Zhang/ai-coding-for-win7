package com.company.aicoding.ui;

import com.company.aicoding.project.FileNode;

import javax.swing.JCheckBox;
import javax.swing.JTree;
import javax.swing.UIManager;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreeCellRenderer;
import java.awt.Component;

public class CheckBoxTreeRenderer extends JCheckBox implements TreeCellRenderer {
    public CheckBoxTreeRenderer() {
        setOpaque(true);
    }

    @Override
    public Component getTreeCellRendererComponent(JTree tree, Object value, boolean selected, boolean expanded,
                                                  boolean leaf, int row, boolean hasFocus) {
        Object userObject = value;
        if (value instanceof DefaultMutableTreeNode) {
            userObject = ((DefaultMutableTreeNode) value).getUserObject();
        }

        if (userObject instanceof FileNode) {
            FileNode fileNode = (FileNode) userObject;
            boolean recentRoot = value == tree.getModel().getRoot()
                    && Boolean.TRUE.equals(tree.getClientProperty("recentRoot"));
            setText(recentRoot ? (fileNode.getChildren().isEmpty() ? "未选择项目" : "最近") : fileNode.toString());
            setSelected(fileNode.isSelected());
            setEnabled(!fileNode.isDirectory() || fileNode.getChildren().size() > 0);
        } else {
            setText(String.valueOf(value));
            setSelected(false);
            setEnabled(true);
        }

        if (selected) {
            setBackground(UIManager.getColor("Tree.selectionBackground"));
            setForeground(UIManager.getColor("Tree.selectionForeground"));
        } else {
            setBackground(tree.getBackground());
            setForeground(UIManager.getColor("Tree.textForeground"));
        }
        return this;
    }
}

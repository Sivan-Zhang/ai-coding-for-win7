package com.company.aicoding.ui;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/** First step of project creation: a visual template choice and its source address. */
public final class ProjectTypeSelectionDialog extends JDialog {
    public static final String EMPTY_PROJECT = "空项目";
    public static final String DIGITAL_GENERIC_TEMPLATE = "示例项目模板";

    private Selection selection;
    private JTextField templateUrlField;

    private ProjectTypeSelectionDialog(JFrame owner, String templateUrl) {
        super(owner, "选择项目模板", true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        initUi(templateUrl);
    }

    public static Selection choose(JFrame owner, String templateUrl) {
        ProjectTypeSelectionDialog dialog = new ProjectTypeSelectionDialog(owner, templateUrl);
        dialog.setVisible(true);
        return dialog.selection;
    }

    private void initUi(String templateUrl) {
        JPanel content = new JPanel(new BorderLayout(0, 16));
        content.setBackground(new Color(250, 252, 255));
        content.setBorder(BorderFactory.createEmptyBorder(24, 34, 20, 34));

        JPanel heading = new JPanel(new GridLayout(2, 1, 0, 5));
        heading.setOpaque(false);
        JLabel title = new JLabel("新建项目", SwingConstants.CENTER);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));
        title.setForeground(new Color(30, 41, 59));
        JLabel tip = new JLabel("请选择一种开始方式", SwingConstants.CENTER);
        tip.setForeground(new Color(100, 116, 139));
        heading.add(title);
        heading.add(tip);
        content.add(heading, BorderLayout.NORTH);

        JPanel body = new JPanel(new BorderLayout(0, 15));
        body.setOpaque(false);
        JPanel cards = new JPanel(new GridLayout(1, 2, 24, 0));
        cards.setOpaque(false);
        cards.add(createChoiceCard(EMPTY_PROJECT, "从一个空白文件夹开始", new FolderIcon(), new Color(228, 242, 255)));
        cards.add(createChoiceCard(DIGITAL_GENERIC_TEMPLATE, "自动下载并创建项目", new DocumentIcon(), new Color(222, 246, 239)));
        body.add(cards, BorderLayout.CENTER);
        body.add(createAddressPanel(templateUrl), BorderLayout.SOUTH);
        content.add(body, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        footer.setOpaque(false);
        JButton cancel = new JButton("取消");
        cancel.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });
        footer.add(cancel);
        content.add(footer, BorderLayout.SOUTH);
        setContentPane(content);
        setSize(720, 510);
        setResizable(false);
        setLocationRelativeTo(getOwner());
    }

    private JPanel createAddressPanel(String templateUrl) {
        JPanel address = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        address.setOpaque(false);
        templateUrlField = new JTextField(templateUrl == null ? "" : templateUrl.trim(), 38);
        JButton more = new JButton("更多选项…");
        more.putClientProperty("JButton.buttonType", "roundRect");
        more.addActionListener(e -> {
            String previousUrl = templateUrlField.getText();
            JPanel fields = new JPanel(new BorderLayout(0, 12));
            fields.add(new JLabel("输入自定义 SVN 模板地址"), BorderLayout.NORTH);
            fields.add(templateUrlField, BorderLayout.CENTER);
            Object[] options = {"获取模板", "取消"};
            int chosen = javax.swing.JOptionPane.showOptionDialog(this, fields, "获取自定义模板",
                    javax.swing.JOptionPane.OK_CANCEL_OPTION, javax.swing.JOptionPane.PLAIN_MESSAGE,
                    null, options, options[0]);
            if (chosen == 0) {
                String url = templateUrlField.getText().trim();
                if (url.isEmpty()) {
                    javax.swing.JOptionPane.showMessageDialog(this, "请填写 SVN 地址。");
                    return;
                }
                selection = new Selection(DIGITAL_GENERIC_TEMPLATE, url);
                dispose();
            } else templateUrlField.setText(previousUrl);
        });
        address.add(more);
        return address;
    }

    private JButton createChoiceCard(final String type, String description, javax.swing.Icon icon, Color background) {
        RoundedCardButton card = new RoundedCardButton(background);
        card.setLayout(new BorderLayout(0, 10));
        card.setFocusPainted(false);
        card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        card.setBorder(BorderFactory.createEmptyBorder(27, 20, 24, 20));
        JLabel iconLabel = new JLabel(icon, SwingConstants.CENTER);
        iconLabel.setOpaque(false);
        JLabel name = new JLabel(type, SwingConstants.CENTER);
        name.setFont(name.getFont().deriveFont(Font.BOLD, 20f));
        name.setForeground(new Color(30, 41, 59));
        JLabel detail = new JLabel(description, SwingConstants.CENTER);
        detail.setForeground(new Color(71, 85, 105));
        JPanel labels = new JPanel(new GridLayout(2, 1, 0, 4));
        labels.setOpaque(false);
        labels.add(name);
        labels.add(detail);
        card.add(iconLabel, BorderLayout.CENTER);
        card.add(labels, BorderLayout.SOUTH);
        card.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (DIGITAL_GENERIC_TEMPLATE.equals(type) && templateUrlField.getText().trim().length() == 0) {
                    templateUrlField.requestFocusInWindow();
                    return;
                }
                selection = new Selection(type, templateUrlField.getText().trim());
                dispose();
            }
        });
        return card;
    }

    public static final class Selection {
        private final String projectType;
        private final String templateSvnUrl;

        private Selection(String projectType, String templateSvnUrl) {
            this.projectType = projectType;
            this.templateSvnUrl = templateSvnUrl;
        }

        public String getProjectType() {
            return projectType;
        }

        public String getTemplateSvnUrl() {
            return templateSvnUrl;
        }
    }

    private static final class RoundedCardButton extends JButton {
        private final Color normalColor;
        private boolean hovered;

        private RoundedCardButton(Color normalColor) {
            this.normalColor = normalColor;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setOpaque(false);
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent event) {
                    hovered = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent event) {
                    hovered = false;
                    repaint();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color fill = hovered ? normalColor.darker() : normalColor;
            g.setColor(fill);
            g.fillRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 30, 30);
            g.setColor(hovered ? new Color(105, 146, 137) : new Color(190, 215, 216));
            g.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 30, 30);
            g.dispose();
            super.paintComponent(graphics);
        }
    }

    private abstract static class TemplateIcon implements javax.swing.Icon {
        @Override
        public int getIconWidth() { return 112; }
        @Override
        public int getIconHeight() { return 92; }

        protected Graphics2D prepare(Graphics graphics) {
            Graphics2D result = (Graphics2D) graphics.create();
            result.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            result.setColor(new Color(100, 116, 139));
            result.setStroke(new BasicStroke(7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            return result;
        }
    }

    private static final class FolderIcon extends TemplateIcon {
        @Override
        public void paintIcon(java.awt.Component component, Graphics graphics, int x, int y) {
            Graphics2D g = prepare(graphics);
            g.drawLine(x + 8, y + 28, x + 41, y + 28);
            g.drawLine(x + 22, y + 16, x + 47, y + 16);
            g.drawLine(x + 47, y + 16, x + 59, y + 28);
            g.drawRect(x + 8, y + 29, 95, 52);
            g.dispose();
        }
    }

    private static final class DocumentIcon extends TemplateIcon {
        @Override
        public void paintIcon(java.awt.Component component, Graphics graphics, int x, int y) {
            Graphics2D g = prepare(graphics);
            g.drawRect(x + 22, y + 8, 64, 76);
            g.drawLine(x + 61, y + 8, x + 86, y + 33);
            g.drawLine(x + 61, y + 8, x + 61, y + 33);
            g.drawLine(x + 61, y + 33, x + 86, y + 33);
            g.drawLine(x + 37, y + 49, x + 72, y + 49);
            g.drawLine(x + 37, y + 63, x + 72, y + 63);
            g.dispose();
        }
    }
}

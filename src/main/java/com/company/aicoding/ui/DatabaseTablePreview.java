package com.company.aicoding.ui;

import com.company.aicoding.config.AppConfig;
import com.company.aicoding.database.*;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;

/** Independent data and metadata loading; stale selections never replace the current table. */
final class DatabaseTablePreview extends JPanel {
    private final JTabbedPane tabs = new JTabbedPane();
    private final JTable data = table(), columns = table();
    private final JLabel status = new JLabel("选择左侧表以查看数据和字段结构");
    private int generation;
    private AppConfig config;
    private DatabaseCatalog catalog;
    private String name;

    DatabaseTablePreview(JTextPane results) {
        super(new BorderLayout(0, 6));
        setBackground(Color.WHITE);
        tabs.setBackground(Color.WHITE);
        tabs.putClientProperty("JTabbedPane.tabType", "underlined");
        tabs.putClientProperty("JTabbedPane.showContentSeparator", false);
        tabs.putClientProperty("JTabbedPane.hasFullBorder", false);
        setMinimumSize(new Dimension(0, 0));
        status.setMinimumSize(new Dimension(0, 0));
        columns.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        columns.setDefaultRenderer(Object.class, new WrappedCell());
        columns.addComponentListener(new java.awt.event.ComponentAdapter() {
            public void componentResized(java.awt.event.ComponentEvent event) { resizeRows(columns); }
        });
        tabs.addTab("表数据", scroll(data));
        tabs.addTab("字段结构", scroll(columns));
        tabs.addTab("执行结果", scroll(results));
        JPanel toolbar = new JPanel(new BorderLayout(6, 0));
        toolbar.setOpaque(false);
        status.setForeground(new Color(100, 116, 139));
        JButton refresh = new JButton("刷新");
        refresh.addActionListener(e -> { if (name != null) load(config, catalog, name); });
        toolbar.add(status, BorderLayout.CENTER);
        toolbar.add(refresh, BorderLayout.EAST);
        add(toolbar, BorderLayout.NORTH);
        add(tabs, BorderLayout.CENTER);
    }

    void showResults() { tabs.setSelectedIndex(2); }

    void load(AppConfig config, DatabaseCatalog catalog, String name) {
        this.config = config; this.catalog = catalog; this.name = name;
        final int version = ++generation;
        status.setText(name + " · 正在加载（只读）…");
        data.setModel(new DefaultTableModel());
        columns.setModel(new DefaultTableModel());
        tabs.setSelectedIndex(0);
        final DatabaseQueryService service = new DatabaseQueryService(config);
        for (int kind = 0; kind < 2; kind++) {
            final boolean structure = kind == 1;
            new SwingWorker<DatabaseQueryResult, Void>() {
                protected DatabaseQueryResult doInBackground() throws Exception {
                    return structure ? service.previewColumns(catalog, name) : service.previewTable(catalog, name);
                }
                protected void done() {
                    if (version != generation) return;
                    try {
                        DatabaseQueryResult result = get();
                        if (structure) populateStructure(result); else populate(data, result);
                        if (!structure) status.setText(name + " · " + result.getRowCount() + " 行"
                                + (result.isTruncated() ? "（已达预览上限）" : "") + " · 只读 · " + result.getElapsedMillis() + " ms");
                    } catch (Exception ex) {
                        Throwable cause = ex.getCause() == null ? ex : ex.getCause();
                        JTable target = structure ? columns : data;
                        target.setModel(new DefaultTableModel(new Object[][]{{cause.getMessage()}}, new Object[]{"加载失败"}) {
                            public boolean isCellEditable(int row, int column) { return false; }
                        });
                        status.setText(name + " · " + (structure ? "字段结构" : "表数据") + "加载失败，可刷新重试");
                    }
                }
            }.execute();
        }
    }

    private static JTable table() {
        JTable table = new JTable() {
            public String getToolTipText(java.awt.event.MouseEvent e) {
                int r = rowAtPoint(e.getPoint()), c = columnAtPoint(e.getPoint());
                return r < 0 || c < 0 ? null : String.valueOf(getValueAt(r, c));
            }
        };
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        table.setAutoCreateRowSorter(true);
        table.setCellSelectionEnabled(true);
        table.setRowHeight(Math.max(26, table.getFontMetrics(table.getFont()).getHeight() + 8));
        table.setFillsViewportHeight(true);
        table.setShowHorizontalLines(true);
        table.setShowVerticalLines(false);
        table.setSelectionBackground(new Color(231, 239, 255));
        table.setSelectionForeground(new Color(30, 41, 59));
        table.getTableHeader().setBackground(new Color(248, 250, 252));
        table.setGridColor(new Color(230, 235, 240));
        return table;
    }

    private static JScrollPane scroll(Component view) {
        JScrollPane scroll = new JScrollPane(view);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(Color.WHITE);
        return scroll;
    }

    private void populateStructure(DatabaseQueryResult result) {
        DefaultTableModel model = new DefaultTableModel(new Object[]{"字段名", "类型与长度", "约束与默认值", "注释"}, 0) {
            public boolean isCellEditable(int row, int column) { return false; }
        };
        for (java.util.List<String> row : result.getRows()) {
            model.addRow(new Object[]{clean(row.get(0)), clean(row.get(1)) + "\n长度/精度：" + clean(row.get(2))
                    + "\n小数位：" + clean(row.get(3)),
                    "主键：" + ("是".equals(row.get(4)) ? "是" : "否") + "\n允许空值：" + clean(row.get(5))
                    + "\n默认值：" + clean(row.get(6)), clean(row.get(7))});
        }
        columns.setModel(model);
        resizeRows(columns);
    }

    private static String clean(String value) { return value == null || value.isEmpty() ? "—" : value; }

    private static void resizeRows(JTable table) {
        for (int r = 0; r < table.getRowCount(); r++) {
            int height = 30;
            for (int c = 0; c < table.getColumnCount(); c++) {
                Component renderer = table.prepareRenderer(table.getCellRenderer(r, c), r, c);
                renderer.setSize(Math.max(25, table.getColumnModel().getColumn(c).getWidth()), Short.MAX_VALUE);
                height = Math.max(height, renderer.getPreferredSize().height + 4);
            }
            table.setRowHeight(r, height);
        }
    }

    private static final class WrappedCell extends JTextArea implements javax.swing.table.TableCellRenderer {
        WrappedCell() { setLineWrap(true); setWrapStyleWord(true); setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10)); }
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected, boolean focused, int row, int column) {
            setFont(table.getFont()); setText(value == null ? "—" : value.toString());
            setForeground(selected ? table.getSelectionForeground() : table.getForeground());
            setBackground(selected ? table.getSelectionBackground() : row % 2 == 0 ? Color.WHITE : new Color(246,249,252));
            return this;
        }
    }

    private static void populate(JTable table, DatabaseQueryResult result) {
        DefaultTableModel model = new DefaultTableModel(result.getColumns().toArray(), 0) {
            public boolean isCellEditable(int row, int column) { return false; }
        };
        for (java.util.List<String> row : result.getRows()) model.addRow(row.toArray());
        table.setModel(model);
        for (int c = 0; c < table.getColumnCount(); c++) table.getColumnModel().getColumn(c).setPreferredWidth(com.formdev.flatlaf.util.UIScale.scale(c == 0 ? 160 : 130));
    }
}

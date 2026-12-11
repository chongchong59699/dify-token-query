package com.company.difytokenquery.ui;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.DefaultCellEditor;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.plaf.FontUIResource;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

/** Centralized FlatLaf theme configuration, colors, fonts, card containers, and table cell renderers. */
public final class UiTheme {
    private static boolean darkMode = false;
    private static Font uiFont;
    private static Font monoFont;

    private UiTheme() {
    }

    public static boolean isDarkMode() {
        return darkMode;
    }

    public static void setup(String themeName) {
        darkMode = "dark".equalsIgnoreCase(themeName);
        if (darkMode) {
            FlatDarkLaf.setup();
        } else {
            FlatLightLaf.setup();
        }
        applyGlobalProperties();
        applyThemeSpecificProperties();
        FlatLaf.updateUI();
    }

    private static void applyGlobalProperties() {
        UIManager.put("Button.arc", 8);
        UIManager.put("Component.arc", 8);
        UIManager.put("TextComponent.arc", 8);
        UIManager.put("ProgressBar.arc", 8);
        UIManager.put("CheckBox.arc", 4);
        UIManager.put("Component.focusWidth", 1);
        UIManager.put("Component.innerFocusWidth", 0);
        UIManager.put("ScrollBar.width", 10);
        UIManager.put("ScrollBar.thumbArc", 999);
        UIManager.put("ScrollBar.thumbInsets", new Insets(2, 2, 2, 2));
        UIManager.put("Table.rowHeight", 30);
        UIManager.put("Table.showHorizontalLines", true);
        UIManager.put("Table.showVerticalLines", false);
        UIManager.put("Table.intercellSpacing", new Dimension(0, 1));
        UIManager.put("TableHeader.height", 32);
        UIManager.put("TabbedPane.tabHeight", 32);
        UIManager.put("TabbedPane.showTabSeparators", true);
        UIManager.put("SplitPane.dividerSize", 6);
        UIManager.put("defaultFont", new FontUIResource(getUiFont()));
    }

    private static void applyThemeSpecificProperties() {
        if (darkMode) {
            UIManager.put("Component.accentColor", new Color(59, 130, 246));
            UIManager.put("Table.alternateRowColor", new Color(46, 50, 58));
            UIManager.put("Table.gridColor", new Color(60, 65, 74));
        } else {
            UIManager.put("Component.accentColor", new Color(37, 99, 235));
            UIManager.put("Table.alternateRowColor", new Color(248, 250, 252));
            UIManager.put("Table.gridColor", new Color(230, 235, 242));
        }
    }

    public static Color accentColor() {
        return darkMode ? new Color(59, 130, 246) : new Color(37, 99, 235);
    }

    public static Color mutedTextColor() {
        return darkMode ? new Color(156, 163, 175) : new Color(100, 116, 139);
    }

    public static Color cardBackground() {
        return darkMode ? new Color(43, 47, 54) : Color.WHITE;
    }

    public static Color appBackground() {
        return darkMode ? new Color(32, 35, 41) : new Color(243, 246, 250);
    }

    public static Color sidebarBackground() {
        return darkMode ? new Color(36, 40, 48) : new Color(248, 250, 253);
    }

    public static Color borderColor() {
        return darkMode ? new Color(62, 68, 79) : new Color(226, 232, 240);
    }

    public static Color successColor() {
        return darkMode ? new Color(52, 211, 153) : new Color(22, 163, 74);
    }

    public static Color warningColor() {
        return darkMode ? new Color(251, 191, 36) : new Color(217, 119, 6);
    }

    public static Color dangerColor() {
        return darkMode ? new Color(248, 113, 113) : new Color(220, 38, 38);
    }

    public static Font getUiFont() {
        if (uiFont == null) {
            String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
            Set<String> available = new HashSet<String>(
                    Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames())
            );
            String[] candidates = os.contains("mac")
                    ? new String[]{"PingFang SC", "Helvetica Neue", "SansSerif"}
                    : (os.contains("win")
                    ? new String[]{"Microsoft YaHei UI", "Microsoft YaHei", "Segoe UI", "SansSerif"}
                    : new String[]{"Noto Sans CJK SC", "WenQuanYi Micro Hei", "SansSerif"});
            String chosen = Font.SANS_SERIF;
            for (String candidate : candidates) {
                if (available.contains(candidate)) {
                    chosen = candidate;
                    break;
                }
            }
            uiFont = new Font(chosen, Font.PLAIN, 13);
        }
        return uiFont;
    }

    public static Font getMonoFont(int size) {
        if (monoFont == null) {
            Set<String> available = new HashSet<String>(
                    Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames())
            );
            // Only pick monospaced fonts that can actually render CJK glyphs on JDK 8,
            // falling back to the logical Monospaced font which performs OS-level CJK fallback.
            String[] candidates = new String[]{
                    "Sarasa Mono SC",
                    "Noto Sans Mono CJK SC",
                    "YaHei Consolas Hybrid",
                    Font.MONOSPACED,
                    Font.SANS_SERIF,
                    Font.DIALOG
            };
            Font chosen = null;
            for (String candidate : candidates) {
                if (Font.MONOSPACED.equals(candidate) || Font.SANS_SERIF.equals(candidate) || Font.DIALOG.equals(candidate)
                        || available.contains(candidate)) {
                    Font probe = new Font(candidate, Font.PLAIN, 13);
                    if (probe.canDisplay('中') && probe.canDisplay('A')) {
                        chosen = probe;
                        break;
                    }
                }
            }
            monoFont = chosen != null ? chosen : getUiFont();
        }
        return monoFont.deriveFont((float) size);
    }

    public static Font titleFont() {
        return getUiFont().deriveFont(Font.BOLD, 15f);
    }

    public static Font sectionFont() {
        return getUiFont().deriveFont(Font.BOLD, 14f);
    }

    public static Font smallFont() {
        return getUiFont().deriveFont(Font.PLAIN, 12f);
    }

    public static void stylePrimaryButton(JButton button) {
        button.putClientProperty(FlatClientProperties.STYLE,
                "background: #2563EB; foreground: #FFFFFF; hoverBackground: #1D4ED8; "
                        + "pressedBackground: #1E40AF; focusedBorderColor: #93C5FD; "
                        + "borderWidth: 0; font: bold; margin: 4,14,4,14");
    }

    public static void styleDangerButton(JButton button) {
        button.putClientProperty(FlatClientProperties.STYLE,
                "background: #DC2626; foreground: #FFFFFF; hoverBackground: #B91C1C; "
                        + "pressedBackground: #991B1B; borderWidth: 0; font: bold; margin: 4,12,4,12");
    }

    public static void styleSecondaryButton(JButton button) {
        button.putClientProperty(FlatClientProperties.STYLE, "margin: 4,10,4,10");
    }

    public static void styleSearchField(JTextField field, String placeholder) {
        field.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, placeholder);
        field.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);
    }

    public static JPanel createCardPanel(LayoutManager layout) {
        JPanel panel = new JPanel(layout) {
            @Override
            public Color getBackground() {
                return cardBackground();
            }

            @Override
            public void updateUI() {
                super.updateUI();
                setBorder(createCardBorder());
            }
        };
        panel.setOpaque(true);
        panel.setBorder(createCardBorder());
        return panel;
    }

    public static Border createCardBorder() {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(borderColor(), 1, true),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)
        );
    }

    public static JPanel createSectionHeader(String title, String subtitle) {
        JPanel header = new JPanel(new BorderLayout(8, 0));
        header.setOpaque(false);
        JLabel titleLabel = new JLabel(title);
        titleLabel.setFont(sectionFont());
        header.add(titleLabel, BorderLayout.WEST);
        if (subtitle != null && !subtitle.isEmpty()) {
            JLabel subLabel = new JLabel(subtitle) {
                @Override
                public Color getForeground() {
                    return mutedTextColor();
                }
            };
            subLabel.setFont(smallFont());
            header.add(subLabel, BorderLayout.CENTER);
        }
        header.setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 0));
        return header;
    }

    public static void styleTable(JTable table) {
        table.setRowHeight(30);
        table.setShowHorizontalLines(true);
        table.setShowVerticalLines(false);
        table.setFillsViewportHeight(true);
        JTableHeader header = table.getTableHeader();
        if (header != null) {
            header.setReorderingAllowed(false);
            header.setFont(getUiFont().deriveFont(Font.BOLD, 13f));
        }
    }

    public static void styleScrollPane(JScrollPane scrollPane) {
        scrollPane.setBorder(BorderFactory.createLineBorder(borderColor(), 1));
    }

    public static void makeTransparent(JComponent component) {
        component.setOpaque(false);
    }

    /** Enables cell-level selection and smart Ctrl+C (copies exact single-cell text or TSV for multi-cell selection). */
    public static void enableSmartCellCopy(final JTable table,
                                           final CsvExporter.CellValueExtractor extractor,
                                           final Consumer<String> statusConsumer) {
        table.setCellSelectionEnabled(true);
        KeyStroke copyStroke = KeyStroke.getKeyStroke(KeyEvent.VK_C, Toolkit.getDefaultToolkit().getMenuShortcutKeyMask());
        table.getInputMap(JComponent.WHEN_FOCUSED).put(copyStroke, "smartCopyCells");
        table.getActionMap().put("smartCopyCells", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                int[] viewRows = table.getSelectedRows();
                int[] viewCols = table.getSelectedColumns();
                if (viewRows == null || viewRows.length == 0 || viewCols == null || viewCols.length == 0) {
                    return;
                }
                TableModel model = table.getModel();
                if (viewRows.length == 1 && viewCols.length == 1) {
                    int mr = table.convertRowIndexToModel(viewRows[0]);
                    int mc = table.convertColumnIndexToModel(viewCols[0]);
                    String text = extractCellText(model, mr, mc, extractor);
                    Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
                    if (statusConsumer != null) {
                        String preview = text.length() > 48 ? text.substring(0, 48) + "..." : text;
                        statusConsumer.accept("已复制单元格：" + preview);
                    }
                    return;
                }
                StringBuilder sb = new StringBuilder();
                for (int r = 0; r < viewRows.length; r++) {
                    if (r > 0) sb.append(System.lineSeparator());
                    int mr = table.convertRowIndexToModel(viewRows[r]);
                    for (int c = 0; c < viewCols.length; c++) {
                        if (c > 0) sb.append('\t');
                        int mc = table.convertColumnIndexToModel(viewCols[c]);
                        sb.append(extractCellText(model, mr, mc, extractor));
                    }
                }
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(sb.toString()), null);
                if (statusConsumer != null) {
                    statusConsumer.accept("已复制选中区域（" + viewRows.length + " 行 × " + viewCols.length + " 列）");
                }
            }
        });
    }

    private static String extractCellText(TableModel model, int modelRow, int modelCol, CsvExporter.CellValueExtractor extractor) {
        if (extractor != null) {
            String val = extractor.getValue(modelRow, modelCol);
            return val == null ? "" : val;
        }
        Object raw = model.getValueAt(modelRow, modelCol);
        return raw == null ? "" : String.valueOf(raw);
    }

    /** Read-only cell editor opened on double-click so users can highlight and copy any substring inside a table cell. */
    public static DefaultCellEditor createReadOnlySelectableEditor() {
        final JTextField field = new JTextField();
        field.setEditable(false);
        field.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 4));
        DefaultCellEditor editor = new DefaultCellEditor(field) {
            @Override
            public Component getTableCellEditorComponent(JTable table, Object value, boolean isSelected, int row, int column) {
                field.setText(value == null ? "" : String.valueOf(value));
                field.setFont(table.getFont());
                field.selectAll();
                return field;
            }
        };
        editor.setClickCountToStart(2);
        return editor;
    }

    /** Renders status or mode strings as clean rounded pill badges. */
    public static class BadgeCellRenderer extends DefaultTableCellRenderer {
        private Color pillBg;
        private Color pillFg;

        public BadgeCellRenderer() {
            // Paint background explicitly in paintComponent to avoid DefaultTableCellRenderer.isOpaque() trap.
            setOpaque(false);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            JLabel label = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            String raw = value == null ? "" : String.valueOf(value).trim();
            label.setHorizontalAlignment(JLabel.CENTER);
            label.setFont(getUiFont().deriveFont(Font.BOLD, 12f));
            label.setText(displayText(raw));

            if (isSelected) {
                pillBg = new Color(255, 255, 255, 45);
                pillFg = table.getSelectionForeground();
                label.setForeground(pillFg);
            } else {
                resolveColors(raw);
                label.setForeground(pillFg);
            }
            return label;
        }

        private String displayText(String raw) {
            if ("SUCCESS".equals(raw)) return "成功";
            if ("NOT_FOUND".equals(raw)) return "未找到";
            if ("DB_ERROR".equals(raw)) return "数据库错误";
            if ("INVALID_TOKEN".equals(raw)) return "Token无效";
            return raw;
        }

        private void resolveColors(String raw) {
            String lower = raw.toLowerCase(Locale.ROOT);
            if ("success".equals(lower) || "成功".equals(raw) || "待更新".equals(raw) || "已发布".equals(raw) || "直接生效".equals(raw)) {
                pillBg = darkMode ? new Color(20, 83, 45) : new Color(220, 252, 231);
                pillFg = darkMode ? new Color(134, 239, 172) : new Color(21, 128, 61);
            } else if ("not_found".equals(lower) || "仅草稿".equals(raw) || "跳过".equals(raw)) {
                pillBg = darkMode ? new Color(113, 63, 18) : new Color(254, 243, 199);
                pillFg = darkMode ? new Color(253, 224, 71) : new Color(180, 83, 9);
            } else if ("db_error".equals(lower) || "failed".equals(lower) || "失败".equals(raw) || "invalid_token".equals(lower) || "未初始化".equals(raw)) {
                pillBg = darkMode ? new Color(127, 29, 29) : new Color(254, 226, 226);
                pillFg = darkMode ? new Color(252, 165, 165) : new Color(185, 28, 28);
            } else if ("workflow".equals(lower) || "advanced-chat".equals(lower)) {
                pillBg = darkMode ? new Color(30, 58, 138) : new Color(219, 234, 254);
                pillFg = darkMode ? new Color(147, 197, 253) : new Color(29, 78, 216);
            } else if ("chat".equals(lower) || "completion".equals(lower) || "agent-chat".equals(lower)) {
                pillBg = darkMode ? new Color(55, 48, 107) : new Color(237, 233, 254);
                pillFg = darkMode ? new Color(196, 181, 253) : new Color(109, 40, 217);
            } else {
                pillBg = null;
                pillFg = UIManager.getColor("Table.foreground");
            }
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setColor(getBackground());
                g2.fillRect(0, 0, getWidth(), getHeight());
                if (pillBg != null && !getText().isEmpty()) {
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    int textW = getFontMetrics(getFont()).stringWidth(getText());
                    int pillW = Math.min(getWidth() - 8, textW + 16);
                    int pillH = Math.min(getHeight() - 6, 22);
                    int px = (getWidth() - pillW) / 2;
                    int py = (getHeight() - pillH) / 2;
                    g2.setColor(pillBg);
                    g2.fillRoundRect(px, py, pillW, pillH, 10, 10);
                }
            } finally {
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }

    /** Renders clickable action link text in tables. */
    public static class LinkCellRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            JLabel label = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            String text = value == null ? "" : String.valueOf(value);
            label.setHorizontalAlignment(JLabel.CENTER);
            if (!text.trim().isEmpty()) {
                boolean activeSelection = isSelected && table.hasFocus();
                String color = activeSelection ? "#FFFFFF" : (darkMode ? "#60A5FA" : "#2563EB");
                label.setText("<html><a style='color:" + color + ";text-decoration:none' href=''>" + text + "</a></html>");
            } else {
                label.setText("");
            }
            return label;
        }
    }
}

package com.company.difytokenquery.ui;

import com.company.difytokenquery.db.DatasourceConfig;
import com.company.difytokenquery.db.DifyQueryService;
import com.company.difytokenquery.model.AppQueryResult;
import com.company.difytokenquery.model.QueryStatus;
import com.company.difytokenquery.parser.TokenParser;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.RowFilter;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.TableRowSorter;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Modern Token lookup & reverse app search panel embedded inside the main workbench. */
public class TokenQueryPanel extends JPanel {
    private final DifyQueryService queryService;
    private final Supplier<DatasourceConfig> datasourceSupplier;
    private final Consumer<String> statusConsumer;
    private final Consumer<Set<String>> openBatchReplaceConsumer;
    private final TokenParser tokenParser = new TokenParser();

    private final JTextArea tokenTextArea = new JTextArea();
    private final JLabel tokenCountBadge = new JLabel("已识别 0 个 Token");
    private final JTextField reverseKeywordField = new JTextField(20);
    private final JButton queryButton = new JButton("查询 Token (Ctrl+Enter)");
    private final JButton reverseSearchButton = new JButton("按应用名/ID 反查");
    private final JButton clearButton = new JButton("清空");

    private final JComboBox<String> statusFilterCombo = new JComboBox<String>(
            new String[]{"全部状态", "仅成功", "仅未找到", "仅异常/无效"}
    );
    private final JTextField resultFilterField = new JTextField(16);
    private final JLabel summaryLabel = new JLabel("暂无查询结果");
    private final JButton sendToBatchButton = new JButton("带入批量换模型");
    private final JButton copySelectedButton = new JButton("复制选中");
    private final JButton copyAllButton = new JButton("复制全部");
    private final JButton exportCsvButton = new JButton("导出 CSV");

    private final ResultTableModel resultTableModel = new ResultTableModel();
    private final JTable resultTable = new JTable(resultTableModel);
    private final TableRowSorter<ResultTableModel> rowSorter = new TableRowSorter<ResultTableModel>(resultTableModel);

    public TokenQueryPanel(DifyQueryService queryService,
                           Supplier<DatasourceConfig> datasourceSupplier,
                           Consumer<String> statusConsumer,
                           Consumer<Set<String>> openBatchReplaceConsumer) {
        super(new BorderLayout(0, 10));
        this.queryService = queryService;
        this.datasourceSupplier = datasourceSupplier;
        this.statusConsumer = statusConsumer;
        this.openBatchReplaceConsumer = openBatchReplaceConsumer;
        setOpaque(false);
        initComponents();
        bindActions();
    }

    private void initComponents() {
        // --- Top Card: Token Input + Reverse Search ---
        JPanel inputCard = UiTheme.createCardPanel(new BorderLayout(0, 8));

        JPanel inputHeader = new JPanel(new BorderLayout(8, 0));
        inputHeader.setOpaque(false);
        JLabel title = new JLabel("API Token 批量查询");
        title.setFont(UiTheme.sectionFont());
        tokenCountBadge.setFont(UiTheme.smallFont());
        tokenCountBadge.setForeground(UiTheme.mutedTextColor());

        JPanel titleLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        titleLeft.setOpaque(false);
        titleLeft.add(title);
        titleLeft.add(tokenCountBadge);

        JPanel reverseBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        reverseBar.setOpaque(false);
        UiTheme.styleSearchField(reverseKeywordField, "输入应用名或 app_id 反查 Token...");
        UiTheme.styleSecondaryButton(reverseSearchButton);
        reverseBar.add(reverseKeywordField);
        reverseBar.add(reverseSearchButton);

        inputHeader.add(titleLeft, BorderLayout.WEST);
        inputHeader.add(reverseBar, BorderLayout.EAST);

        tokenTextArea.setLineWrap(true);
        tokenTextArea.setWrapStyleWord(true);
        tokenTextArea.setRows(6);
        tokenTextArea.setFont(UiTheme.getUiFont());
        tokenTextArea.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        JScrollPane tokenScroll = new JScrollPane(tokenTextArea);
        UiTheme.styleScrollPane(tokenScroll);
        tokenScroll.setMinimumSize(new Dimension(0, 120));
        tokenScroll.setPreferredSize(new Dimension(0, 165));

        JPanel inputFooter = new JPanel(new BorderLayout(8, 0));
        inputFooter.setOpaque(false);
        JLabel tipLabel = new JLabel("直接粘贴日志、配置或任意文本，系统自动提取去重 app-... 格式 Token");
        tipLabel.setFont(UiTheme.smallFont());
        tipLabel.setForeground(UiTheme.mutedTextColor());

        JPanel btnGroup = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btnGroup.setOpaque(false);
        UiTheme.stylePrimaryButton(queryButton);
        UiTheme.styleSecondaryButton(clearButton);
        btnGroup.add(clearButton);
        btnGroup.add(queryButton);

        inputFooter.add(tipLabel, BorderLayout.WEST);
        inputFooter.add(btnGroup, BorderLayout.EAST);

        inputCard.add(inputHeader, BorderLayout.NORTH);
        inputCard.add(tokenScroll, BorderLayout.CENTER);
        inputCard.add(inputFooter, BorderLayout.SOUTH);

        // --- Bottom Card: Results Table ---
        JPanel resultCard = UiTheme.createCardPanel(new BorderLayout(0, 8));

        JPanel resultToolbar = new JPanel(new BorderLayout(8, 6));
        resultToolbar.setOpaque(false);

        JPanel filterLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        filterLeft.setOpaque(false);
        JLabel resTitle = new JLabel("查询结果");
        resTitle.setFont(UiTheme.sectionFont());
        summaryLabel.setFont(UiTheme.smallFont());
        summaryLabel.setForeground(UiTheme.mutedTextColor());
        UiTheme.styleSearchField(resultFilterField, "过滤结果...");
        filterLeft.add(resTitle);
        filterLeft.add(summaryLabel);
        filterLeft.add(statusFilterCombo);
        filterLeft.add(resultFilterField);

        JPanel resultBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        resultBtns.setOpaque(false);
        UiTheme.styleSecondaryButton(sendToBatchButton);
        UiTheme.styleSecondaryButton(copySelectedButton);
        UiTheme.styleSecondaryButton(copyAllButton);
        UiTheme.styleSecondaryButton(exportCsvButton);
        resultBtns.add(sendToBatchButton);
        resultBtns.add(copySelectedButton);
        resultBtns.add(copyAllButton);
        resultBtns.add(exportCsvButton);

        resultToolbar.add(filterLeft, BorderLayout.WEST);
        resultToolbar.add(resultBtns, BorderLayout.EAST);

        configureTable();
        JScrollPane tableScroll = new JScrollPane(resultTable);
        UiTheme.styleScrollPane(tableScroll);

        resultCard.add(resultToolbar, BorderLayout.NORTH);
        resultCard.add(tableScroll, BorderLayout.CENTER);

        inputCard.setMinimumSize(new Dimension(200, 140));
        resultCard.setMinimumSize(new Dimension(200, 160));
        JSplitPane splitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT, inputCard, resultCard);
        splitPane.setResizeWeight(0.30);
        splitPane.setDividerLocation(245);
        splitPane.setContinuousLayout(true);
        splitPane.setBorder(BorderFactory.createEmptyBorder());
        splitPane.setOpaque(false);

        add(splitPane, BorderLayout.CENTER);
    }

    private void configureTable() {
        UiTheme.styleTable(resultTable);
        resultTable.setRowSorter(rowSorter);
        resultTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        resultTable.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        UiTheme.enableSmartCellCopy(resultTable, (mr, mc) -> resultTableModel.getCopyValueAt(mr, mc), this::reportStatus);
        javax.swing.DefaultCellEditor readOnlyEditor = UiTheme.createReadOnlySelectableEditor();
        for (int col : new int[]{0, 1, 2, 3, 4, 5, 8}) {
            resultTable.getColumnModel().getColumn(col).setCellEditor(readOnlyEditor);
        }
        resultTable.getColumnModel().getColumn(0).setPreferredWidth(250);
        resultTable.getColumnModel().getColumn(1).setPreferredWidth(285);
        resultTable.getColumnModel().getColumn(2).setPreferredWidth(230);
        resultTable.getColumnModel().getColumn(3).setPreferredWidth(115);
        resultTable.getColumnModel().getColumn(3).setCellRenderer(new UiTheme.BadgeCellRenderer());
        resultTable.getColumnModel().getColumn(4).setPreferredWidth(145);
        resultTable.getColumnModel().getColumn(5).setPreferredWidth(100);
        resultTable.getColumnModel().getColumn(5).setCellRenderer(new UiTheme.BadgeCellRenderer());
        resultTable.getColumnModel().getColumn(6).setPreferredWidth(76);
        resultTable.getColumnModel().getColumn(6).setCellRenderer(new UiTheme.LinkCellRenderer());
        resultTable.getColumnModel().getColumn(7).setPreferredWidth(92);
        resultTable.getColumnModel().getColumn(7).setCellRenderer(new UiTheme.LinkCellRenderer());
        resultTable.getColumnModel().getColumn(8).setPreferredWidth(320);
    }

    private void bindActions() {
        tokenTextArea.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { updateTokenCount(); }
            @Override public void removeUpdate(DocumentEvent e) { updateTokenCount(); }
            @Override public void changedUpdate(DocumentEvent e) { updateTokenCount(); }
        });

        tokenTextArea.getInputMap(JTextArea.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("control ENTER"), "queryTokens");
        tokenTextArea.getActionMap().put("queryTokens", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                queryTokens();
            }
        });

        reverseKeywordField.addActionListener(e -> searchByAppKeyword());
        queryButton.addActionListener(e -> queryTokens());
        reverseSearchButton.addActionListener(e -> searchByAppKeyword());
        clearButton.addActionListener(e -> clearAll());
        sendToBatchButton.addActionListener(e -> sendSelectedAppsToBatchReplace());
        copySelectedButton.addActionListener(e -> copySelectedRows());
        copyAllButton.addActionListener(e -> copyAllRows());
        exportCsvButton.addActionListener(e -> CsvExporter.exportTable(
                this, resultTable, "dify-token-query-results.csv",
                (modelRow, modelCol) -> resultTableModel.getCopyValueAt(modelRow, modelCol)
        ));

        statusFilterCombo.addActionListener(e -> applyTableFilter());
        resultFilterField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { applyTableFilter(); }
            @Override public void removeUpdate(DocumentEvent e) { applyTableFilter(); }
            @Override public void changedUpdate(DocumentEvent e) { applyTableFilter(); }
        });

        resultTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) {
                    handleLinkClick(e);
                }
            }

            @Override
            public void mousePressed(MouseEvent e) {
                maybeShowPopup(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                maybeShowPopup(e);
            }
        });
        resultTable.addMouseMotionListener(new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                resultTable.setCursor(isLinkCell(e)
                        ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                        : Cursor.getDefaultCursor());
            }
        });
    }

    private void updateTokenCount() {
        List<String> tokens = tokenParser.parse(tokenTextArea.getText());
        if (tokens.isEmpty()) {
            tokenCountBadge.setText("已识别 0 个 Token");
            tokenCountBadge.setForeground(UiTheme.mutedTextColor());
        } else {
            tokenCountBadge.setText("已识别 " + tokens.size() + " 个 Token（已去重）");
            tokenCountBadge.setForeground(UiTheme.accentColor());
        }
    }

    private void queryTokens() {
        List<String> tokens = tokenParser.parse(tokenTextArea.getText());
        if (tokens.isEmpty()) {
            reportStatus("未解析到符合 app-... 规则的 Token");
            JOptionPane.showMessageDialog(this, "未解析到符合 app-... 规则的 Token", "提示", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        DatasourceConfig datasource = datasourceSupplier.get();
        if (datasource == null) {
            JOptionPane.showMessageDialog(this, "请先在顶部选择可用的 Dify 环境", "提示", JOptionPane.WARNING_MESSAGE);
            return;
        }

        setWorking(true, "正在批量查询 " + tokens.size() + " 个 Token...");
        new SwingWorker<List<AppQueryResult>, Void>() {
            @Override
            protected List<AppQueryResult> doInBackground() {
                return queryService.query(tokens, datasource);
            }

            @Override
            protected void done() {
                try {
                    List<AppQueryResult> results = get();
                    resultTableModel.setResults(results);
                    applyTableFilter();
                    String summary = buildSummary(results);
                    summaryLabel.setText(summary);
                    reportStatus(summary);
                } catch (Exception e) {
                    reportStatus("查询失败：" + e.getMessage());
                    JOptionPane.showMessageDialog(TokenQueryPanel.this, e.getMessage(), "查询失败", JOptionPane.ERROR_MESSAGE);
                } finally {
                    setWorking(false, null);
                }
            }
        }.execute();
    }

    private void searchByAppKeyword() {
        String keyword = reverseKeywordField.getText().trim();
        if (keyword.isEmpty()) {
            JOptionPane.showMessageDialog(this, "请输入应用名称或 app_id 关键字", "反查 Token", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        DatasourceConfig datasource = datasourceSupplier.get();
        if (datasource == null) {
            JOptionPane.showMessageDialog(this, "请先在顶部选择可用的 Dify 环境", "提示", JOptionPane.WARNING_MESSAGE);
            return;
        }

        setWorking(true, "正在反查应用「" + keyword + "」...");
        new SwingWorker<List<AppQueryResult>, Void>() {
            private Exception failure;

            @Override
            protected List<AppQueryResult> doInBackground() {
                try {
                    return queryService.searchByAppKeyword(keyword, datasource);
                } catch (Exception e) {
                    failure = e;
                    return new ArrayList<AppQueryResult>();
                }
            }

            @Override
            protected void done() {
                setWorking(false, null);
                if (failure != null) {
                    reportStatus("反查失败：" + failure.getMessage());
                    JOptionPane.showMessageDialog(TokenQueryPanel.this, failure.getMessage(), "反查失败", JOptionPane.ERROR_MESSAGE);
                    return;
                }
                try {
                    List<AppQueryResult> results = get();
                    resultTableModel.setResults(results);
                    applyTableFilter();
                    String msg = "反查「" + keyword + "」命中 " + results.size() + " 条记录";
                    summaryLabel.setText(msg);
                    reportStatus(msg);
                } catch (Exception e) {
                    reportStatus("反查失败：" + e.getMessage());
                }
            }
        }.execute();
    }

    private void applyTableFilter() {
        final int statusIdx = statusFilterCombo.getSelectedIndex();
        final String keyword = resultFilterField.getText().trim().toLowerCase(Locale.ROOT);
        if (statusIdx <= 0 && keyword.isEmpty()) {
            rowSorter.setRowFilter(null);
            return;
        }
        rowSorter.setRowFilter(new RowFilter<ResultTableModel, Integer>() {
            @Override
            public boolean include(Entry<? extends ResultTableModel, ? extends Integer> entry) {
                AppQueryResult r = entry.getModel().getResultAt(entry.getIdentifier());
                if (statusIdx == 1 && r.getStatus() != QueryStatus.SUCCESS) return false;
                if (statusIdx == 2 && r.getStatus() != QueryStatus.NOT_FOUND) return false;
                if (statusIdx == 3 && r.getStatus() != QueryStatus.DB_ERROR && r.getStatus() != QueryStatus.INVALID_TOKEN) return false;
                if (!keyword.isEmpty()) {
                    return contains(r.getToken(), keyword)
                            || contains(r.getAppId(), keyword)
                            || contains(r.getAppName(), keyword)
                            || contains(r.getMode(), keyword)
                            || contains(r.getErrorMessage(), keyword);
                }
                return true;
            }
        });
    }

    private boolean contains(String source, String keyword) {
        return source != null && source.toLowerCase(Locale.ROOT).contains(keyword);
    }

    public Set<String> collectAppIdsForBatchReplace() {
        Set<String> appIds = new LinkedHashSet<String>();
        int[] selectedRows = resultTable.getSelectedRows();
        if (selectedRows != null && selectedRows.length > 0) {
            for (int viewRow : selectedRows) {
                AppQueryResult r = resultTableModel.getResultAt(resultTable.convertRowIndexToModel(viewRow));
                if (r.getStatus() == QueryStatus.SUCCESS && !isBlank(r.getAppId())) {
                    appIds.add(r.getAppId().trim());
                }
            }
            return appIds;
        }
        for (int viewRow = 0; viewRow < resultTable.getRowCount(); viewRow++) {
            AppQueryResult r = resultTableModel.getResultAt(resultTable.convertRowIndexToModel(viewRow));
            if (r.getStatus() == QueryStatus.SUCCESS && !isBlank(r.getAppId())) {
                appIds.add(r.getAppId().trim());
            }
        }
        return appIds;
    }

    private void sendSelectedAppsToBatchReplace() {
        Set<String> ids = collectAppIdsForBatchReplace();
        if (ids.isEmpty()) {
            JOptionPane.showMessageDialog(this, "当前没有可带入的有效应用（请先查询或勾选成功行）", "提示", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        if (openBatchReplaceConsumer != null) {
            openBatchReplaceConsumer.accept(ids);
        }
    }

    private void maybeShowPopup(MouseEvent e) {
        if (!e.isPopupTrigger()) {
            return;
        }
        int viewRow = resultTable.rowAtPoint(e.getPoint());
        int viewCol = resultTable.columnAtPoint(e.getPoint());
        if (viewRow < 0) {
            return;
        }
        if (viewCol >= 0 && !resultTable.isCellSelected(viewRow, viewCol)) {
            resultTable.changeSelection(viewRow, viewCol, false, false);
        }
        int modelRow = resultTable.convertRowIndexToModel(viewRow);
        AppQueryResult row = resultTableModel.getResultAt(modelRow);

        JPopupMenu menu = new JPopupMenu();
        if (!isBlank(row.getConfigurationUrl())) {
            JMenuItem openItem = new JMenuItem("在浏览器中打开编排页面");
            openItem.addActionListener(ev -> openUrl(row.getConfigurationUrl()));
            menu.add(openItem);

            JMenuItem copyUrlItem = new JMenuItem("复制编排链接");
            copyUrlItem.addActionListener(ev -> copyText(row.getConfigurationUrl(), "已复制编排链接"));
            menu.add(copyUrlItem);
            menu.addSeparator();
        }
        if (viewCol >= 0) {
            int modelCol = resultTable.convertColumnIndexToModel(viewCol);
            String cellVal = resultTableModel.getCopyValueAt(modelRow, modelCol);
            JMenuItem copyCellItem = new JMenuItem("复制当前单元格");
            copyCellItem.addActionListener(ev -> copyText(cellVal, "已复制单元格内容"));
            menu.add(copyCellItem);
        }
        if (!isBlank(row.getToken())) {
            JMenuItem copyTokenItem = new JMenuItem("复制 API Token");
            copyTokenItem.addActionListener(ev -> copyText(row.getToken(), "已复制 Token"));
            menu.add(copyTokenItem);
        }
        if (!isBlank(row.getAppId())) {
            JMenuItem copyAppIdItem = new JMenuItem("复制 app_id");
            copyAppIdItem.addActionListener(ev -> copyText(row.getAppId(), "已复制 app_id"));
            menu.add(copyAppIdItem);
        }
        JMenuItem copyRowsItem = new JMenuItem("复制选中行 (TSV)");
        copyRowsItem.addActionListener(ev -> copySelectedRows());
        menu.add(copyRowsItem);

        if (!isBlank(row.getAppId())) {
            menu.addSeparator();
            JMenuItem toBatchItem = new JMenuItem("带入「批量换模型」工作台");
            toBatchItem.addActionListener(ev -> sendSelectedAppsToBatchReplace());
            menu.add(toBatchItem);
        }
        menu.show(resultTable, e.getX(), e.getY());
    }

    private void handleLinkClick(MouseEvent event) {
        int viewCol = resultTable.columnAtPoint(event.getPoint());
        int viewRow = resultTable.rowAtPoint(event.getPoint());
        if (viewCol < 0 || viewRow < 0) return;
        int modelCol = resultTable.convertColumnIndexToModel(viewCol);
        boolean openAction = modelCol == ResultTableModel.CONFIGURATION_COLUMN;
        boolean copyAction = modelCol == ResultTableModel.COPY_CONFIGURATION_COLUMN;
        if (!openAction && !copyAction) return;

        AppQueryResult row = resultTableModel.getResultAt(resultTable.convertRowIndexToModel(viewRow));
        String url = row.getConfigurationUrl();
        if (isBlank(url)) return;
        if (openAction) {
            openUrl(url);
        } else {
            copyText(url, "已复制编排链接：" + url);
        }
    }

    private boolean isLinkCell(MouseEvent event) {
        int viewCol = resultTable.columnAtPoint(event.getPoint());
        int viewRow = resultTable.rowAtPoint(event.getPoint());
        if (viewCol < 0 || viewRow < 0) return false;
        int modelCol = resultTable.convertColumnIndexToModel(viewCol);
        if (modelCol != ResultTableModel.CONFIGURATION_COLUMN && modelCol != ResultTableModel.COPY_CONFIGURATION_COLUMN) {
            return false;
        }
        AppQueryResult row = resultTableModel.getResultAt(resultTable.convertRowIndexToModel(viewRow));
        return !isBlank(row.getConfigurationUrl());
    }

    private void clearAll() {
        tokenTextArea.setText("");
        reverseKeywordField.setText("");
        resultFilterField.setText("");
        statusFilterCombo.setSelectedIndex(0);
        resultTableModel.setResults(new ArrayList<AppQueryResult>());
        summaryLabel.setText("暂无查询结果");
        reportStatus("已清空");
    }

    private void copySelectedRows() {
        int[] selectedRows = resultTable.getSelectedRows();
        if (selectedRows.length == 0) {
            JOptionPane.showMessageDialog(this, "请先选择要复制的结果行", "复制选中", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        copyRows(selectedRows);
    }

    private void copyAllRows() {
        int rowCount = resultTable.getRowCount();
        if (rowCount == 0) {
            JOptionPane.showMessageDialog(this, "当前没有可复制的结果", "复制全部", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        int[] rows = new int[rowCount];
        for (int i = 0; i < rowCount; i++) rows[i] = i;
        copyRows(rows);
    }

    private void copyRows(int[] viewRows) {
        StringBuilder builder = new StringBuilder();
        for (int c = 0; c < resultTableModel.getColumnCount(); c++) {
            if (c > 0) builder.append('\t');
            builder.append(resultTableModel.getColumnName(c));
        }
        builder.append(System.lineSeparator());
        for (int viewRow : viewRows) {
            int modelRow = resultTable.convertRowIndexToModel(viewRow);
            for (int c = 0; c < resultTableModel.getColumnCount(); c++) {
                if (c > 0) builder.append('\t');
                builder.append(resultTableModel.getCopyValueAt(modelRow, c));
            }
            builder.append(System.lineSeparator());
        }
        copyText(builder.toString(), "已复制 " + viewRows.length + " 行");
    }

    private void copyText(String text, String statusMsg) {
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text == null ? "" : text), null);
        reportStatus(statusMsg);
    }

    private void openUrl(String url) {
        if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            JOptionPane.showMessageDialog(this, "当前环境不支持自动打开浏览器：" + url, "打开编排", JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            Desktop.getDesktop().browse(URI.create(url));
            reportStatus("已打开编排：" + url);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "打开编排失败", JOptionPane.ERROR_MESSAGE);
        }
    }

    private String buildSummary(List<AppQueryResult> results) {
        int success = 0, notFound = 0, dbError = 0, invalid = 0;
        for (AppQueryResult r : results) {
            if (r.getStatus() == QueryStatus.SUCCESS) success++;
            else if (r.getStatus() == QueryStatus.NOT_FOUND) notFound++;
            else if (r.getStatus() == QueryStatus.DB_ERROR) dbError++;
            else if (r.getStatus() == QueryStatus.INVALID_TOKEN) invalid++;
        }
        return "共 " + results.size() + " 条 · 成功 " + success + " · 未找到 " + notFound
                + (dbError > 0 ? " · 数据库错误 " + dbError : "")
                + (invalid > 0 ? " · 无效 " + invalid : "");
    }

    private void setWorking(boolean working, String message) {
        queryButton.setEnabled(!working);
        reverseSearchButton.setEnabled(!working);
        clearButton.setEnabled(!working);
        if (message != null) {
            reportStatus(message);
        }
    }

    private void reportStatus(String message) {
        if (statusConsumer != null) {
            statusConsumer.accept(message);
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}

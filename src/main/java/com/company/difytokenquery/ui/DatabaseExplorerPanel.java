package com.company.difytokenquery.ui;

import com.company.difytokenquery.config.SqlFileService;
import com.company.difytokenquery.db.DatasourceConfig;
import com.company.difytokenquery.db.DifyDatabaseService;
import com.company.difytokenquery.db.SqlQueryResult;
import com.company.difytokenquery.db.SqlQueryService;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;
import org.fife.ui.rtextarea.RTextScrollPane;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JTree;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.TreeExpansionEvent;
import javax.swing.event.TreeWillExpandListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/** Embedded PostgreSQL database explorer & syntax-highlighted SQL workbench with read-only guard and JSON preview. */
public class DatabaseExplorerPanel extends JPanel {
    private static final Map<String, String> DIFY_SQL_TEMPLATES = new LinkedHashMap<String, String>();
    static {
        DIFY_SQL_TEMPLATES.put("查询全部 Dify 应用",
                "SELECT id, name, mode, status, updated_at\nFROM apps\nORDER BY updated_at DESC NULLS LAST;");
        DIFY_SQL_TEMPLATES.put("查询应用与 API Token",
                "SELECT a.name, a.mode, a.id AS app_id, t.token, t.created_at\nFROM api_tokens t\nJOIN apps a ON a.id = t.app_id\nORDER BY a.updated_at DESC NULLS LAST;");
        DIFY_SQL_TEMPLATES.put("查询工作流草稿与版本",
                "SELECT a.name, w.id AS workflow_id, w.version, w.updated_at, w.graph\nFROM workflows w\nJOIN apps a ON a.id = w.app_id\nORDER BY w.updated_at DESC NULLS LAST;");
        DIFY_SQL_TEMPLATES.put("按应用模式统计数量",
                "SELECT mode, status, COUNT(*) AS app_count\nFROM apps\nGROUP BY mode, status\nORDER BY app_count DESC;");
        DIFY_SQL_TEMPLATES.put("查询知识库列表",
                "SELECT id, name, indexing_technique, embedding_model_provider, embedding_model, created_at\nFROM datasets\nORDER BY created_at DESC;");
    }

    private DatasourceConfig datasource;
    private final DifyDatabaseService metadataService = new DifyDatabaseService();
    private final SqlQueryService sqlService = new SqlQueryService();
    private final SqlFileService fileService = new SqlFileService();
    private final Consumer<String> statusConsumer;

    private final DefaultMutableTreeNode root;
    private final JTree tree;
    private final JTextField treeFilterField = new JTextField(14);
    private final JTable structureTable = new JTable(new StructureTableModel());
    private final JLabel structureTitleLabel = new JLabel("表结构（单击左侧表查看）");
    private final JTabbedPane sqlTabs = new JTabbedPane();
    private final JCheckBox readOnlyCheckBox = new JCheckBox("只读保护", true);
    private final List<SqlEditorTab> editors = new ArrayList<SqlEditorTab>();
    private boolean initializedData = false;

    public DatabaseExplorerPanel(DatasourceConfig datasource, Consumer<String> statusConsumer) {
        super(new BorderLayout(0, 8));
        this.datasource = datasource == null ? new DatasourceConfig() : datasource.copy();
        this.statusConsumer = statusConsumer;
        this.root = new DefaultMutableTreeNode(new BrowserNode(BrowserNode.ROOT, this.datasource.getName(), null, null, null));
        this.tree = new JTree(new DefaultTreeModel(root));
        setOpaque(false);
        initComponents();
    }

    public void setDatasource(DatasourceConfig newDatasource, boolean loadNow) {
        this.datasource = newDatasource == null ? new DatasourceConfig() : newDatasource.copy();
        root.setUserObject(new BrowserNode(BrowserNode.ROOT, this.datasource.getName(), null, null, null));
        if (loadNow) {
            loadDatabases();
            if (!initializedData) {
                loadSavedQueries();
                initializedData = true;
            }
        } else {
            root.removeAllChildren();
            ((DefaultTreeModel) tree.getModel()).reload();
        }
    }

    public void ensureLoaded() {
        if (!initializedData) {
            initializedData = true;
            loadSavedQueries();
            loadDatabases();
        }
    }

    public void refreshEditorThemes() {
        for (SqlEditorTab tab : editors) {
            JsonViewerDialog.applyEditorTheme(tab.textArea);
        }
        updateReadOnlyLabelStyle();
    }

    private void initComponents() {
        // --- Left: Database Object Tree Card ---
        JPanel leftCard = UiTheme.createCardPanel(new BorderLayout(0, 6));
        JPanel leftHeader = new JPanel(new BorderLayout(6, 0));
        leftHeader.setOpaque(false);
        JLabel treeTitle = new JLabel("数据库对象");
        treeTitle.setFont(UiTheme.sectionFont());
        JButton refreshBtn = new JButton("刷新");
        UiTheme.styleSecondaryButton(refreshBtn);
        refreshBtn.addActionListener(e -> loadDatabases());
        leftHeader.add(treeTitle, BorderLayout.WEST);
        leftHeader.add(refreshBtn, BorderLayout.EAST);

        UiTheme.styleSearchField(treeFilterField, "定位表名 (回车跳转)...");
        treeFilterField.addActionListener(e -> jumpToMatchingNode());

        JPanel leftTop = new JPanel(new BorderLayout(0, 6));
        leftTop.setOpaque(false);
        leftTop.add(leftHeader, BorderLayout.NORTH);
        leftTop.add(treeFilterField, BorderLayout.SOUTH);

        tree.setRootVisible(true);
        tree.setShowsRootHandles(true);
        tree.setRowHeight(24);
        tree.addTreeWillExpandListener(new TreeWillExpandListener() {
            @Override
            public void treeWillExpand(TreeExpansionEvent event) {
                loadChildren((DefaultMutableTreeNode) event.getPath().getLastPathComponent());
            }

            @Override
            public void treeWillCollapse(TreeExpansionEvent event) {
            }
        });
        tree.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                TreePath path = tree.getPathForLocation(event.getX(), event.getY());
                if (path == null) return;
                DefaultMutableTreeNode node = (DefaultMutableTreeNode) path.getLastPathComponent();
                Object uo = node.getUserObject();
                if (!(uo instanceof BrowserNode)) return;
                BrowserNode data = (BrowserNode) uo;
                if (event.getClickCount() == 1 && data.type == BrowserNode.TABLE) {
                    showColumns(data);
                }
                if (event.getClickCount() == 2 && (data.type == BrowserNode.DATABASE || data.type == BrowserNode.TABLE)) {
                    openQueryFor(data);
                }
            }
        });

        JScrollPane treeScroll = new JScrollPane(tree);
        UiTheme.styleScrollPane(treeScroll);

        JLabel treeHint = new JLabel("单击表看结构 · 双击表建查询");
        treeHint.setFont(UiTheme.smallFont());
        treeHint.setForeground(UiTheme.mutedTextColor());

        leftCard.add(leftTop, BorderLayout.NORTH);
        leftCard.add(treeScroll, BorderLayout.CENTER);
        leftCard.add(treeHint, BorderLayout.SOUTH);
        leftCard.setMinimumSize(new Dimension(180, 150));

        // --- Right: Toolbar + Structure Table + SQL Tabs ---
        JPanel toolbar = new JPanel(new BorderLayout(8, 0));
        toolbar.setOpaque(false);

        JPanel leftActions = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        leftActions.setOpaque(false);
        JButton newQuery = new JButton("新建 SQL");
        UiTheme.stylePrimaryButton(newQuery);
        JButton templateBtn = new JButton("Dify 常用 SQL", UiIcons.of(UiIcons.Kind.CHEVRON_DOWN, 12));
        templateBtn.setHorizontalTextPosition(SwingConstants.LEFT);
        templateBtn.setIconTextGap(6);
        JButton saveBtn = new JButton("保存");
        JButton saveAsBtn = new JButton("另存为");
        UiTheme.styleSecondaryButton(templateBtn);
        UiTheme.styleSecondaryButton(saveBtn);
        UiTheme.styleSecondaryButton(saveAsBtn);

        newQuery.addActionListener(e -> {
            BrowserNode selected = selectedBrowserNode();
            openQueryFor(selected == null || selected.type == BrowserNode.ROOT ? null : selected);
        });
        templateBtn.addActionListener(e -> showTemplateMenu(templateBtn));
        saveBtn.addActionListener(e -> saveCurrent(false));
        saveAsBtn.addActionListener(e -> saveCurrent(true));

        leftActions.add(newQuery);
        leftActions.add(templateBtn);
        leftActions.add(saveBtn);
        leftActions.add(saveAsBtn);

        JPanel rightActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightActions.setOpaque(false);
        readOnlyCheckBox.setOpaque(false);
        readOnlyCheckBox.setToolTipText("开启时禁止执行 UPDATE / DELETE / INSERT / DROP 等写操作");
        readOnlyCheckBox.addActionListener(e -> updateReadOnlyLabelStyle());
        updateReadOnlyLabelStyle();
        rightActions.add(readOnlyCheckBox);

        toolbar.add(leftActions, BorderLayout.WEST);
        toolbar.add(rightActions, BorderLayout.EAST);

        // Structure card
        UiTheme.styleTable(structureTable);
        structureTable.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        UiTheme.enableSmartCellCopy(structureTable, null, this::reportStatus);
        structureTable.setAutoCreateRowSorter(true);
        structureTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        int[] widths = {55, 190, 130, 130, 70, 210, 240};
        for (int i = 0; i < widths.length; i++) {
            structureTable.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        JPanel structCard = UiTheme.createCardPanel(new BorderLayout(0, 6));
        structureTitleLabel.setFont(UiTheme.sectionFont());
        JScrollPane structScroll = new JScrollPane(structureTable);
        UiTheme.styleScrollPane(structScroll);
        structCard.add(structureTitleLabel, BorderLayout.NORTH);
        structCard.add(structScroll, BorderLayout.CENTER);
        structCard.setMinimumSize(new Dimension(0, 110));

        // SQL Tabs card
        JPanel tabsCard = UiTheme.createCardPanel(new BorderLayout(0, 0));
        tabsCard.add(sqlTabs, BorderLayout.CENTER);
        tabsCard.setMinimumSize(new Dimension(200, 160));

        JSplitPane rightSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, structCard, tabsCard);
        rightSplit.setResizeWeight(0.22);
        rightSplit.setDividerLocation(175);
        rightSplit.setContinuousLayout(true);
        rightSplit.setBorder(BorderFactory.createEmptyBorder());
        rightSplit.setOpaque(false);

        JPanel rightContainer = new JPanel(new BorderLayout(0, 8));
        rightContainer.setOpaque(false);
        rightContainer.setMinimumSize(new Dimension(260, 200));
        rightContainer.add(toolbar, BorderLayout.NORTH);
        rightContainer.add(rightSplit, BorderLayout.CENTER);

        JSplitPane mainSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftCard, rightContainer);
        mainSplit.setDividerLocation(265);
        mainSplit.setContinuousLayout(true);
        mainSplit.setBorder(BorderFactory.createEmptyBorder());
        mainSplit.setOpaque(false);

        add(mainSplit, BorderLayout.CENTER);
    }

    private void updateReadOnlyLabelStyle() {
        if (readOnlyCheckBox.isSelected()) {
            readOnlyCheckBox.setText("只读保护（已开启）");
            readOnlyCheckBox.setForeground(UiTheme.successColor());
        } else {
            readOnlyCheckBox.setText("只读保护（已关闭 - 允许写库）");
            readOnlyCheckBox.setForeground(UiTheme.dangerColor());
        }
    }

    private void showTemplateMenu(JButton anchor) {
        JPopupMenu menu = new JPopupMenu();
        for (final Map.Entry<String, String> entry : DIFY_SQL_TEMPLATES.entrySet()) {
            JMenuItem item = new JMenuItem(entry.getKey());
            item.addActionListener(ev -> openNewTabWithSql(datasource.getDatabase(), entry.getKey(), entry.getValue(), null));
            menu.add(item);
        }
        menu.show(anchor, 0, anchor.getHeight());
    }

    private void jumpToMatchingNode() {
        String keyword = treeFilterField.getText().trim().toLowerCase(Locale.ROOT);
        if (keyword.isEmpty()) return;
        DefaultMutableTreeNode match = findNode(root, keyword);
        if (match == null) {
            reportStatus("未在已展开的数据库对象中找到「" + keyword + "」");
            return;
        }
        TreePath path = new TreePath(match.getPath());
        tree.setSelectionPath(path);
        tree.scrollPathToVisible(path);
        Object uo = match.getUserObject();
        if (uo instanceof BrowserNode && ((BrowserNode) uo).type == BrowserNode.TABLE) {
            showColumns((BrowserNode) uo);
        }
    }

    private DefaultMutableTreeNode findNode(DefaultMutableTreeNode current, String keyword) {
        Object uo = current.getUserObject();
        if (uo instanceof BrowserNode) {
            BrowserNode bn = (BrowserNode) uo;
            if (bn.type == BrowserNode.TABLE && bn.label != null && bn.label.toLowerCase(Locale.ROOT).contains(keyword)) {
                return current;
            }
        }
        for (int i = 0; i < current.getChildCount(); i++) {
            DefaultMutableTreeNode found = findNode((DefaultMutableTreeNode) current.getChildAt(i), keyword);
            if (found != null) return found;
        }
        return null;
    }

    public void loadDatabases() {
        if (datasource == null || !datasource.isEnabled()) {
            reportStatus("当前未选择可用的 Dify 环境");
            return;
        }
        reportStatus("正在加载数据库列表...");
        root.removeAllChildren();
        ((DefaultTreeModel) tree.getModel()).reload();
        new SwingWorker<List<String>, Void>() {
            private Exception failure;

            @Override
            protected List<String> doInBackground() {
                try {
                    return metadataService.listDatabases(datasource);
                } catch (Exception e) {
                    failure = e;
                    return new ArrayList<String>();
                }
            }

            @Override
            protected void done() {
                if (failure != null) {
                    reportStatus("加载数据库失败：" + failure.getMessage());
                    return;
                }
                for (String db : getQuiet()) {
                    DefaultMutableTreeNode dbNode = new DefaultMutableTreeNode(new BrowserNode(BrowserNode.DATABASE, db, db, null, null));
                    dbNode.add(new DefaultMutableTreeNode("加载中..."));
                    root.add(dbNode);
                }
                ((DefaultTreeModel) tree.getModel()).reload(root);
                tree.expandRow(0);
                reportStatus("已加载 " + root.getChildCount() + " 个数据库");
            }

            private List<String> getQuiet() {
                try { return get(); } catch (Exception e) { return new ArrayList<String>(); }
            }
        }.execute();
    }

    private void loadChildren(DefaultMutableTreeNode node) {
        Object uo = node.getUserObject();
        if (!(uo instanceof BrowserNode)) return;
        BrowserNode data = (BrowserNode) uo;
        if (data.type != BrowserNode.ROOT && node.getChildCount() > 0
                && !("加载中...".equals(node.getChildAt(0).toString()))) {
            return;
        }
        if (data.type != BrowserNode.DATABASE && data.type != BrowserNode.SCHEMA) return;
        node.removeAllChildren();
        reportStatus("正在加载 " + data.label + "...");
        new SwingWorker<List<String>, Void>() {
            private Exception failure;

            @Override
            protected List<String> doInBackground() {
                try {
                    return data.type == BrowserNode.DATABASE
                            ? metadataService.listSchemas(datasource, data.database)
                            : metadataService.listTables(datasource, data.database, data.schema);
                } catch (Exception e) {
                    failure = e;
                    return new ArrayList<String>();
                }
            }

            @Override
            protected void done() {
                if (failure != null) {
                    reportStatus("加载失败：" + failure.getMessage());
                    return;
                }
                for (String value : getQuiet()) {
                    int type = data.type == BrowserNode.DATABASE ? BrowserNode.SCHEMA : BrowserNode.TABLE;
                    DefaultMutableTreeNode child = new DefaultMutableTreeNode(new BrowserNode(
                            type, value, data.database,
                            data.type == BrowserNode.DATABASE ? value : data.schema,
                            type == BrowserNode.TABLE ? value : null
                    ));
                    if (type == BrowserNode.SCHEMA) {
                        child.add(new DefaultMutableTreeNode("加载中..."));
                    }
                    node.add(child);
                }
                ((DefaultTreeModel) tree.getModel()).reload(node);
                reportStatus("已加载 " + node.getChildCount() + " 项");
            }

            private List<String> getQuiet() {
                try { return get(); } catch (Exception e) { return new ArrayList<String>(); }
            }
        }.execute();
    }

    private void showColumns(BrowserNode table) {
        reportStatus("正在读取表结构：" + table.schema + "." + table.table);
        new SwingWorker<List<DifyDatabaseService.ColumnInfo>, Void>() {
            private Exception failure;

            @Override
            protected List<DifyDatabaseService.ColumnInfo> doInBackground() {
                try {
                    return metadataService.listColumns(datasource, table.database, table.schema, table.table);
                } catch (Exception e) {
                    failure = e;
                    return new ArrayList<DifyDatabaseService.ColumnInfo>();
                }
            }

            @Override
            protected void done() {
                if (failure != null) {
                    reportStatus("读取表结构失败：" + failure.getMessage());
                    return;
                }
                try {
                    List<DifyDatabaseService.ColumnInfo> cols = get();
                    ((StructureTableModel) structureTable.getModel()).setColumns(cols);
                    structureTitleLabel.setText("表结构：" + table.schema + "." + table.table + "（共 " + cols.size() + " 列）");
                    reportStatus("已加载表结构：" + table.schema + "." + table.table);
                } catch (Exception e) {
                    reportStatus("读取表结构失败：" + e.getMessage());
                }
            }
        }.execute();
    }

    private void openQueryFor(BrowserNode node) {
        String database = node == null ? datasource.getDatabase() : node.database;
        String sql = "";
        String title = database == null || database.isEmpty() ? "SQL" : database;
        if (node != null && node.type == BrowserNode.TABLE) {
            sql = "SELECT *\nFROM \"" + quote(node.schema) + "\".\"" + quote(node.table) + "\";";
            title = node.table;
        }
        openNewTabWithSql(database, title, sql, null);
    }

    private void openNewTabWithSql(String database, String title, String sql, Path file) {
        SqlEditorTab editor = new SqlEditorTab(database, title, sql, file);
        editors.add(editor);
        sqlTabs.addTab(title, editor);
        int idx = sqlTabs.indexOfComponent(editor);
        sqlTabs.setTabComponentAt(idx, createTabHeader(editor));
        sqlTabs.setSelectedComponent(editor);
    }

    private JPanel createTabHeader(final SqlEditorTab editor) {
        JPanel header = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        header.setOpaque(false);
        header.add(editor.tabTitleLabel);

        JButton closeBtn = new JButton(UiIcons.of(UiIcons.Kind.CLOSE, 10));
        closeBtn.setBorder(BorderFactory.createEmptyBorder(2, 3, 2, 3));
        closeBtn.setContentAreaFilled(false);
        closeBtn.setFocusable(false);
        closeBtn.setToolTipText("关闭此 SQL 标签页");
        closeBtn.addActionListener(e -> closeTab(editor));
        header.add(closeBtn);
        return header;
    }

    private void closeTab(SqlEditorTab editor) {
        if (editor.dirty) {
            int choice = JOptionPane.showConfirmDialog(
                    this,
                    "SQL 标签「" + editor.baseTitle + "」有未保存的修改，是否先保存？",
                    "关闭标签页",
                    JOptionPane.YES_NO_CANCEL_OPTION
            );
            if (choice == JOptionPane.CANCEL_OPTION || choice == JOptionPane.CLOSED_OPTION) {
                return;
            }
            if (choice == JOptionPane.YES_OPTION) {
                sqlTabs.setSelectedComponent(editor);
                saveCurrent(false);
                if (editor.dirty) {
                    return;
                }
            }
        }
        editors.remove(editor);
        sqlTabs.remove(editor);
    }

    private BrowserNode selectedBrowserNode() {
        TreePath path = tree.getSelectionPath();
        if (path == null) return null;
        Object value = ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
        return value instanceof BrowserNode ? (BrowserNode) value : null;
    }

    private String quote(String value) {
        return value == null ? "" : value.replace("\"", "\"\"");
    }

    private void loadSavedQueries() {
        try {
            List<Path> saved = fileService.list();
            for (Path file : saved) {
                openNewTabWithSql(datasource.getDatabase(), file.getFileName().toString(), fileService.read(file), file);
            }
            if (saved.isEmpty()) {
                openNewTabWithSql(datasource.getDatabase(), "快速查询", DIFY_SQL_TEMPLATES.values().iterator().next(), null);
            }
        } catch (IOException e) {
            reportStatus("读取已保存 SQL 失败：" + e.getMessage());
        }
    }

    private SqlEditorTab currentEditor() {
        int index = sqlTabs.getSelectedIndex();
        return index < 0 ? null : (SqlEditorTab) sqlTabs.getComponentAt(index);
    }

    private void saveCurrent(boolean saveAs) {
        SqlEditorTab editor = currentEditor();
        if (editor == null) {
            JOptionPane.showMessageDialog(this, "请先打开 SQL 查询页", "保存 SQL", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        if (saveAs || editor.file == null) {
            JFileChooser chooser = new JFileChooser(fileService.getDirectory().toFile());
            chooser.setDialogTitle("保存 SQL 文件");
            chooser.setSelectedFile(fileService.createPath(editor.baseTitle + ".sql").toFile());
            if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
            Path selected = chooser.getSelectedFile().toPath();
            if (!selected.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".sql")) {
                selected = selected.resolveSibling(selected.getFileName() + ".sql");
            }
            editor.file = selected;
        }
        try {
            fileService.save(editor.file, editor.textArea.getText());
            editor.markSaved(editor.file.getFileName().toString());
            reportStatus("已保存：" + editor.file);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "保存 SQL 失败", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void reportStatus(String msg) {
        if (statusConsumer != null) {
            statusConsumer.accept(msg);
        }
    }

    private class SqlEditorTab extends JPanel {
        private final RSyntaxTextArea textArea = new RSyntaxTextArea();
        private final JTable resultTable = new JTable(new SqlResultTableModel());
        private final JLabel resultStatus = new JLabel("未执行");
        private final JLabel totalLabel = new JLabel("总量：-");
        private final JComboBox<Integer> pageSize = new JComboBox<Integer>(new Integer[]{100, 500, 1000});
        private final JButton executeBtn = new JButton("执行 (Ctrl+Enter)");
        private final JButton previous = new JButton("上一页");
        private final JButton next = new JButton("下一页");
        private final JLabel tabTitleLabel = new JLabel();

        private String baseTitle;
        private Path file;
        private String database;
        private boolean dirty;
        private int page;
        private long total = -1L;
        private int requestId;

        SqlEditorTab(String database, String title, String sql, Path file) {
            super(new BorderLayout(0, 6));
            this.database = database;
            this.baseTitle = title;
            this.file = file;
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(6, 2, 2, 2));
            tabTitleLabel.setText(title);

            textArea.setSyntaxEditingStyle(SyntaxConstants.SYNTAX_STYLE_SQL);
            textArea.setCodeFoldingEnabled(false);
            textArea.setAntiAliasingEnabled(true);
            textArea.setTabSize(4);
            textArea.setText(sql == null ? "" : sql);
            textArea.setCaretPosition(0);
            JsonViewerDialog.applyEditorTheme(textArea);

            textArea.getDocument().addDocumentListener(new DocumentListener() {
                @Override public void insertUpdate(DocumentEvent e) { markDirty(); }
                @Override public void removeUpdate(DocumentEvent e) { markDirty(); }
                @Override public void changedUpdate(DocumentEvent e) { markDirty(); }
            });

            textArea.getInputMap(RSyntaxTextArea.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("control S"), "saveSql");
            textArea.getActionMap().put("saveSql", new AbstractAction() {
                @Override public void actionPerformed(ActionEvent event) { saveCurrent(false); }
            });
            textArea.getInputMap(RSyntaxTextArea.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("control ENTER"), "execSql");
            textArea.getInputMap(RSyntaxTextArea.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("F5"), "execSql");
            textArea.getActionMap().put("execSql", new AbstractAction() {
                @Override public void actionPerformed(ActionEvent event) { page = 0; executeSql(); }
            });

            RTextScrollPane editorScroll = new RTextScrollPane(textArea);
            editorScroll.setLineNumbersEnabled(true);
            UiTheme.styleScrollPane(editorScroll);

            UiTheme.styleTable(resultTable);
            resultTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
            resultTable.setAutoCreateRowSorter(true);
            resultTable.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
            UiTheme.enableSmartCellCopy(resultTable, null, DatabaseExplorerPanel.this::reportStatus);
            resultTable.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)) {
                        openCellPreview(e);
                    }
                }

                @Override
                public void mousePressed(MouseEvent e) { maybeShowResultPopup(e); }
                @Override
                public void mouseReleased(MouseEvent e) { maybeShowResultPopup(e); }
            });

            UiTheme.stylePrimaryButton(executeBtn);
            UiTheme.styleSecondaryButton(previous);
            UiTheme.styleSecondaryButton(next);
            JButton exportCsvBtn = new JButton("导出 CSV");
            UiTheme.styleSecondaryButton(exportCsvBtn);

            executeBtn.addActionListener(e -> { page = 0; executeSql(); });
            previous.addActionListener(e -> { if (page > 0) { page--; executeSql(); } });
            next.addActionListener(e -> { if (total < 0 || (long) (page + 1) * pageSizeValue() < total) { page++; executeSql(); } });
            exportCsvBtn.addActionListener(e -> CsvExporter.exportTable(this, resultTable, "sql-query-result.csv", null));
            previous.setEnabled(false);
            next.setEnabled(false);
            pageSize.addActionListener(e -> { page = 0; executeSql(); });

            JPanel actions = new JPanel(new BorderLayout(8, 0));
            actions.setOpaque(false);

            JPanel leftAct = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
            leftAct.setOpaque(false);
            leftAct.add(executeBtn);
            leftAct.add(new JLabel("每页"));
            leftAct.add(pageSize);
            leftAct.add(previous);
            leftAct.add(next);
            leftAct.add(totalLabel);
            leftAct.add(resultStatus);

            JPanel rightAct = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
            rightAct.setOpaque(false);
            JLabel dblClickHint = new JLabel("双击单元格可格式化查看 JSON");
            dblClickHint.setFont(UiTheme.smallFont());
            dblClickHint.setForeground(UiTheme.mutedTextColor());
            rightAct.add(dblClickHint);
            rightAct.add(exportCsvBtn);

            actions.add(leftAct, BorderLayout.WEST);
            actions.add(rightAct, BorderLayout.EAST);

            JScrollPane resultScroll = new JScrollPane(resultTable);
            UiTheme.styleScrollPane(resultScroll);

            JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, editorScroll, resultScroll);
            split.setResizeWeight(0.42);
            split.setContinuousLayout(true);
            split.setBorder(BorderFactory.createEmptyBorder());
            split.setOpaque(false);

            add(actions, BorderLayout.NORTH);
            add(split, BorderLayout.CENTER);
        }

        private void markDirty() {
            if (!dirty) {
                dirty = true;
                tabTitleLabel.setText(baseTitle + " *");
            }
        }

        private void markSaved(String newTitle) {
            this.baseTitle = newTitle;
            this.dirty = false;
            tabTitleLabel.setText(newTitle);
        }

        private int pageSizeValue() {
            return (Integer) pageSize.getSelectedItem();
        }

        private void openCellPreview(MouseEvent e) {
            int viewRow = resultTable.rowAtPoint(e.getPoint());
            int viewCol = resultTable.columnAtPoint(e.getPoint());
            if (viewRow < 0 || viewCol < 0) return;
            int modelRow = resultTable.convertRowIndexToModel(viewRow);
            int modelCol = resultTable.convertColumnIndexToModel(viewCol);
            Object val = resultTable.getModel().getValueAt(modelRow, modelCol);
            String colName = resultTable.getModel().getColumnName(modelCol);
            Window owner = SwingUtilities.getWindowAncestor(DatabaseExplorerPanel.this);
            new JsonViewerDialog(owner, "单元格详情 - " + colName, val == null ? "" : String.valueOf(val)).setVisible(true);
        }

        private void maybeShowResultPopup(MouseEvent e) {
            if (!e.isPopupTrigger()) return;
            int viewRow = resultTable.rowAtPoint(e.getPoint());
            int viewCol = resultTable.columnAtPoint(e.getPoint());
            if (viewRow < 0 || viewCol < 0) return;
            if (!resultTable.isCellSelected(viewRow, viewCol)) {
                resultTable.changeSelection(viewRow, viewCol, false, false);
            }
            int modelRow = resultTable.convertRowIndexToModel(viewRow);
            int modelCol = resultTable.convertColumnIndexToModel(viewCol);
            Object val = resultTable.getModel().getValueAt(modelRow, modelCol);
            String text = val == null ? "" : String.valueOf(val);
            String colName = resultTable.getModel().getColumnName(modelCol);

            JPopupMenu menu = new JPopupMenu();
            JMenuItem previewItem = new JMenuItem("格式化预览 (JSON / 文本)");
            previewItem.addActionListener(ev -> {
                Window owner = SwingUtilities.getWindowAncestor(DatabaseExplorerPanel.this);
                new JsonViewerDialog(owner, "单元格详情 - " + colName, text).setVisible(true);
            });
            JMenuItem copyCellItem = new JMenuItem("复制当前单元格");
            copyCellItem.addActionListener(ev -> {
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
                reportStatus("已复制单元格内容");
            });
            JMenuItem copyRowItem = new JMenuItem("复制选中行 (TSV)");
            copyRowItem.addActionListener(ev -> copySelectedResultRows());

            menu.add(previewItem);
            menu.add(copyCellItem);
            menu.add(copyRowItem);
            menu.show(resultTable, e.getX(), e.getY());
        }

        private void copySelectedResultRows() {
            int[] viewRows = resultTable.getSelectedRows();
            if (viewRows.length == 0) return;
            SqlResultTableModel model = (SqlResultTableModel) resultTable.getModel();
            StringBuilder sb = new StringBuilder();
            for (int c = 0; c < model.getColumnCount(); c++) {
                if (c > 0) sb.append('\t');
                sb.append(model.getColumnName(c));
            }
            sb.append(System.lineSeparator());
            for (int vr : viewRows) {
                int mr = resultTable.convertRowIndexToModel(vr);
                for (int c = 0; c < model.getColumnCount(); c++) {
                    if (c > 0) sb.append('\t');
                    Object v = model.getValueAt(mr, c);
                    sb.append(v == null ? "" : String.valueOf(v));
                }
                sb.append(System.lineSeparator());
            }
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(sb.toString()), null);
            reportStatus("已复制 " + viewRows.length + " 行查询结果");
        }

        private void executeSql() {
            String selected = textArea.getSelectedText();
            final String sql = (selected == null || selected.trim().isEmpty()) ? textArea.getText() : selected;
            String normalized = SqlQueryService.normalizeSql(sql);
            if (normalized.isEmpty()) {
                resultStatus.setText("SQL 为空");
                return;
            }

            final boolean readOnly = readOnlyCheckBox.isSelected();
            if (!SqlQueryService.isQuery(normalized)) {
                if (readOnly) {
                    JOptionPane.showMessageDialog(
                            DatabaseExplorerPanel.this,
                            "当前已开启「只读保护」，已拦截写操作。\n如需执行 UPDATE / DELETE / INSERT / DDL，请先取消勾选右上角的“只读保护”。",
                            "只读保护拦截",
                            JOptionPane.WARNING_MESSAGE
                    );
                    resultStatus.setText("已拦截写操作（只读模式）");
                    return;
                }
                int confirm = JOptionPane.showConfirmDialog(
                        DatabaseExplorerPanel.this,
                        "检测到非查询语句，将直接修改数据库 [" + databaseDatasource().getDatabase() + "]：\n\n"
                                + (normalized.length() > 260 ? normalized.substring(0, 260) + "..." : normalized)
                                + "\n\n确定继续执行吗？",
                        "确认执行写操作",
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.WARNING_MESSAGE
                );
                if (confirm != JOptionPane.YES_OPTION) {
                    return;
                }
            }

            final int currentRequest = ++requestId;
            final int currentPage = page;
            final int size = pageSizeValue();
            final long startMs = System.currentTimeMillis();
            total = -1L;
            resultStatus.setText("执行中...");
            previous.setEnabled(false);
            next.setEnabled(false);
            executeBtn.setEnabled(false);

            new SwingWorker<SqlQueryResult, Void>() {
                private Exception failure;

                @Override
                protected SqlQueryResult doInBackground() {
                    try {
                        return sqlService.executePage(sql, databaseDatasource(), currentPage, size, readOnly);
                    } catch (Exception e) {
                        failure = e;
                        return null;
                    }
                }

                @Override
                protected void done() {
                    if (currentRequest != requestId) return;
                    executeBtn.setEnabled(true);
                    long elapsed = System.currentTimeMillis() - startMs;
                    if (failure != null) {
                        resultStatus.setText("失败：" + failure.getMessage());
                        totalLabel.setText("总量：-");
                        reportStatus("SQL 执行失败：" + failure.getMessage());
                        return;
                    }
                    try {
                        SqlQueryResult result = get();
                        ((SqlResultTableModel) resultTable.getModel()).setResult(result);
                        autoFitResultColumns();
                        if (result.isResultSet()) {
                            resultStatus.setText("第 " + (currentPage + 1) + " 页 · " + result.getRows().size() + " 条 (" + elapsed + " ms)");
                            updatePaging(SqlQueryService.isWrappableQuery(sql));
                            if (SqlQueryService.isWrappableQuery(sql)) {
                                countAsync(sql, currentRequest);
                            } else {
                                totalLabel.setText("总量：" + result.getRows().size());
                            }
                            reportStatus("SQL 查询完成，耗时 " + elapsed + " ms");
                        } else {
                            resultStatus.setText("执行成功，影响 " + result.getAffectedRows() + " 行 (" + elapsed + " ms)");
                            totalLabel.setText("总量：-");
                            reportStatus("SQL 写操作完成，影响 " + result.getAffectedRows() + " 行");
                        }
                    } catch (Exception e) {
                        resultStatus.setText("失败：" + e.getMessage());
                    }
                }
            }.execute();
        }

        private void autoFitResultColumns() {
            int colCount = resultTable.getColumnCount();
            for (int c = 0; c < colCount; c++) {
                String name = resultTable.getColumnName(c);
                int width = Math.max(110, Math.min(280, (name == null ? 10 : name.length()) * 11 + 40));
                resultTable.getColumnModel().getColumn(c).setPreferredWidth(width);
            }
        }

        private DatasourceConfig databaseDatasource() {
            return database == null || database.trim().isEmpty()
                    ? datasource.copy()
                    : datasource.copyForDatabase(database);
        }

        private void countAsync(final String sql, final int currentRequest) {
            new SwingWorker<Long, Void>() {
                @Override
                protected Long doInBackground() {
                    try {
                        return sqlService.count(sql, databaseDatasource());
                    } catch (Exception e) {
                        return -1L;
                    }
                }

                @Override
                protected void done() {
                    if (currentRequest != requestId) return;
                    try {
                        total = get();
                        totalLabel.setText(total >= 0 ? "总量：" + total : "总量：未知");
                        updatePaging(true);
                    } catch (Exception e) {
                        totalLabel.setText("总量：未知");
                    }
                }
            }.execute();
        }

        private void updatePaging(boolean wrappable) {
            if (!wrappable) {
                previous.setEnabled(false);
                next.setEnabled(false);
                return;
            }
            previous.setEnabled(page > 0);
            next.setEnabled(total < 0 || (long) (page + 1) * pageSizeValue() < total);
        }
    }

    private static class BrowserNode {
        static final int ROOT = 0, DATABASE = 1, SCHEMA = 2, TABLE = 3;
        final int type;
        final String label, database, schema, table;

        BrowserNode(int type, String label, String database, String schema, String table) {
            this.type = type;
            this.label = label;
            this.database = database;
            this.schema = schema;
            this.table = table;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static class StructureTableModel extends AbstractTableModel {
        private final String[] columns = {"序号", "列名", "数据类型", "内部类型", "可空", "默认值", "备注"};
        private List<DifyDatabaseService.ColumnInfo> rows = new ArrayList<DifyDatabaseService.ColumnInfo>();

        void setColumns(List<DifyDatabaseService.ColumnInfo> rows) {
            this.rows = rows == null ? new ArrayList<DifyDatabaseService.ColumnInfo>() : rows;
            fireTableDataChanged();
        }

        @Override public int getRowCount() { return rows.size(); }
        @Override public int getColumnCount() { return columns.length; }
        @Override public String getColumnName(int c) { return columns[c]; }

        @Override
        public Object getValueAt(int r, int c) {
            DifyDatabaseService.ColumnInfo v = rows.get(r);
            switch (c) {
                case 0: return v.getOrdinal();
                case 1: return v.getName();
                case 2: return v.getDataType();
                case 3: return v.getUdtName();
                case 4: return v.getNullable();
                case 5: return v.getDefaultValue();
                case 6: return v.getComment();
                default: return "";
            }
        }
    }
}

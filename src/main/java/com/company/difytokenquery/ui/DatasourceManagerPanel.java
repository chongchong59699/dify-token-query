package com.company.difytokenquery.ui;

import com.company.difytokenquery.config.AppConfig;
import com.company.difytokenquery.config.ConfigService;
import com.company.difytokenquery.db.DatasourceConfig;
import com.company.difytokenquery.db.DifyQueryService;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.function.Consumer;

/** Embedded panel for managing Dify PostgreSQL/Console environments, including sanitized import/export. */
public class DatasourceManagerPanel extends JPanel {
    private AppConfig config;
    private final ConfigService configService;
    private final DifyQueryService queryService;
    private final Runnable onConfigChanged;
    private final Consumer<String> statusConsumer;

    private final DatasourceTableModel tableModel = new DatasourceTableModel();
    private final JTable table = new JTable(tableModel);
    private boolean changed;

    public DatasourceManagerPanel(AppConfig config,
                                  ConfigService configService,
                                  DifyQueryService queryService,
                                  Runnable onConfigChanged,
                                  Consumer<String> statusConsumer) {
        super(new BorderLayout(0, 10));
        this.config = config;
        this.configService = configService;
        this.queryService = queryService;
        this.onConfigChanged = onConfigChanged;
        this.statusConsumer = statusConsumer;
        setOpaque(false);
        initComponents();
    }

    public void setConfig(AppConfig config) {
        this.config = config;
        tableModel.fireTableDataChanged();
    }

    public boolean isChanged() {
        return changed;
    }

    private void initComponents() {
        JPanel card = UiTheme.createCardPanel(new BorderLayout(0, 10));

        JPanel header = UiTheme.createSectionHeader(
                "Dify 环境配置管理",
                "管理多套现场 / 测试 Dify 数据库与控制台地址，支持脱敏导出分享给同事"
        );

        JPanel toolbar = new JPanel(new BorderLayout(8, 0));
        toolbar.setOpaque(false);

        JPanel leftBtns = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        leftBtns.setOpaque(false);
        JButton addButton = new JButton("新增环境");
        JButton editButton = new JButton("编辑");
        JButton defaultButton = new JButton("设为默认");
        JButton testButton = new JButton("测试连接");
        JButton deleteButton = new JButton("删除");
        UiTheme.stylePrimaryButton(addButton);
        UiTheme.styleSecondaryButton(editButton);
        UiTheme.styleSecondaryButton(defaultButton);
        UiTheme.styleSecondaryButton(testButton);
        UiTheme.styleSecondaryButton(deleteButton);

        leftBtns.add(addButton);
        leftBtns.add(editButton);
        leftBtns.add(defaultButton);
        leftBtns.add(testButton);
        leftBtns.add(deleteButton);

        JPanel rightBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        rightBtns.setOpaque(false);
        JButton importButton = new JButton("导入配置");
        JButton exportButton = new JButton("导出配置");
        UiTheme.styleSecondaryButton(importButton);
        UiTheme.styleSecondaryButton(exportButton);
        rightBtns.add(importButton);
        rightBtns.add(exportButton);

        toolbar.add(leftBtns, BorderLayout.WEST);
        toolbar.add(rightBtns, BorderLayout.EAST);

        JPanel topArea = new JPanel(new BorderLayout(0, 4));
        topArea.setOpaque(false);
        topArea.add(header, BorderLayout.NORTH);
        topArea.add(toolbar, BorderLayout.SOUTH);

        UiTheme.styleTable(table);
        table.setAutoCreateRowSorter(true);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        int[] widths = {56, 56, 165, 130, 62, 105, 110, 290, 220, 150};
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                if (event.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(event)) {
                    int row = table.rowAtPoint(event.getPoint());
                    if (row >= 0) {
                        table.setRowSelectionInterval(row, row);
                        editDatasource();
                    }
                }
            }
        });

        addButton.addActionListener(e -> addDatasource());
        editButton.addActionListener(e -> editDatasource());
        deleteButton.addActionListener(e -> deleteDatasource());
        defaultButton.addActionListener(e -> setDefaultDatasource());
        testButton.addActionListener(e -> testSelectedDatasource(testButton));
        importButton.addActionListener(e -> importConfig());
        exportButton.addActionListener(e -> exportConfig());

        JScrollPane scroll = new JScrollPane(table);
        UiTheme.styleScrollPane(scroll);

        JLabel pathHint = new JLabel("本地配置文件位置：" + configService.getConfigFile().toAbsolutePath());
        pathHint.setFont(UiTheme.smallFont());
        pathHint.setForeground(UiTheme.mutedTextColor());

        card.add(topArea, BorderLayout.NORTH);
        card.add(scroll, BorderLayout.CENTER);
        card.add(pathHint, BorderLayout.SOUTH);

        add(card, BorderLayout.CENTER);
    }

    private Window ownerWindow() {
        return SwingUtilities.getWindowAncestor(this);
    }

    private void addDatasource() {
        DatasourceEditDialog dialog = new DatasourceEditDialog(ownerWindow(), null);
        dialog.setVisible(true);
        DatasourceConfig result = dialog.getResult();
        if (result == null) return;
        config.getDatasources().add(result);
        if (config.getDatasources().size() == 1) {
            config.setDefaultDatasourceId(result.getId());
        }
        saveAndRefresh("已新增环境：" + result.getName());
    }

    private void editDatasource() {
        DatasourceConfig selected = getSelectedDatasource();
        if (selected == null) {
            showSelectTip();
            return;
        }
        DatasourceEditDialog dialog = new DatasourceEditDialog(ownerWindow(), selected);
        dialog.setVisible(true);
        DatasourceConfig result = dialog.getResult();
        if (result == null) return;
        selected.copyFrom(result);
        saveAndRefresh("已更新环境：" + result.getName());
    }

    private void deleteDatasource() {
        DatasourceConfig selected = getSelectedDatasource();
        if (selected == null) {
            showSelectTip();
            return;
        }
        if (config.getDatasources().size() <= 1) {
            JOptionPane.showMessageDialog(this, "至少保留一个 Dify 环境配置", "提示", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(this, "确定删除环境「" + selected.getName() + "」？", "确认删除", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) return;
        config.getDatasources().remove(selected);
        if (selected.getId().equals(config.getDefaultDatasourceId())) {
            config.setDefaultDatasourceId(config.getDatasources().get(0).getId());
        }
        saveAndRefresh("已删除环境：" + selected.getName());
    }

    private void setDefaultDatasource() {
        DatasourceConfig selected = getSelectedDatasource();
        if (selected == null) {
            showSelectTip();
            return;
        }
        config.setDefaultDatasourceId(selected.getId());
        saveAndRefresh("已设为默认环境：" + selected.getName());
    }

    private void testSelectedDatasource(JButton button) {
        DatasourceConfig selected = getSelectedDatasource();
        if (selected == null) {
            showSelectTip();
            return;
        }
        button.setEnabled(false);
        reportStatus("正在测试连接：" + selected.getName() + "...");
        new SwingWorker<Void, Void>() {
            private Exception failure;

            @Override
            protected Void doInBackground() {
                try {
                    queryService.testConnection(selected);
                } catch (SQLException e) {
                    failure = e;
                }
                return null;
            }

            @Override
            protected void done() {
                button.setEnabled(true);
                if (failure == null) {
                    reportStatus("连接成功：" + selected.getName());
                    JOptionPane.showMessageDialog(DatasourceManagerPanel.this, "数据库连接成功！", "测试连接", JOptionPane.INFORMATION_MESSAGE);
                } else {
                    reportStatus("连接失败：" + failure.getMessage());
                    JOptionPane.showMessageDialog(DatasourceManagerPanel.this, failure.getMessage(), "连接失败", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void exportConfig() {
        JCheckBox maskCheck = new JCheckBox("导出时自动脱敏数据库密码与 Dify 登录密码（推荐分享给同事时勾选）", true);
        int opt = JOptionPane.showConfirmDialog(this, maskCheck, "导出环境配置", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (opt != JOptionPane.OK_OPTION) return;

        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("导出 Dify 环境配置 JSON");
        chooser.setFileFilter(new FileNameExtensionFilter("JSON 文件 (*.json)", "json"));
        chooser.setSelectedFile(new File("dify-helper-environments.json"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;

        Path file = chooser.getSelectedFile().toPath();
        if (!file.getFileName().toString().toLowerCase().endsWith(".json")) {
            file = file.resolveSibling(file.getFileName().toString() + ".json");
        }
        try {
            configService.writeExportFile(file, config, maskCheck.isSelected());
            reportStatus("已导出环境配置：" + file.toAbsolutePath());
            JOptionPane.showMessageDialog(this, "导出成功：\n" + file.toAbsolutePath(), "导出配置", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "导出失败：" + e.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void importConfig() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("选择要导入的环境配置 JSON");
        chooser.setFileFilter(new FileNameExtensionFilter("JSON 文件 (*.json)", "json"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;

        JCheckBox overwriteCheck = new JCheckBox("若存在相同 ID 的环境则覆盖更新（保留本地已保存的密码）", true);
        int opt = JOptionPane.showConfirmDialog(this, overwriteCheck, "导入选项", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (opt != JOptionPane.OK_OPTION) return;

        try {
            String json = configService.readFileUtf8(chooser.getSelectedFile().toPath());
            int count = configService.importConfigJson(json, config, overwriteCheck.isSelected());
            saveAndRefresh("成功导入 " + count + " 条环境配置");
            JOptionPane.showMessageDialog(this, "成功导入 " + count + " 条 Dify 环境配置", "导入配置", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "导入失败：" + e.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
        }
    }

    private DatasourceConfig getSelectedDatasource() {
        int selectedRow = table.getSelectedRow();
        if (selectedRow < 0) return null;
        return config.getDatasources().get(table.convertRowIndexToModel(selectedRow));
    }

    private void saveAndRefresh(String statusMsg) {
        try {
            configService.save(config);
            changed = true;
            tableModel.fireTableDataChanged();
            reportStatus(statusMsg);
            if (onConfigChanged != null) {
                onConfigChanged.run();
            }
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "保存配置失败", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void showSelectTip() {
        JOptionPane.showMessageDialog(this, "请先选择一条 Dify 环境配置", "提示", JOptionPane.WARNING_MESSAGE);
    }

    private void reportStatus(String msg) {
        if (statusConsumer != null) {
            statusConsumer.accept(msg);
        }
    }

    private class DatasourceTableModel extends AbstractTableModel {
        private final String[] columns = {"默认", "启用", "名称", "Host", "Port", "Database", "数据库用户", "JDBC URL", "Dify前端地址", "Dify账号"};

        @Override
        public int getRowCount() {
            if (config == null || config.getDatasources() == null) return 0;
            return config.getDatasources().size();
        }

        @Override public int getColumnCount() { return columns.length; }
        @Override public String getColumnName(int column) { return columns[column]; }

        @Override
        public Object getValueAt(int rowIndex, int columnIndex) {
            DatasourceConfig ds = config.getDatasources().get(rowIndex);
            switch (columnIndex) {
                case 0: return ds.getId().equals(config.getDefaultDatasourceId());
                case 1: return ds.isEnabled();
                case 2: return ds.getName();
                case 3: return ds.getHost();
                case 4: return ds.getPort();
                case 5: return ds.getDatabase();
                case 6: return ds.getUsername();
                case 7: return ds.getEffectiveJdbcUrl();
                case 8: return ds.getDifyFrontendUrl();
                case 9: return ds.getDifyUsername();
                default: return "";
            }
        }

        @Override
        public Class<?> getColumnClass(int columnIndex) {
            if (columnIndex == 0 || columnIndex == 1) return Boolean.class;
            if (columnIndex == 4) return Integer.class;
            return String.class;
        }
    }
}

package com.company.difytokenquery.ui;

import com.company.difytokenquery.config.AppConfig;
import com.company.difytokenquery.config.ConfigService;
import com.company.difytokenquery.db.DatasourceConfig;
import com.company.difytokenquery.db.DifyQueryService;
import com.formdev.flatlaf.FlatClientProperties;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Toolkit;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Collections;
import java.util.Set;

/** Unified single-window modern desktop workbench for Dify operations. */
public class MainFrame extends JFrame {
    private static final String CARD_TOKEN = "TOKEN";
    private static final String CARD_BATCH = "BATCH";
    private static final String CARD_DB = "DB";
    private static final String CARD_ENV = "ENV";

    private final ConfigService configService;
    private final DifyQueryService queryService;

    private AppConfig config;
    private final JComboBox<DatasourceConfig> datasourceComboBox = new JComboBox<DatasourceConfig>();
    private final JLabel connIndicatorLabel = new JLabel("未检测");
    private final JButton testConnButton = new JButton("测试连接");
    private final JButton themeToggleButton = new JButton();

    private final JToggleButton navTokenBtn = createNavButton("Token 查询", UiIcons.Kind.SEARCH);
    private final JToggleButton navBatchBtn = createNavButton("批量换模型", UiIcons.Kind.SWAP);
    private final JToggleButton navDbBtn = createNavButton("数据库查询", UiIcons.Kind.DATABASE);
    private final JToggleButton navEnvBtn = createNavButton("Dify 环境", UiIcons.Kind.SETTINGS);

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel workspacePanel = new JPanel(cardLayout) {
        @Override
        public Color getBackground() {
            return UiTheme.appBackground();
        }
    };

    private TokenQueryPanel tokenQueryPanel;
    private BatchModelReplacePanel batchModelReplacePanel;
    private DatabaseExplorerPanel databaseExplorerPanel;
    private DatasourceManagerPanel datasourceManagerPanel;

    private final JLabel statusLabel = new JLabel("就绪");
    private final JLabel envHintLabel = new JLabel("");
    private boolean suppressingComboEvent = false;
    private String activeCard = CARD_TOKEN;

    public MainFrame(ConfigService configService, DifyQueryService queryService) {
        this.configService = configService;
        this.queryService = queryService;
        loadInitialConfig();
        initComponents();
        refreshDatasourceComboBox(null);
        switchToCard(CARD_TOKEN);
    }

    private void loadInitialConfig() {
        try {
            config = configService.load();
        } catch (IOException e) {
            config = ConfigService.createDefaultConfig();
        }
        UiTheme.setup(config.getTheme());
    }

    private void initComponents() {
        setTitle("Dify 运维小助手");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setPreferredSize(calculateDefaultWindowSize());
        setMinimumSize(new Dimension(1120, 740));
        setSize(calculateDefaultWindowSize());
        setLocationRelativeTo(null);

        // --- Header Bar ---
        JPanel headerBar = new JPanel(new BorderLayout(12, 0)) {
            @Override
            public Color getBackground() {
                return UiTheme.cardBackground();
            }

            @Override
            public void updateUI() {
                super.updateUI();
                setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, UiTheme.borderColor()),
                        BorderFactory.createEmptyBorder(8, 16, 8, 16)
                ));
            }
        };
        headerBar.setOpaque(true);
        headerBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UiTheme.borderColor()),
                BorderFactory.createEmptyBorder(8, 16, 8, 16)
        ));

        JPanel brandPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        brandPanel.setOpaque(false);
        JLabel logoLabel = new JLabel(UiIcons.of(UiIcons.Kind.LOGO, 24));
        JLabel titleLabel = new JLabel("Dify 运维小助手");
        titleLabel.setFont(UiTheme.titleFont());
        brandPanel.add(logoLabel);
        brandPanel.add(titleLabel);

        datasourceComboBox.setPrototypeDisplayValue(prototypeDatasource());
        datasourceComboBox.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                Component comp = super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof DatasourceConfig) {
                    DatasourceConfig ds = (DatasourceConfig) value;
                    setText(ds.isEnabled() ? ds.getName() : ds.getName() + "（禁用）");
                }
                return comp;
            }
        });
        datasourceComboBox.addActionListener(e -> {
            if (!suppressingComboEvent) {
                onDatasourceChanged();
            }
        });

        connIndicatorLabel.setFont(UiTheme.smallFont());
        connIndicatorLabel.setIcon(UiIcons.statusDot(UiTheme.mutedTextColor(), 10));
        UiTheme.styleSecondaryButton(testConnButton);
        testConnButton.addActionListener(e -> testCurrentConnection());

        updateThemeButtonAppearance();
        UiTheme.styleSecondaryButton(themeToggleButton);
        themeToggleButton.addActionListener(e -> toggleTheme());

        JPanel headerRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        headerRight.setOpaque(false);
        headerRight.add(new JLabel("当前环境："));
        headerRight.add(datasourceComboBox);
        headerRight.add(connIndicatorLabel);
        headerRight.add(testConnButton);
        headerRight.add(themeToggleButton);

        headerBar.add(brandPanel, BorderLayout.WEST);
        headerBar.add(headerRight, BorderLayout.EAST);

        // --- Left Sidebar ---
        JPanel sidebar = new JPanel(new BorderLayout()) {
            @Override
            public Color getBackground() {
                return UiTheme.sidebarBackground();
            }

            @Override
            public void updateUI() {
                super.updateUI();
                setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 0, 1, UiTheme.borderColor()),
                        BorderFactory.createEmptyBorder(14, 10, 12, 10)
                ));
            }
        };
        sidebar.setOpaque(true);
        sidebar.setPreferredSize(new Dimension(178, 0));
        sidebar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 0, 1, UiTheme.borderColor()),
                BorderFactory.createEmptyBorder(14, 10, 12, 10)
        ));

        JPanel navList = new JPanel();
        navList.setOpaque(false);
        navList.setLayout(new BoxLayout(navList, BoxLayout.Y_AXIS));
        ButtonGroup navGroup = new ButtonGroup();
        navGroup.add(navTokenBtn);
        navGroup.add(navBatchBtn);
        navGroup.add(navDbBtn);
        navGroup.add(navEnvBtn);

        navList.add(navTokenBtn);
        navList.add(Box.createVerticalStrut(6));
        navList.add(navBatchBtn);
        navList.add(Box.createVerticalStrut(6));
        navList.add(navDbBtn);
        navList.add(Box.createVerticalStrut(6));
        navList.add(navEnvBtn);

        navTokenBtn.addActionListener(e -> switchToCard(CARD_TOKEN));
        navBatchBtn.addActionListener(e -> switchToCard(CARD_BATCH));
        navDbBtn.addActionListener(e -> switchToCard(CARD_DB));
        navEnvBtn.addActionListener(e -> switchToCard(CARD_ENV));

        JLabel footerTip = new JLabel("<html><span style='font-size:10px'>跨平台桌面版 · JDK 8+<br/>数据与备份全部本地存储</span></html>") {
            @Override
            public Color getForeground() {
                return UiTheme.mutedTextColor();
            }
        };
        footerTip.setBorder(BorderFactory.createEmptyBorder(8, 8, 2, 4));

        sidebar.add(navList, BorderLayout.NORTH);
        sidebar.add(footerTip, BorderLayout.SOUTH);

        // --- Workspace Panels ---
        DatasourceConfig initialDs = resolveDefaultDatasource();
        tokenQueryPanel = new TokenQueryPanel(
                queryService,
                this::getSelectedDatasource,
                this::setStatusText,
                this::openBatchReplaceWithApps
        );
        batchModelReplacePanel = new BatchModelReplacePanel(
                initialDs,
                config,
                configService,
                Collections.<String>emptySet(),
                this::reloadConfigQuietly,
                this::setStatusText
        );
        databaseExplorerPanel = new DatabaseExplorerPanel(initialDs, this::setStatusText);
        datasourceManagerPanel = new DatasourceManagerPanel(
                config,
                configService,
                queryService,
                this::onConfigUpdatedFromManager,
                this::setStatusText
        );

        workspacePanel.setOpaque(true);
        workspacePanel.setBorder(BorderFactory.createEmptyBorder(12, 14, 10, 14));
        workspacePanel.add(tokenQueryPanel, CARD_TOKEN);
        workspacePanel.add(batchModelReplacePanel, CARD_BATCH);
        workspacePanel.add(databaseExplorerPanel, CARD_DB);
        workspacePanel.add(datasourceManagerPanel, CARD_ENV);

        // --- Status Bar ---
        JPanel statusBar = new JPanel(new BorderLayout(12, 0)) {
            @Override
            public Color getBackground() {
                return UiTheme.cardBackground();
            }

            @Override
            public void updateUI() {
                super.updateUI();
                setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(1, 0, 0, 0, UiTheme.borderColor()),
                        BorderFactory.createEmptyBorder(5, 14, 6, 14)
                ));
            }
        };
        statusBar.setOpaque(true);
        statusBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UiTheme.borderColor()),
                BorderFactory.createEmptyBorder(5, 14, 6, 14)
        ));
        statusLabel.setFont(UiTheme.smallFont());
        envHintLabel.setFont(UiTheme.smallFont());
        envHintLabel.setForeground(UiTheme.mutedTextColor());
        statusBar.add(statusLabel, BorderLayout.WEST);
        statusBar.add(envHintLabel, BorderLayout.EAST);

        setLayout(new BorderLayout());
        add(headerBar, BorderLayout.NORTH);
        add(sidebar, BorderLayout.WEST);
        add(workspacePanel, BorderLayout.CENTER);
        add(statusBar, BorderLayout.SOUTH);

        setStatusText("已加载配置：" + configService.getConfigFile());
    }

    private JToggleButton createNavButton(String text, UiIcons.Kind iconKind) {
        JToggleButton btn = new JToggleButton(text, UiIcons.of(iconKind, 16));
        btn.setHorizontalAlignment(SwingConstants.LEFT);
        btn.setIconTextGap(10);
        btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        btn.setPreferredSize(new Dimension(156, 38));
        btn.setFocusPainted(false);
        btn.putClientProperty(FlatClientProperties.STYLE,
                "arc: 8; borderWidth: 0; margin: 6,12,6,12; "
                        + "background: null; "
                        + "selectedBackground: #2563EB; selectedForeground: #FFFFFF; "
                        + "hoverBackground: rgba(37, 99, 235, 0.10)");
        return btn;
    }

    private void switchToCard(String card) {
        activeCard = card;
        cardLayout.show(workspacePanel, card);
        navTokenBtn.setSelected(CARD_TOKEN.equals(card));
        navBatchBtn.setSelected(CARD_BATCH.equals(card));
        navDbBtn.setSelected(CARD_DB.equals(card));
        navEnvBtn.setSelected(CARD_ENV.equals(card));

        if (CARD_BATCH.equals(card)) {
            batchModelReplacePanel.ensureLoaded();
        } else if (CARD_DB.equals(card)) {
            databaseExplorerPanel.ensureLoaded();
        }
    }

    private void openBatchReplaceWithApps(Set<String> appIds) {
        switchToCard(CARD_BATCH);
        batchModelReplacePanel.applyPreselectedApps(appIds);
    }

    private void toggleTheme() {
        String nextTheme = UiTheme.isDarkMode() ? "light" : "dark";
        config.setTheme(nextTheme);
        UiTheme.setup(nextTheme);
        updateThemeButtonAppearance();
        databaseExplorerPanel.refreshEditorThemes();
        try {
            configService.save(config);
        } catch (IOException ignored) {
            // Do not interrupt theme switch.
        }
        repaint();
    }

    private void updateThemeButtonAppearance() {
        if (UiTheme.isDarkMode()) {
            themeToggleButton.setText("浅色");
            themeToggleButton.setIcon(UiIcons.of(UiIcons.Kind.SUN, 15));
            themeToggleButton.setToolTipText("切换为浅色主题");
        } else {
            themeToggleButton.setText("深色");
            themeToggleButton.setIcon(UiIcons.of(UiIcons.Kind.MOON, 15));
            themeToggleButton.setToolTipText("切换为深色主题");
        }
    }

    private void onConfigUpdatedFromManager() {
        DatasourceConfig current = getSelectedDatasource();
        String prevId = current == null ? null : current.getId();
        refreshDatasourceComboBox(prevId);
        onDatasourceChanged();
    }

    private void reloadConfigQuietly() {
        try {
            DatasourceConfig current = getSelectedDatasource();
            String prevId = current == null ? null : current.getId();
            config = configService.load();
            datasourceManagerPanel.setConfig(config);
            refreshDatasourceComboBox(prevId);
        } catch (IOException ignored) {
            // Ignore reload failures after background credential saves.
        }
    }

    private void refreshDatasourceComboBox(String preferredId) {
        suppressingComboEvent = true;
        try {
            DefaultComboBoxModel<DatasourceConfig> model = new DefaultComboBoxModel<DatasourceConfig>();
            if (config != null && config.getDatasources() != null) {
                for (DatasourceConfig ds : config.getDatasources()) {
                    model.addElement(ds);
                }
            }
            datasourceComboBox.setModel(model);
            String targetId = preferredId != null ? preferredId : (config == null ? null : config.getDefaultDatasourceId());
            if (targetId != null) {
                for (int i = 0; i < datasourceComboBox.getItemCount(); i++) {
                    if (targetId.equals(datasourceComboBox.getItemAt(i).getId())) {
                        datasourceComboBox.setSelectedIndex(i);
                        break;
                    }
                }
            }
            updateEnvHint();
        } finally {
            suppressingComboEvent = false;
        }
    }

    private void onDatasourceChanged() {
        DatasourceConfig selected = getSelectedDatasource();
        connIndicatorLabel.setText("未检测");
        connIndicatorLabel.setIcon(UiIcons.statusDot(UiTheme.mutedTextColor(), 10));
        updateEnvHint();

        batchModelReplacePanel.setDatasource(selected, config);
        databaseExplorerPanel.setDatasource(selected, CARD_DB.equals(activeCard));
        if (CARD_BATCH.equals(activeCard)) {
            batchModelReplacePanel.ensureLoaded();
        }
        if (selected != null) {
            setStatusText("已切换 Dify 环境：" + selected.getName());
        }
    }

    private void updateEnvHint() {
        DatasourceConfig ds = getSelectedDatasource();
        if (ds == null) {
            envHintLabel.setText("");
            return;
        }
        String frontend = ds.getDifyFrontendUrl() == null || ds.getDifyFrontendUrl().isEmpty() ? "未配前端地址" : ds.getDifyFrontendUrl();
        envHintLabel.setText("PG: " + ds.getHost() + ":" + ds.getPort() + "/" + ds.getDatabase() + "   |   Console: " + frontend);
    }

    private void testCurrentConnection() {
        final DatasourceConfig ds = getSelectedDatasource();
        if (ds == null) {
            JOptionPane.showMessageDialog(this, "请先选择 Dify 环境", "提示", JOptionPane.WARNING_MESSAGE);
            return;
        }
        testConnButton.setEnabled(false);
        connIndicatorLabel.setText("检测中...");
        connIndicatorLabel.setIcon(UiIcons.statusDot(UiTheme.warningColor(), 10));
        setStatusText("正在测试连接：" + ds.getName() + "...");

        new SwingWorker<Void, Void>() {
            private Exception failure;

            @Override
            protected Void doInBackground() {
                try {
                    queryService.testConnection(ds);
                } catch (SQLException e) {
                    failure = e;
                }
                return null;
            }

            @Override
            protected void done() {
                testConnButton.setEnabled(true);
                if (failure == null) {
                    connIndicatorLabel.setText("已连接");
                    connIndicatorLabel.setIcon(UiIcons.statusDot(UiTheme.successColor(), 10));
                    setStatusText("数据库连接正常：" + ds.getName());
                    JOptionPane.showMessageDialog(MainFrame.this, "连接成功：" + ds.getName(), "测试连接", JOptionPane.INFORMATION_MESSAGE);
                } else {
                    connIndicatorLabel.setText("连接失败");
                    connIndicatorLabel.setIcon(UiIcons.statusDot(UiTheme.dangerColor(), 10));
                    setStatusText("连接失败：" + failure.getMessage());
                    JOptionPane.showMessageDialog(MainFrame.this, failure.getMessage(), "连接失败", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private DatasourceConfig resolveDefaultDatasource() {
        if (config == null || config.getDatasources() == null || config.getDatasources().isEmpty()) {
            return null;
        }
        String defId = config.getDefaultDatasourceId();
        for (DatasourceConfig ds : config.getDatasources()) {
            if (ds.getId().equals(defId)) return ds;
        }
        return config.getDatasources().get(0);
    }

    private DatasourceConfig getSelectedDatasource() {
        Object item = datasourceComboBox.getSelectedItem();
        return item instanceof DatasourceConfig ? (DatasourceConfig) item : null;
    }

    private void setStatusText(String text) {
        statusLabel.setText(text == null ? "" : text);
    }

    private DatasourceConfig prototypeDatasource() {
        DatasourceConfig ds = new DatasourceConfig();
        ds.setName("公司170dify pg库       ");
        return ds;
    }

    private Dimension calculateDefaultWindowSize() {
        Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
        int width = Math.min(1600, Math.max(1280, (int) (screen.width * 0.86)));
        int height = Math.min(960, Math.max(820, (int) (screen.height * 0.86)));
        return new Dimension(Math.min(width, screen.width - 70), Math.min(height, screen.height - 70));
    }
}

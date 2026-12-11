package com.company.difytokenquery.ui;

import com.company.difytokenquery.config.AppConfig;
import com.company.difytokenquery.config.ConfigService;
import com.company.difytokenquery.db.DatasourceConfig;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.Toolkit;
import java.util.Set;

/** Standalone window wrapper around BatchModelReplacePanel. */
public class BatchModelReplaceFrame extends JFrame {
    public BatchModelReplaceFrame(Frame owner,
                                  DatasourceConfig datasource,
                                  AppConfig appConfig,
                                  ConfigService configService,
                                  Set<String> preselectedAppIds,
                                  Runnable onConfigSavedCallback) {
        super("批量替换应用模型 - " + (datasource == null ? "" : datasource.getName()));
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
        setSize(new Dimension(Math.min(1620, screen.width - 50), Math.min(960, screen.height - 50)));
        setMinimumSize(new Dimension(1180, 740));
        setLocationRelativeTo(owner);

        final JLabel statusLabel = new JLabel("就绪");
        statusLabel.setBorder(BorderFactory.createEmptyBorder(4, 10, 6, 10));
        BatchModelReplacePanel panel = new BatchModelReplacePanel(
                datasource, appConfig, configService, preselectedAppIds, onConfigSavedCallback, statusLabel::setText
        );
        panel.setBorder(BorderFactory.createEmptyBorder(8, 10, 4, 10));
        panel.ensureLoaded();

        JPanel root = new JPanel(new BorderLayout());
        root.add(panel, BorderLayout.CENTER);
        root.add(statusLabel, BorderLayout.SOUTH);
        setContentPane(root);
    }
}

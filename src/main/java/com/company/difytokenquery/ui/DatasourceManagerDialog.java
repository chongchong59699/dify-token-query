package com.company.difytokenquery.ui;

import com.company.difytokenquery.config.AppConfig;
import com.company.difytokenquery.config.ConfigService;
import com.company.difytokenquery.db.DifyQueryService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Frame;

/** Modal dialog wrapper around DatasourceManagerPanel for backward compatibility. */
public class DatasourceManagerDialog extends JDialog {
    private final DatasourceManagerPanel panel;

    public DatasourceManagerDialog(Frame owner, AppConfig config, ConfigService configService, DifyQueryService queryService) {
        super(owner, "管理 Dify 环境", true);
        this.panel = new DatasourceManagerPanel(config, configService, queryService, null, null);
        setLayout(new BorderLayout(8, 8));
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setBorder(BorderFactory.createEmptyBorder(10, 10, 4, 10));
        wrapper.add(panel, BorderLayout.CENTER);
        add(wrapper, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bottom.setBorder(BorderFactory.createEmptyBorder(0, 10, 10, 10));
        JButton closeBtn = new JButton("关闭");
        closeBtn.addActionListener(e -> dispose());
        bottom.add(closeBtn);
        add(bottom, BorderLayout.SOUTH);

        setSize(1080, 480);
        setLocationRelativeTo(owner);
    }

    public boolean isChanged() {
        return panel.isChanged();
    }
}

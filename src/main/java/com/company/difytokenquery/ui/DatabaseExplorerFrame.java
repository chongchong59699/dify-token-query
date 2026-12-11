package com.company.difytokenquery.ui;

import com.company.difytokenquery.db.DatasourceConfig;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.Toolkit;

/** Standalone window wrapper around DatabaseExplorerPanel. */
public class DatabaseExplorerFrame extends JFrame {
    public DatabaseExplorerFrame(Frame owner, DatasourceConfig datasource) {
        super("数据库浏览与 SQL 查询 - " + (datasource == null ? "" : datasource.getName()));
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(new Dimension(
                Math.min(1500, Toolkit.getDefaultToolkit().getScreenSize().width - 80),
                Math.min(930, Toolkit.getDefaultToolkit().getScreenSize().height - 80)
        ));
        setMinimumSize(new Dimension(1050, 700));
        setLocationRelativeTo(owner);

        final JLabel statusLabel = new JLabel("就绪");
        statusLabel.setBorder(BorderFactory.createEmptyBorder(4, 10, 6, 10));
        DatabaseExplorerPanel panel = new DatabaseExplorerPanel(datasource, statusLabel::setText);
        panel.setBorder(BorderFactory.createEmptyBorder(8, 10, 4, 10));
        panel.ensureLoaded();

        JPanel root = new JPanel(new BorderLayout());
        root.add(panel, BorderLayout.CENTER);
        root.add(statusLabel, BorderLayout.SOUTH);
        setContentPane(root);
    }
}

package com.company.difytokenquery;

import com.company.difytokenquery.config.ConfigService;
import com.company.difytokenquery.db.DifyQueryService;
import com.company.difytokenquery.ui.MainFrame;

import javax.swing.SwingUtilities;

public class App {
    static {
        // Must be set before any AWT/Swing classes initialize for crisp ClearType text on Windows JDK 8+.
        if (System.getProperty("awt.useSystemAAFontSettings") == null) {
            System.setProperty("awt.useSystemAAFontSettings", "lcd");
        }
        if (System.getProperty("swing.aatext") == null) {
            System.setProperty("swing.aatext", "true");
        }
        if (System.getProperty("sun.java2d.d3d") == null) {
            System.setProperty("sun.java2d.d3d", "false");
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                MainFrame frame = new MainFrame(new ConfigService(), new DifyQueryService());
                frame.setVisible(true);
            }
        });
    }
}

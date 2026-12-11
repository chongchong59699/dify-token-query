package com.company.difytokenquery.ui;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.Style;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;
import org.fife.ui.rsyntaxtextarea.SyntaxScheme;
import org.fife.ui.rsyntaxtextarea.Theme;
import org.fife.ui.rtextarea.RTextScrollPane;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.datatransfer.StringSelection;
import java.io.InputStream;

/** Modal preview dialog for inspecting long cell values or formatted JSON payloads. */
public class JsonViewerDialog extends JDialog {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    public JsonViewerDialog(Window owner, String title, String content) {
        super(owner, title, ModalityType.APPLICATION_MODAL);
        initComponents(content == null ? "" : content);
        setSize(new Dimension(780, 560));
        setMinimumSize(new Dimension(520, 360));
        setLocationRelativeTo(owner);
    }

    private void initComponents(String rawContent) {
        String display = rawContent;
        boolean isJson = false;
        String trimmed = rawContent.trim();
        if ((trimmed.startsWith("{") && trimmed.endsWith("}")) || (trimmed.startsWith("[") && trimmed.endsWith("]"))) {
            try {
                JsonNode node = MAPPER.readTree(trimmed);
                display = MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(node);
                isJson = true;
            } catch (Exception ignored) {
                // Fall back to plain text display.
            }
        }

        final RSyntaxTextArea editor = new RSyntaxTextArea(display);
        editor.setEditable(false);
        editor.setCodeFoldingEnabled(isJson);
        editor.setSyntaxEditingStyle(isJson ? SyntaxConstants.SYNTAX_STYLE_JSON : SyntaxConstants.SYNTAX_STYLE_NONE);
        editor.setFont(UiTheme.getMonoFont(13));
        editor.setLineWrap(!isJson);
        editor.setWrapStyleWord(!isJson);
        editor.setCaretPosition(0);
        applyEditorTheme(editor);

        RTextScrollPane scrollPane = new RTextScrollPane(editor);
        scrollPane.setLineNumbersEnabled(true);
        scrollPane.setFoldIndicatorEnabled(isJson);

        JLabel infoLabel = new JLabel(isJson ? "已自动格式化为 JSON（共 " + display.length() + " 字符）" : "纯文本内容（共 " + display.length() + " 字符）");
        infoLabel.setForeground(UiTheme.mutedTextColor());

        JButton copyPrettyButton = new JButton(isJson ? "复制格式化内容" : "复制全部");
        UiTheme.stylePrimaryButton(copyPrettyButton);
        final String copyTarget = display;
        copyPrettyButton.addActionListener(e -> {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(copyTarget), null);
            infoLabel.setText("已复制到剪贴板");
        });

        JButton closeButton = new JButton("关闭");
        closeButton.addActionListener(e -> dispose());

        JPanel rightBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightBtns.setOpaque(false);
        if (isJson) {
            JButton copyRawButton = new JButton("复制原始压缩文本");
            copyRawButton.addActionListener(e -> {
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(rawContent), null);
                infoLabel.setText("已复制原始文本到剪贴板");
            });
            rightBtns.add(copyRawButton);
        }
        rightBtns.add(copyPrettyButton);
        rightBtns.add(closeButton);

        JPanel bottom = new JPanel(new BorderLayout(8, 0));
        bottom.setBorder(BorderFactory.createEmptyBorder(8, 12, 10, 12));
        bottom.add(infoLabel, BorderLayout.WEST);
        bottom.add(rightBtns, BorderLayout.EAST);

        JPanel root = new JPanel(new BorderLayout(0, 0));
        root.setBorder(BorderFactory.createEmptyBorder(10, 12, 0, 12));
        root.add(scrollPane, BorderLayout.CENTER);

        setLayout(new BorderLayout());
        add(root, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
    }

    public static void applyEditorTheme(RSyntaxTextArea editor) {
        String resource = UiTheme.isDarkMode()
                ? "/org/fife/ui/rsyntaxtextarea/themes/dark.xml"
                : "/org/fife/ui/rsyntaxtextarea/themes/idea.xml";
        try (InputStream in = JsonViewerDialog.class.getResourceAsStream(resource)) {
            if (in != null) {
                Theme theme = Theme.load(in);
                theme.apply(editor);
            }
        } catch (Exception ignored) {
            // Default theme is fine.
        }
        java.awt.Font cjkMono = UiTheme.getMonoFont(13);
        editor.setFont(cjkMono);
        SyntaxScheme scheme = editor.getSyntaxScheme();
        if (scheme != null) {
            for (int i = 0; i < scheme.getStyleCount(); i++) {
                Style style = scheme.getStyle(i);
                if (style != null && style.font != null) {
                    style.font = cjkMono.deriveFont(style.font.getStyle(), 13f);
                }
            }
        }
        editor.revalidate();
    }
}

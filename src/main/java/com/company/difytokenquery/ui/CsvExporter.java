package com.company.difytokenquery.ui;

import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.TableModel;
import java.awt.Component;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Exports Swing JTable contents to UTF-8 (with BOM for Excel compatibility) CSV files. */
public final class CsvExporter {
    public interface CellValueExtractor {
        String getValue(int modelRow, int modelCol);
    }

    private CsvExporter() {
    }

    public static void exportTable(Component parent, JTable table, String defaultFileName, CellValueExtractor extractor) {
        if (table.getRowCount() == 0) {
            JOptionPane.showMessageDialog(parent, "当前表格没有可导出的数据", "导出 CSV", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("导出为 CSV");
        chooser.setFileFilter(new FileNameExtensionFilter("CSV 文件 (*.csv)", "csv"));
        chooser.setSelectedFile(new File(defaultFileName.endsWith(".csv") ? defaultFileName : defaultFileName + ".csv"));
        if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path target = chooser.getSelectedFile().toPath();
        if (!target.getFileName().toString().toLowerCase().endsWith(".csv")) {
            target = target.resolveSibling(target.getFileName().toString() + ".csv");
        }
        try {
            writeCsv(target, table, extractor);
            JOptionPane.showMessageDialog(parent, "已成功导出 " + table.getRowCount() + " 行到：\n" + target.toAbsolutePath(),
                    "导出 CSV", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(parent, "导出 CSV 失败：" + e.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
        }
    }

    public static void writeCsv(Path target, JTable table, CellValueExtractor extractor) throws IOException {
        TableModel model = table.getModel();
        StringBuilder sb = new StringBuilder();
        // UTF-8 BOM ensures Microsoft Excel renders Chinese characters cleanly.
        sb.append('\uFEFF');
        int colCount = model.getColumnCount();
        for (int c = 0; c < colCount; c++) {
            if (c > 0) sb.append(',');
            sb.append(escape(model.getColumnName(c)));
        }
        sb.append("\r\n");

        int rowCount = table.getRowCount();
        for (int viewRow = 0; viewRow < rowCount; viewRow++) {
            int modelRow = table.convertRowIndexToModel(viewRow);
            for (int c = 0; c < colCount; c++) {
                if (c > 0) sb.append(',');
                String val;
                if (extractor != null) {
                    val = extractor.getValue(modelRow, c);
                } else {
                    Object raw = model.getValueAt(modelRow, c);
                    val = raw == null ? "" : String.valueOf(raw);
                }
                sb.append(escape(val));
            }
            sb.append("\r\n");
        }
        Files.write(target, sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    public static String escape(String value) {
        if (value == null) return "";
        boolean needQuote = value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r");
        if (!needQuote) return value;
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}

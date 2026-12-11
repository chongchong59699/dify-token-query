package com.company.difytokenquery.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class SqlQueryService {
    public static final int MAX_PAGE_SIZE = 1000;

    public SqlQueryService() {
        try {
            Class.forName("org.postgresql.Driver");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("未找到 PostgreSQL JDBC 驱动", e);
        }
    }

    public SqlQueryResult executePage(String sql, DatasourceConfig datasource, int page, int pageSize) throws SQLException {
        return executePage(sql, datasource, page, pageSize, false);
    }

    public SqlQueryResult executePage(String sql, DatasourceConfig datasource, int page, int pageSize, boolean readOnly) throws SQLException {
        String normalized = normalizeSql(sql);
        if (normalized.isEmpty()) {
            throw new SQLException("SQL 不能为空");
        }
        int safePage = Math.max(0, page);
        int safeSize = Math.min(MAX_PAGE_SIZE, Math.max(1, pageSize));

        if (!isQuery(normalized)) {
            if (readOnly) {
                throw new SQLException("当前已开启「只读保护」，禁止执行写操作。如需执行请先关闭只读开关。");
            }
            try (Connection connection = openConnection(datasource);
                 Statement statement = connection.createStatement()) {
                return SqlQueryResult.update(statement.executeUpdate(normalized));
            }
        }

        if (!isWrappableQuery(normalized)) {
            try (Connection connection = openConnection(datasource);
                 Statement statement = connection.createStatement();
                 ResultSet rs = statement.executeQuery(normalized)) {
                return readResultSet(rs, safeSize);
            }
        }

        String pagedSql = "select * from (" + normalized + ") dify_helper_page limit ? offset ?";
        try (Connection connection = openConnection(datasource);
             PreparedStatement statement = connection.prepareStatement(pagedSql)) {
            statement.setInt(1, safeSize);
            statement.setLong(2, (long) safePage * safeSize);
            try (ResultSet rs = statement.executeQuery()) {
                return readResultSet(rs, safeSize);
            }
        }
    }

    public long count(String sql, DatasourceConfig datasource) throws SQLException {
        String normalized = normalizeSql(sql);
        if (!isWrappableQuery(normalized)) {
            return -1L;
        }
        String countSql = "select count(*) from (" + normalized + ") dify_helper_count";
        try (Connection connection = openConnection(datasource);
             PreparedStatement statement = connection.prepareStatement(countSql);
             ResultSet rs = statement.executeQuery()) {
            rs.next();
            return rs.getLong(1);
        }
    }

    public static String normalizeSql(String sql) {
        String result = sql == null ? "" : sql.trim();
        while (result.endsWith(";")) {
            result = result.substring(0, result.length() - 1).trim();
        }
        return result;
    }

    public static boolean isQuery(String sql) {
        String keyword = leadingKeyword(sql);
        return "select".equals(keyword)
                || "with".equals(keyword)
                || "values".equals(keyword)
                || "show".equals(keyword)
                || "explain".equals(keyword);
    }

    /** Only SELECT / WITH / VALUES can be safely wrapped in a subquery for LIMIT/OFFSET and COUNT(*). */
    public static boolean isWrappableQuery(String sql) {
        String keyword = leadingKeyword(sql);
        return "select".equals(keyword)
                || "with".equals(keyword)
                || "values".equals(keyword);
    }

    static String leadingKeyword(String sql) {
        String stripped = stripLeadingCommentsAndWhitespace(normalizeSql(sql));
        int end = 0;
        while (end < stripped.length() && Character.isLetter(stripped.charAt(end))) {
            end++;
        }
        return stripped.substring(0, end).toLowerCase(Locale.ROOT);
    }

    static String stripLeadingCommentsAndWhitespace(String sql) {
        if (sql == null || sql.isEmpty()) {
            return "";
        }
        int len = sql.length();
        int i = 0;
        while (i < len) {
            while (i < len && Character.isWhitespace(sql.charAt(i))) {
                i++;
            }
            if (i + 1 < len && sql.charAt(i) == '-' && sql.charAt(i + 1) == '-') {
                i += 2;
                while (i < len && sql.charAt(i) != '\n' && sql.charAt(i) != '\r') {
                    i++;
                }
            } else if (i + 1 < len && sql.charAt(i) == '/' && sql.charAt(i + 1) == '*') {
                int close = sql.indexOf("*/", i + 2);
                if (close < 0) {
                    return "";
                }
                i = close + 2;
            } else {
                break;
            }
        }
        return sql.substring(i);
    }

    private SqlQueryResult readResultSet(ResultSet rs, int maxRows) throws SQLException {
        List<String> columns = new ArrayList<String>();
        List<List<String>> rows = new ArrayList<List<String>>();
        ResultSetMetaData meta = rs.getMetaData();
        int colCount = meta.getColumnCount();
        for (int i = 1; i <= colCount; i++) {
            columns.add(meta.getColumnLabel(i));
        }
        int count = 0;
        while (rs.next() && count < maxRows) {
            List<String> row = new ArrayList<String>(colCount);
            for (int i = 1; i <= colCount; i++) {
                row.add(valueAsText(rs.getObject(i)));
            }
            rows.add(row);
            count++;
        }
        return SqlQueryResult.rows(columns, rows);
    }

    private Connection openConnection(DatasourceConfig datasource) throws SQLException {
        if (datasource == null || !datasource.isEnabled()) {
            throw new SQLException("未选择可用的数据源");
        }
        datasource.normalize();
        return DriverManager.getConnection(
                datasource.getEffectiveJdbcUrl(),
                datasource.getUsername(),
                datasource.getPassword()
        );
    }

    private String valueAsText(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof byte[]) {
            return "[binary " + ((byte[]) value).length + " bytes]";
        }
        return String.valueOf(value);
    }
}

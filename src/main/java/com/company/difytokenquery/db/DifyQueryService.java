package com.company.difytokenquery.db;

import com.company.difytokenquery.model.AppQueryResult;
import com.company.difytokenquery.parser.TokenParser;

import java.sql.Array;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DifyQueryService {
    private static final String BATCH_QUERY_SQL =
            "select t.token, a.id::text as id, a.name, a.mode " +
            "from api_tokens t " +
            "join apps a on a.id = t.app_id " +
            "where t.token = any(?)";

    private static final String REVERSE_SEARCH_SQL =
            "select coalesce(t.token, '') as token, a.id::text as id, a.name, a.mode " +
            "from apps a " +
            "left join api_tokens t on t.app_id = a.id " +
            "where a.name ilike ? or a.id::text ilike ? " +
            "order by a.updated_at desc nulls last, a.name asc " +
            "limit 200";

    private final TokenParser tokenParser = new TokenParser();

    public DifyQueryService() {
        loadDriver();
        DriverManager.setLoginTimeout(8);
    }

    public List<AppQueryResult> query(List<String> tokens, DatasourceConfig datasource) {
        List<AppQueryResult> results = new ArrayList<AppQueryResult>();
        if (tokens == null || tokens.isEmpty()) {
            return results;
        }

        String datasourceName = datasource == null ? "" : datasource.getName();
        if (datasource == null || !datasource.isEnabled()) {
            for (String token : tokens) {
                results.add(AppQueryResult.dbError(token, datasourceName, "未选择可用的数据源"));
            }
            return results;
        }

        List<String> validTokens = new ArrayList<String>();
        for (String token : tokens) {
            if (tokenParser.isValidToken(token)) {
                validTokens.add(token);
            }
        }

        Map<String, AppQueryResult> foundByToken = new HashMap<String, AppQueryResult>();
        String dbErrorMessage = null;
        if (!validTokens.isEmpty()) {
            try (Connection connection = openConnection(datasource);
                 PreparedStatement statement = connection.prepareStatement(BATCH_QUERY_SQL)) {
                Array tokenArray = connection.createArrayOf("text", validTokens.toArray(new String[0]));
                try {
                    statement.setArray(1, tokenArray);
                    try (ResultSet resultSet = statement.executeQuery()) {
                        while (resultSet.next()) {
                            String token = resultSet.getString("token");
                            String appId = resultSet.getString("id");
                            String appName = resultSet.getString("name");
                            String mode = resultSet.getString("mode");
                            String appUrl = DatasourceConfig.buildDifyAppUrl(datasource.getDifyFrontendUrl(), appId, mode);
                            foundByToken.put(token, AppQueryResult.success(
                                    token, appId, appName, mode, datasourceName, appUrl
                            ));
                        }
                    }
                } finally {
                    try {
                        tokenArray.free();
                    } catch (SQLException ignored) {
                        // Some JDBC drivers do not require or support free().
                    }
                }
            } catch (SQLException e) {
                dbErrorMessage = rootMessage(e);
            }
        }

        for (String token : tokens) {
            if (!tokenParser.isValidToken(token)) {
                results.add(AppQueryResult.invalidToken(token, datasourceName));
            } else if (dbErrorMessage != null) {
                results.add(AppQueryResult.dbError(token, datasourceName, dbErrorMessage));
            } else if (foundByToken.containsKey(token)) {
                results.add(foundByToken.get(token));
            } else {
                results.add(AppQueryResult.notFound(token, datasourceName));
            }
        }
        return results;
    }

    /** Reverse lookup: finds apps and their API tokens by app name or app_id keyword. */
    public List<AppQueryResult> searchByAppKeyword(String keyword, DatasourceConfig datasource) throws SQLException {
        List<AppQueryResult> results = new ArrayList<AppQueryResult>();
        if (datasource == null || !datasource.isEnabled()) {
            throw new SQLException("未选择可用的数据源");
        }
        String trimmed = keyword == null ? "" : keyword.trim();
        if (trimmed.isEmpty()) {
            return results;
        }
        String pattern = "%" + trimmed + "%";
        try (Connection connection = openConnection(datasource);
             PreparedStatement statement = connection.prepareStatement(REVERSE_SEARCH_SQL)) {
            statement.setString(1, pattern);
            statement.setString(2, pattern);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    String token = resultSet.getString("token");
                    String appId = resultSet.getString("id");
                    String appName = resultSet.getString("name");
                    String mode = resultSet.getString("mode");
                    String appUrl = DatasourceConfig.buildDifyAppUrl(datasource.getDifyFrontendUrl(), appId, mode);
                    results.add(AppQueryResult.success(
                            token == null ? "" : token,
                            appId,
                            appName,
                            mode,
                            datasource.getName(),
                            appUrl
                    ));
                }
            }
        }
        return results;
    }

    public void testConnection(DatasourceConfig datasource) throws SQLException {
        if (datasource == null) {
            throw new SQLException("未选择数据源");
        }
        try (Connection connection = openConnection(datasource)) {
            if (!connection.isValid(5)) {
                throw new SQLException("数据库连接不可用");
            }
        }
    }

    private Connection openConnection(DatasourceConfig datasource) throws SQLException {
        datasource.normalize();
        return DriverManager.getConnection(
                datasource.getEffectiveJdbcUrl(),
                datasource.getUsername(),
                datasource.getPassword()
        );
    }

    private void loadDriver() {
        try {
            Class.forName("org.postgresql.Driver");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("未找到 PostgreSQL JDBC 驱动", e);
        }
    }

    private String rootMessage(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null) {
            current = current.getCause();
        }
        String message = current.getMessage();
        return message == null || message.trim().isEmpty() ? current.getClass().getSimpleName() : message;
    }
}

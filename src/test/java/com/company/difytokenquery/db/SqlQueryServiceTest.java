package com.company.difytokenquery.db;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SqlQueryServiceTest {
    @Test
    public void normalizeSqlRemovesOnlyTrailingSemicolons() {
        assertEquals("select ';' from test", SqlQueryService.normalizeSql(" select ';' from test; "));
    }

    @Test
    public void queryDetectionSupportsCommonPostgresReadStatements() {
        assertTrue(SqlQueryService.isQuery("SELECT\n1"));
        assertTrue(SqlQueryService.isQuery("with x as (select 1) select * from x"));
        assertTrue(SqlQueryService.isQuery("values (1)"));
        assertTrue(SqlQueryService.isQuery("-- leading comment\nSELECT 1"));
        assertTrue(SqlQueryService.isQuery("/* block comment */ WITH t AS (SELECT 1) SELECT * FROM t"));
        assertTrue(SqlQueryService.isQuery("EXPLAIN SELECT 1"));
        assertTrue(SqlQueryService.isQuery("SHOW search_path"));
        assertFalse(SqlQueryService.isQuery("update test set value = 1"));
        assertFalse(SqlQueryService.isQuery("-- comment\nDELETE FROM apps"));

        assertTrue(SqlQueryService.isWrappableQuery("-- comment\nSELECT 1"));
        assertFalse(SqlQueryService.isWrappableQuery("EXPLAIN SELECT 1"));
        assertFalse(SqlQueryService.isWrappableQuery("SHOW search_path"));
    }

    @Test
    public void readOnlyModeShouldRejectWriteStatementsBeforeConnecting() {
        SqlQueryService service = new SqlQueryService();
        DatasourceConfig ds = new DatasourceConfig();
        ds.setEnabled(true);
        try {
            service.executePage("UPDATE apps SET name = 'x'", ds, 0, 100, true);
            org.junit.Assert.fail("Expected SQLException in read-only mode");
        } catch (java.sql.SQLException expected) {
            assertTrue(expected.getMessage().contains("只读保护"));
        }
    }
}

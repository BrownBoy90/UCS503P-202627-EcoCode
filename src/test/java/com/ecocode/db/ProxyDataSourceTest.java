package com.ecocode.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ecocode.db.proxy.ProxyDataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class ProxyDataSourceTest {

    private ProxyDataSource proxyDataSource;

    @BeforeEach
    void setUp() throws Exception {
        JdbcDataSource h2Ds = new JdbcDataSource();
        h2Ds.setURL("jdbc:h2:mem:test_proxy_db_" + System.currentTimeMillis() + ";DB_CLOSE_DELAY=-1");
        h2Ds.setUser("sa");
        h2Ds.setPassword("");

        proxyDataSource = new ProxyDataSource(h2Ds);

        try (Connection conn = proxyDataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE products (id INT PRIMARY KEY, name VARCHAR(50), price DECIMAL(10,2));");
        }
    }

    @AfterEach
    void tearDown() {
        DatabaseContext.closeCurrentScope();
    }

    @Test
    void testPreparedStatementExecutionCapture() throws Exception {
        try (DatabaseContext.Scope scope = DatabaseContext.openScope("InsertAndSelectScope")) {
            // INSERT via PreparedStatement
            try (Connection conn = proxyDataSource.getConnection();
                 PreparedStatement ps = conn.prepareStatement("INSERT INTO products VALUES (?, ?, ?)")) {
                ps.setInt(1, 1);
                ps.setString(2, "Keyboard");
                ps.setDouble(3, 49.99);
                int rows = ps.executeUpdate();
                assertEquals(1, rows);
            }

            // SELECT via PreparedStatement
            try (Connection conn = proxyDataSource.getConnection();
                 PreparedStatement ps = conn.prepareStatement("SELECT name FROM products WHERE id = ?")) {
                ps.setInt(1, 1);
                try (ResultSet rs = ps.executeQuery()) {
                    assertTrue(rs.next());
                    assertEquals("Keyboard", rs.getString("name"));
                }
            }

            List<QueryRecord> queries = scope.getScopeData().getQueries();
            assertEquals(2, queries.size());

            QueryRecord insertRecord = queries.get(0);
            assertEquals("INSERT INTO products VALUES (?, ?, ?)", insertRecord.getSql());
            assertEquals(QueryType.INSERT, insertRecord.getQueryType());
            assertTrue(insertRecord.isSuccess());
            assertTrue(insertRecord.getDurationNanos() > 0);

            QueryRecord selectRecord = queries.get(1);
            assertEquals("SELECT name FROM products WHERE id = ?", selectRecord.getSql());
            assertEquals(QueryType.SELECT, selectRecord.getQueryType());
            assertTrue(selectRecord.isSuccess());
        }
    }

    @Test
    void testStatementExecutionCapture() throws Exception {
        try (DatabaseContext.Scope scope = DatabaseContext.openScope("StatementScope")) {
            try (Connection conn = proxyDataSource.getConnection();
                 Statement stmt = conn.createStatement()) {
                stmt.executeUpdate("INSERT INTO products VALUES (2, 'Mouse', 25.00)");
                try (ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM products")) {
                    assertTrue(rs.next());
                    assertEquals(1, rs.getInt(1));
                }
            }

            List<QueryRecord> queries = scope.getScopeData().getQueries();
            assertEquals(2, queries.size());
            assertEquals(QueryType.INSERT, queries.get(0).getQueryType());
            assertEquals(QueryType.SELECT, queries.get(1).getQueryType());
        }
    }

    @Test
    void testFailedQueryCapture() {
        try (DatabaseContext.Scope scope = DatabaseContext.openScope("FailingQueryScope")) {
            assertThrows(SQLException.class, () -> {
                try (Connection conn = proxyDataSource.getConnection();
                     Statement stmt = conn.createStatement()) {
                    stmt.execute("SELECT * FROM non_existing_table_xyz");
                }
            });

            List<QueryRecord> queries = scope.getScopeData().getQueries();
            assertEquals(1, queries.size());
            QueryRecord failedRecord = queries.get(0);
            assertFalse(failedRecord.isSuccess());
            assertNotNull(failedRecord.getFailureMessage());
            assertTrue(failedRecord.getFailureMessage().contains("Table \"NON_EXISTING_TABLE_XYZ\" not found"));
        }
    }

    @Test
    void testProxyDataSourceWrapperMethods() throws Exception {
        assertNotNull(proxyDataSource.getDelegate());
        assertTrue(proxyDataSource.isWrapperFor(ProxyDataSource.class));
        assertEquals(proxyDataSource, proxyDataSource.unwrap(ProxyDataSource.class));
    }
}

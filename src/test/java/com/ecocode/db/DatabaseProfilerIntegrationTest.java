package com.ecocode.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ecocode.benchmark.BenchmarkWorkload;
import com.ecocode.db.proxy.ProxyDataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class DatabaseProfilerIntegrationTest {

    private ProxyDataSource proxyDataSource;

    @BeforeEach
    void setUp() throws Exception {
        JdbcDataSource h2Ds = new JdbcDataSource();
        h2Ds.setURL("jdbc:h2:mem:integration_test_db_" + System.currentTimeMillis() + ";DB_CLOSE_DELAY=-1");
        h2Ds.setUser("sa");
        h2Ds.setPassword("");

        proxyDataSource = new ProxyDataSource(h2Ds);

        try (Connection conn = proxyDataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE authors (id INT PRIMARY KEY, name VARCHAR(50));");
            stmt.execute("CREATE TABLE books (id INT PRIMARY KEY, author_id INT, title VARCHAR(100));");

            stmt.execute("INSERT INTO authors VALUES (1, 'Author 1');");
            stmt.execute("INSERT INTO authors VALUES (2, 'Author 2');");
            stmt.execute("INSERT INTO authors VALUES (3, 'Author 3');");
            stmt.execute("INSERT INTO authors VALUES (4, 'Author 4');");

            stmt.execute("INSERT INTO books VALUES (101, 1, 'Book 1A');");
            stmt.execute("INSERT INTO books VALUES (102, 1, 'Book 1B');");
            stmt.execute("INSERT INTO books VALUES (103, 2, 'Book 2A');");
            stmt.execute("INSERT INTO books VALUES (104, 3, 'Book 3A');");
            stmt.execute("INSERT INTO books VALUES (105, 4, 'Book 4A');");
        }
    }

    @Test
    void testEndToEndNPlusOneAndSlowQueryAnalysis() {
        // Target Workload exhibiting N+1 query behavior + 1 slow query
        BenchmarkWorkload workload = () -> {
            // 1. Initial query: Find all author IDs (1 query)
            List<Integer> authorIds = new ArrayList<>();
            try (Connection conn = proxyDataSource.getConnection();
                 PreparedStatement ps = conn.prepareStatement("SELECT id FROM authors");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    authorIds.add(rs.getInt("id"));
                }
            }

            // 2. Child queries: Query books for each author one-by-one (4 queries matching normalized pattern)
            for (Integer authorId : authorIds) {
                try (Connection conn = proxyDataSource.getConnection();
                     PreparedStatement ps = conn.prepareStatement("SELECT * FROM books WHERE author_id = ?")) {
                    ps.setInt(1, authorId);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            rs.getString("title");
                        }
                    }
                }
            }

            // 3. Deliberately slow query (simulated with sleep/heavy analytical query)
            try (Connection conn = proxyDataSource.getConnection();
                 PreparedStatement ps = conn.prepareStatement("SELECT b.title, a.name FROM books b JOIN authors a ON b.author_id = a.id")) {
                Thread.sleep(15);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        rs.getString("name");
                    }
                }
            }

            return true;
        };

        DatabaseConfig config = new DatabaseConfig(
                workload,
                "Author Books Workload",
                1000L, // 1000 ms threshold for high threshold test
                3,     // 3 repetitions for N+1 detection
                true,
                1
        );

        DatabaseProfiler profiler = new DatabaseProfiler();
        DatabaseAnalysisResult result = profiler.profile(config);

        assertNotNull(result);
        assertTrue(result.isWorkloadSuccess());
        assertEquals("Author Books Workload", result.getWorkloadName());
        assertEquals(1, result.getRequestCount());
        assertEquals(6, result.getTotalQueries(), "Expected 1 initial + 4 child + 1 join query = 6 total");
        assertEquals(6.0, result.getQueriesPerRequest(), 0.001);

        // N+1 Detection verification
        assertEquals(1, result.getNPlusOneFindings().size());
        NPlusOneFinding n1 = result.getNPlusOneFindings().get(0);
        assertEquals("SELECT * FROM books WHERE author_id = ?", n1.getNormalizedSql());
        assertEquals(4, n1.getExecutionCount());

        // Slow Query Verification: with a high threshold (e.g. 1000 ms), fast in-memory queries are not slow
        assertTrue(result.getSlowQueries().isEmpty(), "Fast in-memory queries should not exceed 1000ms threshold");

        // Verify with 0ms threshold: all real executed queries are captured
        DatabaseConfig zeroThresholdConfig = new DatabaseConfig(workload, "Zero Threshold", 0L, 3, true, 1);
        DatabaseAnalysisResult zeroResult = profiler.profile(zeroThresholdConfig);
        assertEquals(6, zeroResult.getSlowQueries().size(), "With 0ms threshold, all executed queries are flagged");

        // Report formatting verification
        String report = result.toReport();
        assertNotNull(report);
        assertTrue(report.contains("Author Books Workload"));
        assertTrue(report.contains("Total Queries      : 6"));
        assertTrue(report.contains("[POTENTIAL N+1]"));
    }
}

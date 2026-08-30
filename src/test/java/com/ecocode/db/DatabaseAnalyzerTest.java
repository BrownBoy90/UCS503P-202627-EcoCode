package com.ecocode.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class DatabaseAnalyzerTest {

    private DatabaseAnalyzer analyzer;

    @BeforeEach
    void setUp() {
        analyzer = new DatabaseAnalyzer();
    }

    @Test
    void testQueryRecordConstructionAndDuration() {
        QueryRecord record = new QueryRecord(
                "SELECT * FROM users WHERE id = 10",
                "SELECT * FROM users WHERE id = ?",
                QueryType.SELECT,
                25_000_000L, // 25 ms
                System.currentTimeMillis(),
                true,
                null,
                "com.example.UserService",
                "getUser",
                45,
                "UserRepository.findById"
        );

        assertEquals("SELECT * FROM users WHERE id = 10", record.getSql());
        assertEquals("SELECT * FROM users WHERE id = ?", record.getNormalizedSql());
        assertEquals(QueryType.SELECT, record.getQueryType());
        assertEquals(25_000_000L, record.getDurationNanos());
        assertEquals(25L, record.getDurationMillis());
        assertTrue(record.isSuccess());
        assertEquals("com.example.UserService", record.getCallerClass());
        assertEquals("getUser", record.getCallerMethod());
        assertEquals(45, record.getCallerLineNumber());
        assertEquals("UserRepository.findById", record.getRepositoryIdentity());
    }

    @Test
    void testSlowQueryDetectionWithThreshold() {
        DatabaseContext.RequestScopeData scope = new DatabaseContext.RequestScopeData("Request-1");

        // Fast query (10 ms)
        scope.addQuery(new QueryRecord("SELECT * FROM a", "SELECT * FROM a", QueryType.SELECT, 10_000_000L, 0, true, null, null, null, -1, null));
        // Slow query (150 ms)
        scope.addQuery(new QueryRecord("SELECT * FROM b", "SELECT * FROM b", QueryType.SELECT, 150_000_000L, 0, true, null, null, null, -1, null));
        // Moderate query (45 ms)
        scope.addQuery(new QueryRecord("SELECT * FROM c", "SELECT * FROM c", QueryType.SELECT, 45_000_000L, 0, true, null, null, null, -1, null));

        long threshold = 100L; // 100 ms threshold
        DatabaseAnalysisResult result = analyzer.analyze(
                "SlowQueryTest",
                true,
                210L,
                null,
                Collections.singletonList(scope),
                threshold,
                3
        );

        assertEquals(3, result.getTotalQueries());
        assertEquals(1, result.getSlowQueries().size());
        assertEquals("SELECT * FROM b", result.getSlowQueries().get(0).getSql());
        assertEquals(150L, result.getSlowQueries().get(0).getDurationMillis());
    }

    @Test
    void testPotentialNPlusOneDetection() {
        DatabaseContext.RequestScopeData scope = new DatabaseContext.RequestScopeData("NPlusOneScope");

        // 1 Initial parent query
        scope.addQuery(new QueryRecord("SELECT id FROM users", "SELECT id FROM users", QueryType.SELECT, 5_000_000L, 0, true, null, "OrderService", "getOrders", 20, "UserRepository.findAll"));

        // 4 Repeated child queries matching normalized pattern
        for (int i = 1; i <= 4; i++) {
            scope.addQuery(new QueryRecord(
                    "SELECT * FROM orders WHERE user_id = " + i,
                    "SELECT * FROM orders WHERE user_id = ?",
                    QueryType.SELECT,
                    2_000_000L,
                    0,
                    true,
                    null,
                    "OrderService",
                    "getOrders",
                    25,
                    "OrderRepository.findByUserId"
            ));
        }

        DatabaseAnalysisResult result = analyzer.analyze(
                "NPlusOneTest",
                true,
                50L,
                null,
                Collections.singletonList(scope),
                100L,
                3 // Threshold = 3
        );

        assertEquals(5, result.getTotalQueries());
        assertEquals(1, result.getNPlusOneFindings().size());

        NPlusOneFinding finding = result.getNPlusOneFindings().get(0);
        assertEquals("SELECT * FROM orders WHERE user_id = ?", finding.getNormalizedSql());
        assertEquals(4, finding.getExecutionCount());
        assertEquals("OrderService", finding.getCallerClass());
        assertEquals("getOrders", finding.getCallerMethod());
        assertEquals(3, finding.getSampleQueries().size()); // Capped at 3 sample queries
    }

    @Test
    void testNonNPlusOneQueriesNotFlagged() {
        DatabaseContext.RequestScopeData scope = new DatabaseContext.RequestScopeData("DistinctQueriesScope");

        // 3 completely distinct queries
        scope.addQuery(new QueryRecord("SELECT * FROM products", "SELECT * FROM products", QueryType.SELECT, 5_000_000L, 0, true, null, null, null, -1, null));
        scope.addQuery(new QueryRecord("SELECT * FROM categories", "SELECT * FROM categories", QueryType.SELECT, 5_000_000L, 0, true, null, null, null, -1, null));
        scope.addQuery(new QueryRecord("SELECT * FROM inventory", "SELECT * FROM inventory", QueryType.SELECT, 5_000_000L, 0, true, null, null, null, -1, null));

        DatabaseAnalysisResult result = analyzer.analyze(
                "DistinctQueriesTest",
                true,
                20L,
                null,
                Collections.singletonList(scope),
                100L,
                3
        );

        assertEquals(3, result.getTotalQueries());
        assertTrue(result.getNPlusOneFindings().isEmpty(), "Distinct queries must not be flagged as N+1");
    }

    @Test
    void testQueriesPerRequestCalculation() {
        List<DatabaseContext.RequestScopeData> scopes = new ArrayList<>();

        DatabaseContext.RequestScopeData scope1 = new DatabaseContext.RequestScopeData("Req-1");
        scope1.addQuery(new QueryRecord("SELECT 1", "SELECT ?", QueryType.SELECT, 1_000_000L, 0, true, null, null, null, -1, null));
        scope1.addQuery(new QueryRecord("SELECT 2", "SELECT ?", QueryType.SELECT, 1_000_000L, 0, true, null, null, null, -1, null));
        scopes.add(scope1);

        DatabaseContext.RequestScopeData scope2 = new DatabaseContext.RequestScopeData("Req-2");
        scope2.addQuery(new QueryRecord("SELECT 3", "SELECT ?", QueryType.SELECT, 1_000_000L, 0, true, null, null, null, -1, null));
        scopes.add(scope2);

        DatabaseAnalysisResult result = analyzer.analyze(
                "MultiRequestTest",
                true,
                10L,
                null,
                scopes,
                100L,
                3
        );

        assertEquals(2, result.getRequestCount());
        assertEquals(3, result.getTotalQueries());
        assertEquals(1.5, result.getQueriesPerRequest(), 0.001);
    }

    @Test
    void testZeroQueriesAndEmptyWorkload() {
        DatabaseAnalysisResult result = analyzer.analyze(
                "EmptyWorkload",
                true,
                5L,
                null,
                Collections.emptyList(),
                50L,
                3
        );

        assertEquals(0, result.getRequestCount());
        assertEquals(0, result.getTotalQueries());
        assertEquals(0.0, result.getQueriesPerRequest());
        assertEquals(0L, result.getTotalDbDurationMillis());
        assertEquals(0.0, result.getAverageQueryDurationMillis());
        assertTrue(result.getSlowQueries().isEmpty());
        assertTrue(result.getNPlusOneFindings().isEmpty());
        assertTrue(result.getQueriesByType().isEmpty());
        assertNotNull(result.toReport());
    }

    @Test
    void testQueryFailureHandling() {
        DatabaseContext.RequestScopeData scope = new DatabaseContext.RequestScopeData("FailingScope");
        scope.addQuery(new QueryRecord(
                "SELECT * FROM non_existent_table",
                "SELECT * FROM non_existent_table",
                QueryType.SELECT,
                2_000_000L,
                0,
                false,
                "SQLException: Table not found",
                "TestClass",
                "testMethod",
                10,
                null
        ));

        DatabaseAnalysisResult result = analyzer.analyze(
                "FailureTest",
                false,
                15L,
                "Query execution threw SQLException",
                Collections.singletonList(scope),
                50L,
                3
        );

        assertFalse(result.isWorkloadSuccess());
        assertEquals("Query execution threw SQLException", result.getFailureMessage());
        assertEquals(1, result.getTotalQueries());
        assertFalse(result.getAllQueries().get(0).isSuccess());
        assertEquals("SQLException: Table not found", result.getAllQueries().get(0).getFailureMessage());
    }

    @Test
    void testRepositoryCallsAndEntityFetchesSeparation() {
        DatabaseContext.RequestScopeData scope = new DatabaseContext.RequestScopeData("RepoScope");

        // 1 Repository call triggering 3 SQL queries
        scope.addRepositoryCall(new RepositoryCallRecord("UserRepository", "findAllWithOrders", 3, 35L, true));
        scope.addEntityFetch(new EntityFetchRecord("User", 5, "BATCH", "UserRepository"));

        scope.addQuery(new QueryRecord("SELECT * FROM users", "SELECT * FROM users", QueryType.SELECT, 10_000_000L, 0, true, null, null, null, -1, null));
        scope.addQuery(new QueryRecord("SELECT * FROM orders WHERE user_id = 1", "SELECT * FROM orders WHERE user_id = ?", QueryType.SELECT, 10_000_000L, 0, true, null, null, null, -1, null));
        scope.addQuery(new QueryRecord("SELECT * FROM orders WHERE user_id = 2", "SELECT * FROM orders WHERE user_id = ?", QueryType.SELECT, 10_000_000L, 0, true, null, null, null, -1, null));

        DatabaseAnalysisResult result = analyzer.analyze(
                "RepoCallTest",
                true,
                40L,
                null,
                Collections.singletonList(scope),
                100L,
                3
        );

        // Verify distinct counts
        assertEquals(1, result.getRepositoryCalls().size(), "Repository calls must be tracked separately from DB queries");
        assertEquals(3, result.getTotalQueries(), "Total queries should count actual SQL statements executed");
        assertEquals(1, result.getEntityFetches().size());
        assertEquals("User", result.getEntityFetches().get(0).getEntityClass());
    }

    @Test
    void testResultImmutability() {
        DatabaseContext.RequestScopeData scope = new DatabaseContext.RequestScopeData("ImmutabilityScope");
        scope.addQuery(new QueryRecord("SELECT 1", "SELECT ?", QueryType.SELECT, 1_000_000L, 0, true, null, null, null, -1, null));

        DatabaseAnalysisResult result = analyzer.analyze(
                "ImmutabilityTest",
                true,
                10L,
                null,
                Collections.singletonList(scope),
                50L,
                3
        );

        assertThrows(UnsupportedOperationException.class, () -> result.getAllQueries().add(null));
        assertThrows(UnsupportedOperationException.class, () -> result.getSlowQueries().add(null));
        assertThrows(UnsupportedOperationException.class, () -> result.getNPlusOneFindings().add(null));
        assertThrows(UnsupportedOperationException.class, () -> result.getRepositoryCalls().add(null));
        assertThrows(UnsupportedOperationException.class, () -> result.getEntityFetches().add(null));
        assertThrows(UnsupportedOperationException.class, () -> result.getQueriesByType().put(QueryType.DELETE, 99));
    }
}

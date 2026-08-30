package com.ecocode.db;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure analysis engine that processes captured database events to extract
 * queries per request, slow queries, N+1 query patterns, repository metrics,
 * and entity fetch summaries.
 *
 * <p><b>Separation of Concerns:</b> The analyzer contains no JDBC or networking logic;
 * it deterministically computes insights over structured input events.</p>
 */
public class DatabaseAnalyzer {

    /**
     * Analyzes database activity collected across one or more request scopes.
     *
     * @param workloadName             name of the target workload.
     * @param workloadSuccess          overall workload execution success status.
     * @param totalWorkloadDurationMs  total wall-clock execution duration in ms.
     * @param failureMessage           error message if workload failed, or null.
     * @param requestScopes            list of completed request scope data containers.
     * @param slowQueryThresholdMillis threshold in ms to classify a query as slow.
     * @param nPlusOneThreshold        minimum query repetition count to flag potential N+1.
     * @return an immutable {@link DatabaseAnalysisResult}.
     */
    public DatabaseAnalysisResult analyze(
            String workloadName,
            boolean workloadSuccess,
            long totalWorkloadDurationMs,
            String failureMessage,
            List<DatabaseContext.RequestScopeData> requestScopes,
            long slowQueryThresholdMillis,
            int nPlusOneThreshold) {

        if (requestScopes == null) {
            requestScopes = Collections.emptyList();
        }

        int requestCount = requestScopes.size();
        List<QueryRecord> allQueries = new ArrayList<>();
        List<RepositoryCallRecord> allRepoCalls = new ArrayList<>();
        List<EntityFetchRecord> allEntityFetches = new ArrayList<>();

        for (DatabaseContext.RequestScopeData scope : requestScopes) {
            if (scope != null) {
                allQueries.addAll(scope.getQueries());
                allRepoCalls.addAll(scope.getRepositoryCalls());
                allEntityFetches.addAll(scope.getEntityFetches());
            }
        }

        int totalQueries = allQueries.size();
        double queriesPerRequest = (requestCount > 0) ? ((double) totalQueries / requestCount) : 0.0;

        // ── 1. Group by Query Type & Calculate Total DB Time ─────────────────
        Map<QueryType, Integer> queriesByType = new EnumMap<>(QueryType.class);
        long totalDbDurationMillis = 0;

        for (QueryRecord q : allQueries) {
            queriesByType.merge(q.getQueryType(), 1, Integer::sum);
            totalDbDurationMillis += q.getDurationMillis();
        }

        double averageQueryDurationMillis = (totalQueries > 0)
                ? ((double) totalDbDurationMillis / totalQueries)
                : 0.0;

        // ── 2. Slow Query Detection ──────────────────────────────────────────
        List<QueryRecord> slowQueries = new ArrayList<>();
        for (QueryRecord q : allQueries) {
            if (q.getDurationMillis() >= slowQueryThresholdMillis) {
                slowQueries.add(q);
            }
        }

        // ── 3. Potential N+1 Query Detection ─────────────────────────────────
        List<NPlusOneFinding> nPlusOneFindings = detectNPlusOnePatterns(requestScopes, allQueries, nPlusOneThreshold);

        return new DatabaseAnalysisResult(
                workloadName,
                workloadSuccess,
                totalWorkloadDurationMs,
                failureMessage,
                requestCount,
                totalQueries,
                queriesPerRequest,
                totalDbDurationMillis,
                averageQueryDurationMillis,
                queriesByType,
                slowQueries,
                nPlusOneFindings,
                allRepoCalls,
                allEntityFetches,
                allQueries
        );
    }

    /**
     * Deterministically analyzes queries to detect repetitive N+1 query patterns.
     */
    private List<NPlusOneFinding> detectNPlusOnePatterns(
            List<DatabaseContext.RequestScopeData> requestScopes,
            List<QueryRecord> allQueries,
            int nPlusOneThreshold) {

        List<NPlusOneFinding> findings = new ArrayList<>();

        // Analyze per request scope if available, or globally across allQueries
        if (!requestScopes.isEmpty()) {
            for (DatabaseContext.RequestScopeData scope : requestScopes) {
                findings.addAll(findNPlusOneInQueryList(scope.getQueries(), nPlusOneThreshold));
            }
        } else {
            findings.addAll(findNPlusOneInQueryList(allQueries, nPlusOneThreshold));
        }

        return findings;
    }

    private List<NPlusOneFinding> findNPlusOneInQueryList(List<QueryRecord> queries, int threshold) {
        if (queries == null || queries.isEmpty()) {
            return Collections.emptyList();
        }

        // Group queries by normalized SQL pattern
        Map<String, List<QueryRecord>> patternGroups = new LinkedHashMap<>();
        for (QueryRecord q : queries) {
            String norm = q.getNormalizedSql();
            if (norm != null && !norm.isBlank()) {
                patternGroups.computeIfAbsent(norm, k -> new ArrayList<>()).add(q);
            }
        }

        List<NPlusOneFinding> results = new ArrayList<>();
        for (Map.Entry<String, List<QueryRecord>> entry : patternGroups.entrySet()) {
            String normSql = entry.getKey();
            List<QueryRecord> matchingQueries = entry.getValue();

            // Flag as potential N+1 if repetition meets threshold
            if (matchingQueries.size() >= threshold) {
                QueryRecord sampleRecord = matchingQueries.get(0);
                String callerClass = sampleRecord.getCallerClass();
                String callerMethod = sampleRecord.getCallerMethod();

                List<String> samples = new ArrayList<>();
                int sampleLimit = Math.min(3, matchingQueries.size());
                for (int i = 0; i < sampleLimit; i++) {
                    samples.add(matchingQueries.get(i).getSql());
                }

                String description = String.format(
                        "Observed %d repeated executions of parameterized query '%s' within a single request boundary.",
                        matchingQueries.size(), normSql);

                results.add(new NPlusOneFinding(
                        normSql,
                        matchingQueries.size(),
                        callerClass,
                        callerMethod,
                        samples,
                        description
                ));
            }
        }

        return results;
    }
}

package com.ecocode.db;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Immutable structured result containing the analysis of database activity observed
 * during a benchmark session or request execution.
 *
 * <p>Exposes real measured metrics including query counts, queries per request, slow queries,
 * potential N+1 query patterns, repository invocations, and entity fetches.</p>
 */
public class DatabaseAnalysisResult {

    private final String workloadName;
    private final boolean workloadSuccess;
    private final long totalExecutionDurationMillis;
    private final String failureMessage;

    private final int requestCount;
    private final int totalQueries;
    private final double queriesPerRequest;
    private final long totalDbDurationMillis;
    private final double averageQueryDurationMillis;
    private final Map<QueryType, Integer> queriesByType;

    private final List<QueryRecord> slowQueries;
    private final List<NPlusOneFinding> nPlusOneFindings;
    private final List<RepositoryCallRecord> repositoryCalls;
    private final List<EntityFetchRecord> entityFetches;
    private final List<QueryRecord> allQueries;

    /**
     * Constructs an immutable database analysis result.
     */
    public DatabaseAnalysisResult(
            String workloadName,
            boolean workloadSuccess,
            long totalExecutionDurationMillis,
            String failureMessage,
            int requestCount,
            int totalQueries,
            double queriesPerRequest,
            long totalDbDurationMillis,
            double averageQueryDurationMillis,
            Map<QueryType, Integer> queriesByType,
            List<QueryRecord> slowQueries,
            List<NPlusOneFinding> nPlusOneFindings,
            List<RepositoryCallRecord> repositoryCalls,
            List<EntityFetchRecord> entityFetches,
            List<QueryRecord> allQueries) {
        this.workloadName = workloadName != null ? workloadName : "DatabaseWorkload";
        this.workloadSuccess = workloadSuccess;
        this.totalExecutionDurationMillis = Math.max(0, totalExecutionDurationMillis);
        this.failureMessage = failureMessage;
        this.requestCount = Math.max(0, requestCount);
        this.totalQueries = Math.max(0, totalQueries);
        this.queriesPerRequest = queriesPerRequest;
        this.totalDbDurationMillis = Math.max(0, totalDbDurationMillis);
        this.averageQueryDurationMillis = averageQueryDurationMillis;

        // Defensive immutable copies
        if (queriesByType != null) {
            Map<QueryType, Integer> map = new EnumMap<>(QueryType.class);
            map.putAll(queriesByType);
            this.queriesByType = Collections.unmodifiableMap(map);
        } else {
            this.queriesByType = Collections.emptyMap();
        }

        this.slowQueries = slowQueries != null
                ? Collections.unmodifiableList(new ArrayList<>(slowQueries))
                : Collections.emptyList();
        this.nPlusOneFindings = nPlusOneFindings != null
                ? Collections.unmodifiableList(new ArrayList<>(nPlusOneFindings))
                : Collections.emptyList();
        this.repositoryCalls = repositoryCalls != null
                ? Collections.unmodifiableList(new ArrayList<>(repositoryCalls))
                : Collections.emptyList();
        this.entityFetches = entityFetches != null
                ? Collections.unmodifiableList(new ArrayList<>(entityFetches))
                : Collections.emptyList();
        this.allQueries = allQueries != null
                ? Collections.unmodifiableList(new ArrayList<>(allQueries))
                : Collections.emptyList();
    }

    public String getWorkloadName() {
        return workloadName;
    }

    public boolean isWorkloadSuccess() {
        return workloadSuccess;
    }

    public long getTotalExecutionDurationMillis() {
        return totalExecutionDurationMillis;
    }

    public String getFailureMessage() {
        return failureMessage;
    }

    public int getRequestCount() {
        return requestCount;
    }

    public int getTotalQueries() {
        return totalQueries;
    }

    public double getQueriesPerRequest() {
        return queriesPerRequest;
    }

    public long getTotalDbDurationMillis() {
        return totalDbDurationMillis;
    }

    public double getAverageQueryDurationMillis() {
        return averageQueryDurationMillis;
    }

    public Map<QueryType, Integer> getQueriesByType() {
        return queriesByType;
    }

    public List<QueryRecord> getSlowQueries() {
        return slowQueries;
    }

    public List<NPlusOneFinding> getNPlusOneFindings() {
        return nPlusOneFindings;
    }

    public List<RepositoryCallRecord> getRepositoryCalls() {
        return repositoryCalls;
    }

    public List<EntityFetchRecord> getEntityFetches() {
        return entityFetches;
    }

    public List<QueryRecord> getAllQueries() {
        return allQueries;
    }

    /**
     * Formats the database analysis into a human-readable terminal report matching EcoCode convention.
     *
     * @return formatted multi-line summary string.
     */
    public String toReport() {
        StringBuilder sb = new StringBuilder();

        sb.append("========================================\n");
        sb.append("      EcoCode M12 Database Analysis     \n");
        sb.append("========================================\n");
        sb.append(String.format("Workload / Request : %s%n", workloadName));
        sb.append(String.format("Status             : %s%n", workloadSuccess ? "SUCCESS" : "FAILED"));
        if (!workloadSuccess && failureMessage != null) {
            sb.append(String.format("Failure Detail     : %s%n", failureMessage));
        }
        sb.append(String.format("Requests Executed  : %d%n", requestCount));
        sb.append(String.format("Total Queries      : %d%n", totalQueries));
        sb.append(String.format("Queries / Request  : %.2f%n", queriesPerRequest));
        sb.append(String.format("Total DB Time      : %d ms%n", totalDbDurationMillis));
        sb.append(String.format("Avg Query Time     : %.2f ms%n", averageQueryDurationMillis));
        sb.append("\n");

        // ── Query Types Breakdown ────────────────────────────────────────────
        sb.append("## Query Breakdown by Statement Type\n");
        if (queriesByType.isEmpty()) {
            sb.append("  No database queries were executed.\n");
        } else {
            for (Map.Entry<QueryType, Integer> entry : queriesByType.entrySet()) {
                sb.append(String.format("  %-10s : %d queries%n", entry.getKey(), entry.getValue()));
            }
        }
        sb.append("\n");

        // ── Slow Queries ─────────────────────────────────────────────────────
        sb.append(String.format("## Slow Queries (Threshold: %d flagged)%n", slowQueries.size()));
        if (slowQueries.isEmpty()) {
            sb.append("  None (all observed queries executed within configured threshold).\n");
        } else {
            int rank = 1;
            for (QueryRecord slow : slowQueries) {
                String callerInfo = (slow.getCallerClass() != null)
                        ? String.format(" [%s.%s:%d]", slow.getCallerClass(), slow.getCallerMethod(), slow.getCallerLineNumber())
                        : "";
                sb.append(String.format("  #%d [%d ms] %s%s%n", rank++, slow.getDurationMillis(), slow.getSql(), callerInfo));
            }
        }
        sb.append("\n");

        // ── N+1 Query Findings ───────────────────────────────────────────────
        sb.append("## N+1 Query Analysis\n");
        if (nPlusOneFindings.isEmpty()) {
            sb.append("  No repetitive N+1 query patterns detected.\n");
        } else {
            for (NPlusOneFinding finding : nPlusOneFindings) {
                sb.append(String.format("  [POTENTIAL N+1] Repeated %d times: %s%n",
                        finding.getExecutionCount(), finding.getNormalizedSql()));
                if (finding.getCallerClass() != null) {
                    sb.append(String.format("    Triggered by: %s.%s()%n", finding.getCallerClass(), finding.getCallerMethod()));
                }
                if (!finding.getSampleQueries().isEmpty()) {
                    sb.append("    Sample instances:\n");
                    for (String sample : finding.getSampleQueries()) {
                        sb.append(String.format("      - %s%n", sample));
                    }
                }
            }
        }
        sb.append("\n");

        // ── Repository Calls ─────────────────────────────────────────────────
        sb.append("## Repository Calls\n");
        if (repositoryCalls.isEmpty()) {
            sb.append("  No direct repository wrapper calls registered.\n");
        } else {
            for (RepositoryCallRecord repo : repositoryCalls) {
                sb.append(String.format("  - %s.%s() -> triggered %d queries (%d ms)%n",
                        repo.getRepositoryClass(), repo.getMethodName(), repo.getQueriesTriggered(), repo.getDurationMillis()));
            }
        }
        sb.append("\n");

        // ── Entity Fetches ───────────────────────────────────────────────────
        sb.append("## Entity Fetches\n");
        if (entityFetches.isEmpty()) {
            sb.append("  Entity fetch metadata not registered or raw SQL used directly.\n");
        } else {
            for (EntityFetchRecord fetch : entityFetches) {
                sb.append(String.format("  - %s: %d fetch operations (%s)%n",
                        fetch.getEntityClass(), fetch.getFetchCount(), fetch.getFetchType()));
            }
        }
        sb.append("========================================\n");

        return sb.toString();
    }
}

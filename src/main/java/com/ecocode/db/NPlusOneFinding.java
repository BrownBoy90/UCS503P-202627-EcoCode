package com.ecocode.db;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Immutable finding representing potential N+1 query behavior detected during database analysis.
 *
 * <p><b>Detection Principle:</b> N+1 behavior occurs when an initial query is followed by
 * multiple structurally identical child queries executed sequentially within the same request
 * boundary (for example, fetching a list of parent entities and subsequently querying child
 * records one-by-one in a loop instead of batching/joining).</p>
 *
 * <p>EcoCode reports these findings conservatively as <em>"Potential N+1 query pattern"</em>
 * based on deterministic SQL normalization and repetition analysis.</p>
 */
public class NPlusOneFinding {

    private final String normalizedSql;
    private final int executionCount;
    private final String callerClass;
    private final String callerMethod;
    private final List<String> sampleQueries;
    private final String description;

    /**
     * Constructs an N+1 finding.
     *
     * @param normalizedSql  the parameterized SQL template repeated in the workload.
     * @param executionCount total number of executions observed for this pattern.
     * @param callerClass    caller class that triggered the repeated queries, or {@code null}.
     * @param callerMethod   caller method that triggered the repeated queries, or {@code null}.
     * @param sampleQueries  sample instances of the raw SQL queries executed.
     * @param description    diagnostic explanation of the finding.
     */
    public NPlusOneFinding(
            String normalizedSql,
            int executionCount,
            String callerClass,
            String callerMethod,
            List<String> sampleQueries,
            String description) {
        this.normalizedSql = normalizedSql != null ? normalizedSql : "";
        this.executionCount = Math.max(0, executionCount);
        this.callerClass = callerClass;
        this.callerMethod = callerMethod;
        this.sampleQueries = sampleQueries != null
                ? Collections.unmodifiableList(new ArrayList<>(sampleQueries))
                : Collections.emptyList();
        this.description = description != null ? description : "";
    }

    public String getNormalizedSql() {
        return normalizedSql;
    }

    public int getExecutionCount() {
        return executionCount;
    }

    public String getCallerClass() {
        return callerClass;
    }

    public String getCallerMethod() {
        return callerMethod;
    }

    public List<String> getSampleQueries() {
        return sampleQueries;
    }

    public String getDescription() {
        return description;
    }

    @Override
    public String toString() {
        return String.format("NPlusOneFinding[count=%d, pattern='%s', caller=%s.%s]",
                executionCount, normalizedSql, callerClass, callerMethod);
    }
}

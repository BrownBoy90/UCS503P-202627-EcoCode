package com.ecocode.db;

/**
 * Immutable structured record representing a single observed database query execution.
 *
 * <p>Contains real measured performance and contextual metadata captured at the JDBC
 * driver boundary during workload execution. Only genuine observable values are
 * populated — no fields are fabricated.</p>
 */
public class QueryRecord {

    private final String sql;
    private final String normalizedSql;
    private final QueryType queryType;
    private final long durationNanos;
    private final long durationMillis;
    private final long startTimeEpochMillis;
    private final boolean success;
    private final String failureMessage;
    private final String callerClass;
    private final String callerMethod;
    private final int callerLineNumber;
    private final String repositoryIdentity;

    /**
     * Constructs an immutable query execution record.
     *
     * @param sql                  the raw SQL text executed.
     * @param normalizedSql        the parameterized/normalized SQL text.
     * @param queryType            the categorized {@link QueryType}.
     * @param durationNanos        measured execution duration in nanoseconds.
     * @param startTimeEpochMillis epoch timestamp when query execution began.
     * @param success              {@code true} if query completed without exception.
     * @param failureMessage       error message if execution threw an exception, or {@code null}.
     * @param callerClass          class name of the application caller if resolved, or {@code null}.
     * @param callerMethod         method name of the application caller if resolved, or {@code null}.
     * @param callerLineNumber     source line number of caller if resolved, or -1.
     * @param repositoryIdentity   repository name / method if identified, or {@code null}.
     */
    public QueryRecord(
            String sql,
            String normalizedSql,
            QueryType queryType,
            long durationNanos,
            long startTimeEpochMillis,
            boolean success,
            String failureMessage,
            String callerClass,
            String callerMethod,
            int callerLineNumber,
            String repositoryIdentity) {
        this.sql = sql != null ? sql : "";
        this.normalizedSql = normalizedSql != null ? normalizedSql : this.sql;
        this.queryType = queryType != null ? queryType : QueryType.fromSql(this.sql);
        this.durationNanos = Math.max(0, durationNanos);
        this.durationMillis = this.durationNanos / 1_000_000;
        this.startTimeEpochMillis = startTimeEpochMillis;
        this.success = success;
        this.failureMessage = failureMessage;
        this.callerClass = callerClass;
        this.callerMethod = callerMethod;
        this.callerLineNumber = callerLineNumber;
        this.repositoryIdentity = repositoryIdentity;
    }

    public String getSql() {
        return sql;
    }

    public String getNormalizedSql() {
        return normalizedSql;
    }

    public QueryType getQueryType() {
        return queryType;
    }

    public long getDurationNanos() {
        return durationNanos;
    }

    public long getDurationMillis() {
        return durationMillis;
    }

    public long getStartTimeEpochMillis() {
        return startTimeEpochMillis;
    }

    public boolean isSuccess() {
        return success;
    }

    public String getFailureMessage() {
        return failureMessage;
    }

    public String getCallerClass() {
        return callerClass;
    }

    public String getCallerMethod() {
        return callerMethod;
    }

    public int getCallerLineNumber() {
        return callerLineNumber;
    }

    public String getRepositoryIdentity() {
        return repositoryIdentity;
    }

    @Override
    public String toString() {
        return String.format("QueryRecord[type=%s, duration=%dms, success=%s, sql='%s', caller=%s.%s]",
                queryType, durationMillis, success, sql, callerClass, callerMethod);
    }
}

package com.ecocode.db;

import com.ecocode.benchmark.BenchmarkWorkload;

/**
 * Configuration options for a database analysis profiling session.
 *
 * <p>Allows customization of slow-query detection thresholds, N+1 pattern sensitivity,
 * stack trace inspection, and workload execution settings.</p>
 */
public class DatabaseConfig {

    public static final long DEFAULT_SLOW_QUERY_THRESHOLD_MS = 50L;
    public static final int DEFAULT_N_PLUS_ONE_THRESHOLD = 3;
    public static final int DEFAULT_MEASURED_RUNS = 1;

    private final BenchmarkWorkload workload;
    private final String workloadName;
    private final long slowQueryThresholdMillis;
    private final int nPlusOneThreshold;
    private final boolean captureCallerStackTrace;
    private final int measuredRuns;

    /**
     * Creates a default configuration with a target workload.
     *
     * @param workload     the target workload / request to profile.
     * @param workloadName a human-readable name for the workload.
     */
    public DatabaseConfig(BenchmarkWorkload workload, String workloadName) {
        this(workload, workloadName, DEFAULT_SLOW_QUERY_THRESHOLD_MS, DEFAULT_N_PLUS_ONE_THRESHOLD, true, DEFAULT_MEASURED_RUNS);
    }

    /**
     * Creates a fully specified database analysis configuration.
     *
     * @param workload                 the target workload / request to profile.
     * @param workloadName             a human-readable name for the workload.
     * @param slowQueryThresholdMillis duration threshold (in ms) above which a query is marked slow.
     * @param nPlusOneThreshold        minimum query repetition count to trigger potential N+1 warning.
     * @param captureCallerStackTrace  whether to inspect the thread stack trace to locate callers.
     * @param measuredRuns             number of request iterations to execute.
     * @throws IllegalArgumentException if workload is null, thresholds are negative/invalid, or measuredRuns &lt; 1.
     */
    public DatabaseConfig(
            BenchmarkWorkload workload,
            String workloadName,
            long slowQueryThresholdMillis,
            int nPlusOneThreshold,
            boolean captureCallerStackTrace,
            int measuredRuns) {
        if (workload == null) {
            throw new IllegalArgumentException("BenchmarkWorkload must not be null.");
        }
        if (slowQueryThresholdMillis < 0) {
            throw new IllegalArgumentException("slowQueryThresholdMillis must not be negative: " + slowQueryThresholdMillis);
        }
        if (nPlusOneThreshold < 2) {
            throw new IllegalArgumentException("nPlusOneThreshold must be at least 2: " + nPlusOneThreshold);
        }
        if (measuredRuns < 1) {
            throw new IllegalArgumentException("measuredRuns must be at least 1: " + measuredRuns);
        }

        this.workload = workload;
        this.workloadName = (workloadName != null && !workloadName.isBlank()) ? workloadName : "DatabaseWorkload";
        this.slowQueryThresholdMillis = slowQueryThresholdMillis;
        this.nPlusOneThreshold = nPlusOneThreshold;
        this.captureCallerStackTrace = captureCallerStackTrace;
        this.measuredRuns = measuredRuns;
    }

    public BenchmarkWorkload getWorkload() {
        return workload;
    }

    public String getWorkloadName() {
        return workloadName;
    }

    public long getSlowQueryThresholdMillis() {
        return slowQueryThresholdMillis;
    }

    public int getNPlusOneThreshold() {
        return nPlusOneThreshold;
    }

    public boolean isCaptureCallerStackTrace() {
        return captureCallerStackTrace;
    }

    public int getMeasuredRuns() {
        return measuredRuns;
    }
}

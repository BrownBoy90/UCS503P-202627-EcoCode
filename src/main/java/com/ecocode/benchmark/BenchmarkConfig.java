package com.ecocode.benchmark;

/**
 * Immutable configuration for a benchmark session.
 *
 * <p>Stores the workload to execute, a human-readable name for reporting,
 * the number of warm-up iterations (discarded), and the number of
 * measured iterations (used for statistics).
 *
 * <p>Validation is performed eagerly in the constructor so that invalid
 * configurations fail fast rather than during benchmark execution.
 */
public class BenchmarkConfig {

    private final BenchmarkWorkload workload;
    private final String workloadName;
    private final int warmUpRuns;
    private final int measuredRuns;

    /**
     * Creates a new benchmark configuration.
     *
     * @param workload     the workload to benchmark (must not be null).
     * @param workloadName a human-readable label for the workload (must not be null or blank).
     * @param warmUpRuns   number of warm-up iterations (must be {@code >= 0}).
     * @param measuredRuns number of measured iterations (must be {@code >= 1}).
     * @throws IllegalArgumentException if any constraint is violated.
     */
    public BenchmarkConfig(BenchmarkWorkload workload, String workloadName,
                           int warmUpRuns, int measuredRuns) {
        if (workload == null) {
            throw new IllegalArgumentException("Workload must not be null.");
        }
        if (workloadName == null || workloadName.isBlank()) {
            throw new IllegalArgumentException("Workload name must not be null or blank.");
        }
        if (warmUpRuns < 0) {
            throw new IllegalArgumentException(
                    "Warm-up runs must be >= 0, but was: " + warmUpRuns);
        }
        if (measuredRuns < 1) {
            throw new IllegalArgumentException(
                    "Measured runs must be >= 1, but was: " + measuredRuns);
        }

        this.workload = workload;
        this.workloadName = workloadName;
        this.warmUpRuns = warmUpRuns;
        this.measuredRuns = measuredRuns;
    }

    public BenchmarkWorkload getWorkload() {
        return workload;
    }

    public String getWorkloadName() {
        return workloadName;
    }

    public int getWarmUpRuns() {
        return warmUpRuns;
    }

    public int getMeasuredRuns() {
        return measuredRuns;
    }
}

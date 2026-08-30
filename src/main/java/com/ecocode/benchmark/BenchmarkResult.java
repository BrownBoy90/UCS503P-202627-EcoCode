package com.ecocode.benchmark;

import java.util.Collections;
import java.util.List;

/**
 * Immutable structured result of a completed benchmark session.
 *
 * <p>Contains the full list of individual {@link BenchmarkRun} records,
 * summary counts (requested / successful / failed), and computed latency
 * statistics (median, p95, min, max, average).
 *
 * <p><b>Failed-run policy:</b> only <em>successful</em> measured runs
 * contribute to the latency statistics (median, p95, min, max, average).
 * Failed runs are tracked separately so they are never silently hidden.
 *
 * <p><b>Zero-success edge case:</b> when every measured run fails, the
 * statistical fields ({@code medianNanos}, {@code p95Nanos}, etc.) are
 * {@code null} — no fake value is fabricated.
 */
public class BenchmarkResult {

    private final String workloadName;
    private final int warmUpCount;
    private final int requestedMeasuredRuns;
    private final int successfulMeasuredRuns;
    private final int failedMeasuredRuns;
    private final List<BenchmarkRun> measuredRuns;

    // Nullable — null when there are zero successful runs.
    private final Double medianNanos;
    private final Double p95Nanos;
    private final Double minNanos;
    private final Double maxNanos;
    private final Double averageNanos;

    /**
     * Constructs a benchmark result.
     *
     * @param workloadName          human-readable workload label.
     * @param warmUpCount           number of warm-up iterations executed.
     * @param requestedMeasuredRuns total requested measured iterations.
     * @param successfulMeasuredRuns number of successful measured iterations.
     * @param failedMeasuredRuns     number of failed measured iterations.
     * @param measuredRuns           unmodifiable list of individual run records.
     * @param medianNanos            median of successful durations, or null.
     * @param p95Nanos               95th percentile of successful durations, or null.
     * @param minNanos               minimum successful duration, or null.
     * @param maxNanos               maximum successful duration, or null.
     * @param averageNanos           average of successful durations, or null.
     */
    public BenchmarkResult(String workloadName,
                           int warmUpCount,
                           int requestedMeasuredRuns,
                           int successfulMeasuredRuns,
                           int failedMeasuredRuns,
                           List<BenchmarkRun> measuredRuns,
                           Double medianNanos,
                           Double p95Nanos,
                           Double minNanos,
                           Double maxNanos,
                           Double averageNanos) {
        this.workloadName = workloadName;
        this.warmUpCount = warmUpCount;
        this.requestedMeasuredRuns = requestedMeasuredRuns;
        this.successfulMeasuredRuns = successfulMeasuredRuns;
        this.failedMeasuredRuns = failedMeasuredRuns;
        this.measuredRuns = Collections.unmodifiableList(measuredRuns);
        this.medianNanos = medianNanos;
        this.p95Nanos = p95Nanos;
        this.minNanos = minNanos;
        this.maxNanos = maxNanos;
        this.averageNanos = averageNanos;
    }

    // ── Getters ──────────────────────────────────────────────────────────

    public String getWorkloadName() {
        return workloadName;
    }

    public int getWarmUpCount() {
        return warmUpCount;
    }

    public int getRequestedMeasuredRuns() {
        return requestedMeasuredRuns;
    }

    public int getSuccessfulMeasuredRuns() {
        return successfulMeasuredRuns;
    }

    public int getFailedMeasuredRuns() {
        return failedMeasuredRuns;
    }

    /** Returns an unmodifiable list of all measured runs. */
    public List<BenchmarkRun> getMeasuredRuns() {
        return measuredRuns;
    }

    /** Median duration in nanoseconds, or {@code null} if no successful runs. */
    public Double getMedianNanos() {
        return medianNanos;
    }

    /** 95th-percentile duration in nanoseconds, or {@code null} if no successful runs. */
    public Double getP95Nanos() {
        return p95Nanos;
    }

    /** Minimum successful duration in nanoseconds, or {@code null}. */
    public Double getMinNanos() {
        return minNanos;
    }

    /** Maximum successful duration in nanoseconds, or {@code null}. */
    public Double getMaxNanos() {
        return maxNanos;
    }

    /** Average successful duration in nanoseconds, or {@code null}. */
    public Double getAverageNanos() {
        return averageNanos;
    }

    // ── Convenience: millisecond conversions ─────────────────────────────

    /** Median in milliseconds, or {@code null}. */
    public Double getMedianMillis() {
        return medianNanos == null ? null : medianNanos / 1_000_000.0;
    }

    /** P95 in milliseconds, or {@code null}. */
    public Double getP95Millis() {
        return p95Nanos == null ? null : p95Nanos / 1_000_000.0;
    }

    /** Minimum in milliseconds, or {@code null}. */
    public Double getMinMillis() {
        return minNanos == null ? null : minNanos / 1_000_000.0;
    }

    /** Maximum in milliseconds, or {@code null}. */
    public Double getMaxMillis() {
        return maxNanos == null ? null : maxNanos / 1_000_000.0;
    }

    /** Average in milliseconds, or {@code null}. */
    public Double getAverageMillis() {
        return averageNanos == null ? null : averageNanos / 1_000_000.0;
    }

    // ── Human-readable report ────────────────────────────────────────────

    /**
     * Formats the benchmark result as a human-readable report.
     *
     * @return multi-line report string.
     */
    public String toReport() {
        StringBuilder sb = new StringBuilder();

        sb.append("========================================\n");
        sb.append("       EcoCode Benchmark Result\n");
        sb.append("========================================\n");
        sb.append(String.format("Workload          : %s%n", workloadName));
        sb.append(String.format("Warm-up runs      : %d%n", warmUpCount));
        sb.append(String.format("Measured runs     : %d%n", requestedMeasuredRuns));
        sb.append(String.format("Successful runs   : %d%n", successfulMeasuredRuns));
        sb.append(String.format("Failed runs       : %d%n", failedMeasuredRuns));
        sb.append("\n");

        if (medianNanos != null) {
            sb.append(String.format("Median            : %.2f ms%n", getMedianMillis()));
            sb.append(String.format("P95               : %.2f ms%n", getP95Millis()));
            sb.append(String.format("Min               : %.2f ms%n", getMinMillis()));
            sb.append(String.format("Max               : %.2f ms%n", getMaxMillis()));
            sb.append(String.format("Average           : %.2f ms%n", getAverageMillis()));
        } else {
            sb.append("Median            : N/A (no successful runs)\n");
            sb.append("P95               : N/A (no successful runs)\n");
        }

        sb.append("========================================\n");

        // Individual run details
        sb.append("\nIndividual Measured Runs:\n");
        for (BenchmarkRun run : measuredRuns) {
            String status = run.isSuccess() ? "OK" : "FAIL";
            sb.append(String.format("  Run #%d : %d ms [%s]",
                    run.getRunNumber(), run.getDurationMillis(), status));
            if (!run.isSuccess() && run.getFailureMessage() != null) {
                sb.append(" — ").append(run.getFailureMessage());
            }
            sb.append("\n");
        }

        return sb.toString();
    }
}

package com.ecocode.benchmark;

/**
 * Immutable record of a single measured benchmark execution.
 *
 * <p>Each {@code BenchmarkRun} captures:
 * <ul>
 *   <li><b>runNumber</b> — 1-based index within the measured-run series.</li>
 *   <li><b>durationNanos</b> — wall-clock time measured with
 *       {@link System#nanoTime()}, which is monotonic and high-resolution.</li>
 *   <li><b>success</b> — whether the workload reported success.</li>
 *   <li><b>failureMessage</b> — optional diagnostic message when
 *       {@code success} is {@code false}; {@code null} when successful.</li>
 * </ul>
 *
 * <p>Warm-up executions are <em>not</em> represented as {@code BenchmarkRun}
 * objects — only measured runs are recorded.
 */
public class BenchmarkRun {

    private final int runNumber;
    private final long durationNanos;
    private final boolean success;
    private final String failureMessage;

    /**
     * Creates a new benchmark run record.
     *
     * @param runNumber      1-based run index.
     * @param durationNanos  elapsed time in nanoseconds.
     * @param success        {@code true} if the workload succeeded.
     * @param failureMessage diagnostic message on failure, or {@code null}.
     */
    public BenchmarkRun(int runNumber, long durationNanos, boolean success, String failureMessage) {
        this.runNumber = runNumber;
        this.durationNanos = durationNanos;
        this.success = success;
        this.failureMessage = failureMessage;
    }

    public int getRunNumber() {
        return runNumber;
    }

    public long getDurationNanos() {
        return durationNanos;
    }

    /**
     * Returns the duration converted to milliseconds (truncated).
     */
    public long getDurationMillis() {
        return durationNanos / 1_000_000;
    }

    public boolean isSuccess() {
        return success;
    }

    public String getFailureMessage() {
        return failureMessage;
    }
}

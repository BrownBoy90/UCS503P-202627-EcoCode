package com.ecocode.benchmark;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * BenchmarkManager — the core M10 controller that orchestrates repeatable
 * benchmark sessions.
 *
 * <p><b>Execution flow:</b>
 * <ol>
 *   <li>Validate the supplied {@link BenchmarkConfig}.</li>
 *   <li>Execute warm-up iterations — results are discarded.</li>
 *   <li>Execute measured iterations — each is timed individually with
 *       {@link System#nanoTime()} and recorded as a {@link BenchmarkRun}.</li>
 *   <li>Compute statistics (median, p95, min, max, average) over
 *       <em>successful</em> runs only.</li>
 *   <li>Return an immutable {@link BenchmarkResult}.</li>
 * </ol>
 *
 * <p><b>Measurement boundary:</b> the measured duration spans exactly the
 * call to {@link BenchmarkWorkload#execute()}. Setup/teardown of the
 * BenchmarkManager itself is <em>not</em> included in the timing.
 *
 * <p><b>M9 integration:</b> this class does not directly depend on
 * {@code com.ecocode.build} classes. Instead, a {@link BenchmarkWorkload}
 * lambda can wrap a {@link com.ecocode.build.BuildExecutor#execute} call,
 * giving M10 access to Docker execution without duplicating M9 code.
 */
public class BenchmarkManager {

    /**
     * Executes a complete benchmark session according to the supplied config.
     *
     * @param config the benchmark configuration (must not be null).
     * @return a fully populated {@link BenchmarkResult}.
     * @throws IllegalArgumentException if config is null.
     */
    public BenchmarkResult run(BenchmarkConfig config) {
        if (config == null) {
            throw new IllegalArgumentException("BenchmarkConfig must not be null.");
        }

        BenchmarkWorkload workload = config.getWorkload();
        String workloadName = config.getWorkloadName();
        int warmUpRuns = config.getWarmUpRuns();
        int measuredRuns = config.getMeasuredRuns();

        // ── Phase 1: Warm-up ─────────────────────────────────────────────
        System.out.println("Starting warm-up phase (" + warmUpRuns + " runs)...");
        for (int i = 1; i <= warmUpRuns; i++) {
            System.out.println("  Warm-up run " + i + "/" + warmUpRuns);
            try {
                workload.execute();
            } catch (Exception e) {
                // Warm-up failures are logged but do not affect the benchmark.
                System.out.println("  Warm-up run " + i + " threw exception: " + e.getMessage());
            }
        }
        System.out.println("Warm-up phase complete.\n");

        // ── Phase 2: Measured runs ───────────────────────────────────────
        System.out.println("Starting measured phase (" + measuredRuns + " runs)...");
        List<BenchmarkRun> runs = new ArrayList<>();

        for (int i = 1; i <= measuredRuns; i++) {
            System.out.println("  Measured run " + i + "/" + measuredRuns);

            long startNanos = System.nanoTime();
            boolean success = false;
            String failureMessage = null;

            try {
                success = workload.execute();
                if (!success) {
                    failureMessage = "Workload returned false.";
                }
            } catch (Exception e) {
                success = false;
                failureMessage = e.getClass().getSimpleName() + ": " + e.getMessage();
            }

            long durationNanos = System.nanoTime() - startNanos;

            BenchmarkRun run = new BenchmarkRun(i, durationNanos, success, failureMessage);
            runs.add(run);

            long durationMs = run.getDurationMillis();
            String status = success ? "OK" : "FAIL";
            System.out.println("    → " + durationMs + " ms [" + status + "]");
        }
        System.out.println("Measured phase complete.\n");

        // ── Phase 3: Statistics ──────────────────────────────────────────
        List<Long> successfulDurations = runs.stream()
                .filter(BenchmarkRun::isSuccess)
                .map(BenchmarkRun::getDurationNanos)
                .collect(Collectors.toList());

        int successCount = successfulDurations.size();
        int failCount = measuredRuns - successCount;

        Double medianNanos = null;
        Double p95Nanos = null;
        Double minNanos = null;
        Double maxNanos = null;
        Double averageNanos = null;

        if (!successfulDurations.isEmpty()) {
            medianNanos = BenchmarkStatistics.calculateMedian(successfulDurations);
            p95Nanos = BenchmarkStatistics.calculateP95(successfulDurations);
            minNanos = (double) Collections.min(successfulDurations);
            maxNanos = (double) Collections.max(successfulDurations);
            averageNanos = successfulDurations.stream()
                    .mapToLong(Long::longValue)
                    .average()
                    .orElse(0.0);
        }

        return new BenchmarkResult(
                workloadName,
                warmUpRuns,
                measuredRuns,
                successCount,
                failCount,
                runs,
                medianNanos,
                p95Nanos,
                minNanos,
                maxNanos,
                averageNanos
        );
    }
}

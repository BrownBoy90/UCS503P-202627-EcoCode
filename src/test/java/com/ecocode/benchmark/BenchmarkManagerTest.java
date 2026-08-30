package com.ecocode.benchmark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/**
 * Tests for {@link BenchmarkManager} covering the full benchmark lifecycle,
 * warm-up exclusion, failure handling, and edge cases.
 *
 * <p>All tests use deterministic fake workloads so results do not depend
 * on real-world timing precision.
 */
public class BenchmarkManagerTest {

    private final BenchmarkManager manager = new BenchmarkManager();

    // ── 1. Basic benchmark ───────────────────────────────────────────────

    @Test
    void testBasicBenchmark() {
        // A workload that always succeeds instantly.
        BenchmarkWorkload workload = () -> true;

        BenchmarkConfig config = new BenchmarkConfig(workload, "Always-Success", 2, 5);
        BenchmarkResult result = manager.run(config);

        assertNotNull(result);
        assertEquals("Always-Success", result.getWorkloadName());
        assertEquals(2, result.getWarmUpCount());
        assertEquals(5, result.getRequestedMeasuredRuns());
        assertEquals(5, result.getSuccessfulMeasuredRuns());
        assertEquals(0, result.getFailedMeasuredRuns());
        assertEquals(5, result.getMeasuredRuns().size());

        // Statistics must be present.
        assertNotNull(result.getMedianNanos());
        assertNotNull(result.getP95Nanos());
        assertNotNull(result.getMinNanos());
        assertNotNull(result.getMaxNanos());
        assertNotNull(result.getAverageNanos());
    }

    // ── 2. Warm-up exclusion ─────────────────────────────────────────────

    @Test
    void testWarmUpExclusion() {
        // Track total invocations to verify warm-up runs happened
        // but only measured runs are recorded.
        AtomicInteger totalCalls = new AtomicInteger(0);

        BenchmarkWorkload workload = () -> {
            totalCalls.incrementAndGet();
            return true;
        };

        int warmUp = 5;
        int measured = 10;
        BenchmarkConfig config = new BenchmarkConfig(workload, "Counter", warmUp, measured);
        BenchmarkResult result = manager.run(config);

        // Total invocations = warm-up + measured
        assertEquals(warmUp + measured, totalCalls.get(),
                "Workload should be called warmUp + measured times.");

        // Only measured runs are recorded in the result.
        assertEquals(measured, result.getMeasuredRuns().size(),
                "Only measured runs should appear in result.");
        assertEquals(measured, result.getRequestedMeasuredRuns());
        assertEquals(warmUp, result.getWarmUpCount());
    }

    // ── 3. Correct run numbering ─────────────────────────────────────────

    @Test
    void testRunNumbering() {
        BenchmarkWorkload workload = () -> true;
        BenchmarkConfig config = new BenchmarkConfig(workload, "Numbering", 0, 5);
        BenchmarkResult result = manager.run(config);

        for (int i = 0; i < result.getMeasuredRuns().size(); i++) {
            assertEquals(i + 1, result.getMeasuredRuns().get(i).getRunNumber(),
                    "Run number should be 1-based.");
        }
    }

    // ── 4. Workload failure ──────────────────────────────────────────────

    @Test
    void testWorkloadFailureReturnsFalse() {
        // Workload returns false — treated as failure.
        BenchmarkWorkload workload = () -> false;
        BenchmarkConfig config = new BenchmarkConfig(workload, "AlwaysFail", 1, 5);
        BenchmarkResult result = manager.run(config);

        assertEquals(0, result.getSuccessfulMeasuredRuns());
        assertEquals(5, result.getFailedMeasuredRuns());

        // All runs should be marked as failed.
        for (BenchmarkRun run : result.getMeasuredRuns()) {
            assertFalse(run.isSuccess());
            assertNotNull(run.getFailureMessage());
        }
    }

    @Test
    void testWorkloadFailureThrowsException() {
        // Workload throws — treated as failure.
        BenchmarkWorkload workload = () -> {
            throw new RuntimeException("Simulated crash");
        };

        BenchmarkConfig config = new BenchmarkConfig(workload, "Throwing", 0, 3);
        BenchmarkResult result = manager.run(config);

        assertEquals(0, result.getSuccessfulMeasuredRuns());
        assertEquals(3, result.getFailedMeasuredRuns());

        for (BenchmarkRun run : result.getMeasuredRuns()) {
            assertFalse(run.isSuccess());
            assertTrue(run.getFailureMessage().contains("Simulated crash"));
        }
    }

    // ── 5. Mixed success/failure ─────────────────────────────────────────

    @Test
    void testMixedSuccessAndFailure() {
        AtomicInteger counter = new AtomicInteger(0);

        // Alternate: success, fail, success, fail, success
        BenchmarkWorkload workload = () -> counter.incrementAndGet() % 2 != 0;

        BenchmarkConfig config = new BenchmarkConfig(workload, "Mixed", 0, 6);
        BenchmarkResult result = manager.run(config);

        assertEquals(3, result.getSuccessfulMeasuredRuns());
        assertEquals(3, result.getFailedMeasuredRuns());

        // Statistics should be based only on successful runs.
        assertNotNull(result.getMedianNanos(), "Median should exist for partial success.");
        assertNotNull(result.getP95Nanos(), "P95 should exist for partial success.");
    }

    // ── 6. Zero successful runs ──────────────────────────────────────────

    @Test
    void testZeroSuccessfulRuns() {
        BenchmarkWorkload workload = () -> false;
        BenchmarkConfig config = new BenchmarkConfig(workload, "AllFail", 0, 5);
        BenchmarkResult result = manager.run(config);

        assertEquals(0, result.getSuccessfulMeasuredRuns());
        assertEquals(5, result.getFailedMeasuredRuns());

        // Statistics must be null — no fake values.
        assertNull(result.getMedianNanos(), "Median must be null when all runs fail.");
        assertNull(result.getP95Nanos(), "P95 must be null when all runs fail.");
        assertNull(result.getMinNanos(), "Min must be null when all runs fail.");
        assertNull(result.getMaxNanos(), "Max must be null when all runs fail.");
        assertNull(result.getAverageNanos(), "Average must be null when all runs fail.");
    }

    // ── 7. Invalid configuration ─────────────────────────────────────────

    @Test
    void testNullWorkloadThrows() {
        assertThrows(IllegalArgumentException.class,
                () -> new BenchmarkConfig(null, "Test", 0, 1));
    }

    @Test
    void testBlankNameThrows() {
        BenchmarkWorkload w = () -> true;
        assertThrows(IllegalArgumentException.class,
                () -> new BenchmarkConfig(w, "", 0, 1));
        assertThrows(IllegalArgumentException.class,
                () -> new BenchmarkConfig(w, "   ", 0, 1));
    }

    @Test
    void testNullNameThrows() {
        BenchmarkWorkload w = () -> true;
        assertThrows(IllegalArgumentException.class,
                () -> new BenchmarkConfig(w, null, 0, 1));
    }

    @Test
    void testNegativeWarmUpThrows() {
        BenchmarkWorkload w = () -> true;
        assertThrows(IllegalArgumentException.class,
                () -> new BenchmarkConfig(w, "Test", -1, 5));
    }

    @Test
    void testZeroMeasuredRunsThrows() {
        BenchmarkWorkload w = () -> true;
        assertThrows(IllegalArgumentException.class,
                () -> new BenchmarkConfig(w, "Test", 0, 0));
    }

    @Test
    void testNegativeMeasuredRunsThrows() {
        BenchmarkWorkload w = () -> true;
        assertThrows(IllegalArgumentException.class,
                () -> new BenchmarkConfig(w, "Test", 0, -3));
    }

    @Test
    void testNullConfigThrows() {
        assertThrows(IllegalArgumentException.class,
                () -> manager.run(null));
    }

    // ── 8. Repeatability ─────────────────────────────────────────────────

    @Test
    void testRepeatability() {
        // A deterministic workload that always takes the same path.
        BenchmarkWorkload workload = () -> {
            // Small busy work to produce a non-zero duration.
            long sum = 0;
            for (int i = 0; i < 1000; i++) sum += i;
            return sum >= 0; // always true
        };

        BenchmarkConfig config = new BenchmarkConfig(workload, "Repeatable", 2, 5);
        BenchmarkResult result = manager.run(config);

        // Structure should be fully populated.
        assertEquals(5, result.getMeasuredRuns().size());
        assertEquals(5, result.getSuccessfulMeasuredRuns());
        assertEquals(0, result.getFailedMeasuredRuns());
        assertNotNull(result.getMedianNanos());
        assertNotNull(result.getP95Nanos());

        // Every recorded duration should be > 0 (the loop takes non-zero time).
        for (BenchmarkRun run : result.getMeasuredRuns()) {
            assertTrue(run.getDurationNanos() > 0, "Duration should be positive.");
            assertTrue(run.isSuccess());
        }
    }

    // ── 9. Zero warm-up runs ─────────────────────────────────────────────

    @Test
    void testZeroWarmUpIsValid() {
        AtomicInteger calls = new AtomicInteger(0);
        BenchmarkWorkload workload = () -> {
            calls.incrementAndGet();
            return true;
        };

        BenchmarkConfig config = new BenchmarkConfig(workload, "NoWarmUp", 0, 3);
        BenchmarkResult result = manager.run(config);

        assertEquals(3, calls.get(), "Only measured calls should happen.");
        assertEquals(0, result.getWarmUpCount());
        assertEquals(3, result.getMeasuredRuns().size());
    }

    // ── 10. Report generation ────────────────────────────────────────────

    @Test
    void testReportContainsRequiredFields() {
        BenchmarkWorkload workload = () -> true;
        BenchmarkConfig config = new BenchmarkConfig(workload, "ReportTest", 1, 3);
        BenchmarkResult result = manager.run(config);

        String report = result.toReport();
        assertTrue(report.contains("ReportTest"));
        assertTrue(report.contains("Warm-up runs"));
        assertTrue(report.contains("Measured runs"));
        assertTrue(report.contains("Successful runs"));
        assertTrue(report.contains("Failed runs"));
        assertTrue(report.contains("Median"));
        assertTrue(report.contains("P95"));
    }
}

package com.ecocode.benchmark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Tests for {@link BenchmarkResult} construction, getters, millis conversions,
 * and report output.
 */
public class BenchmarkResultTest {

    @Test
    void testConstructorAndGetters() {
        List<BenchmarkRun> runs = Arrays.asList(
                new BenchmarkRun(1, 100_000_000L, true, null),
                new BenchmarkRun(2, 200_000_000L, true, null),
                new BenchmarkRun(3, 150_000_000L, false, "error")
        );

        BenchmarkResult result = new BenchmarkResult(
                "TestWorkload", 3, 3, 2, 1,
                runs,
                150_000_000.0, 200_000_000.0,
                100_000_000.0, 200_000_000.0, 150_000_000.0
        );

        assertEquals("TestWorkload", result.getWorkloadName());
        assertEquals(3, result.getWarmUpCount());
        assertEquals(3, result.getRequestedMeasuredRuns());
        assertEquals(2, result.getSuccessfulMeasuredRuns());
        assertEquals(1, result.getFailedMeasuredRuns());
        assertEquals(3, result.getMeasuredRuns().size());
        assertEquals(150_000_000.0, result.getMedianNanos());
        assertEquals(200_000_000.0, result.getP95Nanos());
        assertEquals(100_000_000.0, result.getMinNanos());
        assertEquals(200_000_000.0, result.getMaxNanos());
        assertEquals(150_000_000.0, result.getAverageNanos());
    }

    @Test
    void testMillisConversions() {
        List<BenchmarkRun> runs = List.of(
                new BenchmarkRun(1, 50_000_000L, true, null)
        );

        BenchmarkResult result = new BenchmarkResult(
                "Conversion", 0, 1, 1, 0,
                runs,
                50_000_000.0, 50_000_000.0,
                50_000_000.0, 50_000_000.0, 50_000_000.0
        );

        assertEquals(50.0, result.getMedianMillis(), 0.001);
        assertEquals(50.0, result.getP95Millis(), 0.001);
        assertEquals(50.0, result.getMinMillis(), 0.001);
        assertEquals(50.0, result.getMaxMillis(), 0.001);
        assertEquals(50.0, result.getAverageMillis(), 0.001);
    }

    @Test
    void testNullStatsWhenZeroSuccesses() {
        List<BenchmarkRun> runs = List.of(
                new BenchmarkRun(1, 10_000_000L, false, "fail")
        );

        BenchmarkResult result = new BenchmarkResult(
                "ZeroSuccess", 0, 1, 0, 1,
                runs,
                null, null, null, null, null
        );

        assertNull(result.getMedianNanos());
        assertNull(result.getP95Nanos());
        assertNull(result.getMinNanos());
        assertNull(result.getMaxNanos());
        assertNull(result.getAverageNanos());
        assertNull(result.getMedianMillis());
        assertNull(result.getP95Millis());
    }

    @Test
    void testReportFormat() {
        List<BenchmarkRun> runs = Arrays.asList(
                new BenchmarkRun(1, 100_000_000L, true, null),
                new BenchmarkRun(2, 200_000_000L, true, null)
        );

        BenchmarkResult result = new BenchmarkResult(
                "ReportTest", 2, 2, 2, 0,
                runs,
                150_000_000.0, 200_000_000.0,
                100_000_000.0, 200_000_000.0, 150_000_000.0
        );

        String report = result.toReport();
        assertNotNull(report);
        assertTrue(report.contains("ReportTest"));
        assertTrue(report.contains("EcoCode Benchmark Result"));
        assertTrue(report.contains("Warm-up runs"));
        assertTrue(report.contains("Run #1"));
        assertTrue(report.contains("Run #2"));
    }

    @Test
    void testMeasuredRunsListIsUnmodifiable() {
        List<BenchmarkRun> runs = Arrays.asList(
                new BenchmarkRun(1, 50_000_000L, true, null)
        );

        BenchmarkResult result = new BenchmarkResult(
                "Unmodifiable", 0, 1, 1, 0,
                runs, 50_000_000.0, 50_000_000.0,
                50_000_000.0, 50_000_000.0, 50_000_000.0
        );

        try {
            result.getMeasuredRuns().add(new BenchmarkRun(2, 100L, true, null));
            // If we reach here, the list is modifiable — fail the test.
            assertTrue(false, "getMeasuredRuns() should return an unmodifiable list.");
        } catch (UnsupportedOperationException e) {
            // Expected — the list is correctly unmodifiable.
        }
    }
}

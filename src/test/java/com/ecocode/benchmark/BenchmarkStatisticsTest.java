package com.ecocode.benchmark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Tests for {@link BenchmarkStatistics} — deterministic median and percentile
 * calculations.
 */
public class BenchmarkStatisticsTest {

    // ── Median: odd count ────────────────────────────────────────────────

    @Test
    void testMedianOddCount() {
        // [10, 20, 30, 40, 50] → median = 30
        List<Long> values = Arrays.asList(10L, 20L, 30L, 40L, 50L);
        assertEquals(30.0, BenchmarkStatistics.calculateMedian(values));
    }

    @Test
    void testMedianOddCountUnsorted() {
        // [50, 10, 40, 20, 30] → sorted [10,20,30,40,50] → median = 30
        List<Long> values = Arrays.asList(50L, 10L, 40L, 20L, 30L);
        assertEquals(30.0, BenchmarkStatistics.calculateMedian(values));
    }

    // ── Median: even count ───────────────────────────────────────────────

    @Test
    void testMedianEvenCount() {
        // [10, 20, 30, 40] → median = (20 + 30) / 2 = 25
        List<Long> values = Arrays.asList(10L, 20L, 30L, 40L);
        assertEquals(25.0, BenchmarkStatistics.calculateMedian(values));
    }

    @Test
    void testMedianEvenCountUnsorted() {
        // [40, 10, 30, 20] → sorted [10,20,30,40] → median = 25
        List<Long> values = Arrays.asList(40L, 10L, 30L, 20L);
        assertEquals(25.0, BenchmarkStatistics.calculateMedian(values));
    }

    // ── Median: single value ─────────────────────────────────────────────

    @Test
    void testMedianSingleValue() {
        List<Long> values = Collections.singletonList(42L);
        assertEquals(42.0, BenchmarkStatistics.calculateMedian(values));
    }

    // ── Median: two values ───────────────────────────────────────────────

    @Test
    void testMedianTwoValues() {
        List<Long> values = Arrays.asList(100L, 200L);
        assertEquals(150.0, BenchmarkStatistics.calculateMedian(values));
    }

    // ── Median: edge cases ───────────────────────────────────────────────

    @Test
    void testMedianEmptyListThrows() {
        assertThrows(IllegalArgumentException.class,
                () -> BenchmarkStatistics.calculateMedian(Collections.emptyList()));
    }

    @Test
    void testMedianNullListThrows() {
        assertThrows(IllegalArgumentException.class,
                () -> BenchmarkStatistics.calculateMedian(null));
    }

    // ── P95: basic cases ─────────────────────────────────────────────────

    @Test
    void testP95TwentyValues() {
        // 20 values: 1..20.  P95 → rank = ceil(0.95 * 20) = ceil(19) = 19
        // sorted index 18 → value 19
        List<Long> values = Arrays.asList(
                1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 10L,
                11L, 12L, 13L, 14L, 15L, 16L, 17L, 18L, 19L, 20L);
        assertEquals(19.0, BenchmarkStatistics.calculateP95(values));
    }

    @Test
    void testP95TenValues() {
        // 10 values: 1..10.  P95 → rank = ceil(0.95 * 10) = ceil(9.5) = 10
        // sorted index 9 → value 10
        List<Long> values = Arrays.asList(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 10L);
        assertEquals(10.0, BenchmarkStatistics.calculateP95(values));
    }

    @Test
    void testP95FiveValues() {
        // 5 values: [100, 200, 300, 400, 500]
        // P95 → rank = ceil(0.95 * 5) = ceil(4.75) = 5 → index 4 → 500
        List<Long> values = Arrays.asList(100L, 200L, 300L, 400L, 500L);
        assertEquals(500.0, BenchmarkStatistics.calculateP95(values));
    }

    @Test
    void testP95SingleValue() {
        // Single value → rank = ceil(0.95 * 1) = 1 → the only value.
        List<Long> values = Collections.singletonList(42L);
        assertEquals(42.0, BenchmarkStatistics.calculateP95(values));
    }

    @Test
    void testP95Unsorted() {
        // Same as testP95TenValues but unsorted input
        List<Long> values = Arrays.asList(7L, 3L, 10L, 1L, 5L, 9L, 2L, 8L, 4L, 6L);
        assertEquals(10.0, BenchmarkStatistics.calculateP95(values));
    }

    // ── P95: edge cases ──────────────────────────────────────────────────

    @Test
    void testP95EmptyListThrows() {
        assertThrows(IllegalArgumentException.class,
                () -> BenchmarkStatistics.calculateP95(Collections.emptyList()));
    }

    @Test
    void testP95NullListThrows() {
        assertThrows(IllegalArgumentException.class,
                () -> BenchmarkStatistics.calculateP95(null));
    }

    // ── Generic percentile tests ─────────────────────────────────────────

    @Test
    void testPercentile50IsSameAsMedianOddCount() {
        List<Long> values = Arrays.asList(10L, 20L, 30L, 40L, 50L);
        // P50 nearest-rank: rank = ceil(0.5*5) = 3 → index 2 → 30
        double p50 = BenchmarkStatistics.calculatePercentile(values, 50.0);
        assertEquals(30.0, p50);
    }

    @Test
    void testPercentile100IsMax() {
        List<Long> values = Arrays.asList(10L, 20L, 30L, 40L, 50L);
        // P100: rank = ceil(1.0*5) = 5 → index 4 → 50
        assertEquals(50.0, BenchmarkStatistics.calculatePercentile(values, 100.0));
    }

    @Test
    void testPercentileInvalidRangeThrows() {
        List<Long> values = Arrays.asList(1L, 2L, 3L);
        assertThrows(IllegalArgumentException.class,
                () -> BenchmarkStatistics.calculatePercentile(values, 0.0));
        assertThrows(IllegalArgumentException.class,
                () -> BenchmarkStatistics.calculatePercentile(values, -5.0));
        assertThrows(IllegalArgumentException.class,
                () -> BenchmarkStatistics.calculatePercentile(values, 101.0));
    }

    // ── Repeatability ────────────────────────────────────────────────────

    @Test
    void testMedianIsDeterministic() {
        List<Long> values = Arrays.asList(5L, 3L, 8L, 1L, 9L, 2L, 7L);
        double first = BenchmarkStatistics.calculateMedian(values);
        double second = BenchmarkStatistics.calculateMedian(values);
        double third = BenchmarkStatistics.calculateMedian(values);
        assertEquals(first, second);
        assertEquals(second, third);
    }

    @Test
    void testP95IsDeterministic() {
        List<Long> values = Arrays.asList(5L, 3L, 8L, 1L, 9L, 2L, 7L);
        double first = BenchmarkStatistics.calculateP95(values);
        double second = BenchmarkStatistics.calculateP95(values);
        double third = BenchmarkStatistics.calculateP95(values);
        assertEquals(first, second);
        assertEquals(second, third);
    }
}

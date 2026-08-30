package com.ecocode.benchmark;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Utility class for deterministic statistical calculations used by the
 * benchmark framework.
 *
 * <p>All methods are pure functions — they do not modify input data and
 * always produce the same output for the same input.
 *
 * <p>This class is not meant to be instantiated.
 */
public final class BenchmarkStatistics {

    private BenchmarkStatistics() {
        // Utility class — prevent instantiation.
    }

    // ──────────────────────────────────────────────────────────────────────
    // Median
    // ──────────────────────────────────────────────────────────────────────

    /**
     * Calculates the median of the given values.
     *
     * <p><b>Convention:</b>
     * <ul>
     *   <li>For an <em>odd</em> number of values the median is the middle
     *       element of the sorted list.</li>
     *   <li>For an <em>even</em> number of values the median is the
     *       arithmetic mean of the two middle elements.</li>
     * </ul>
     *
     * <p>The arithmetic mean of two {@code long} values is computed as
     * {@code (a / 2) + (b / 2) + ((a % 2 + b % 2) / 2)} to avoid
     * integer overflow.
     *
     * @param values list of measurements (must not be null or empty).
     * @return the median value.
     * @throws IllegalArgumentException if the list is null or empty.
     */
    public static double calculateMedian(List<Long> values) {
        if (values == null || values.isEmpty()) {
            throw new IllegalArgumentException("Cannot calculate median of an empty or null list.");
        }

        List<Long> sorted = new ArrayList<>(values);
        Collections.sort(sorted);

        int size = sorted.size();
        int mid = size / 2;

        if (size % 2 == 1) {
            // Odd count — return the exact middle value.
            return sorted.get(mid);
        } else {
            // Even count — return the average of the two middle values.
            // Use overflow-safe averaging.
            long a = sorted.get(mid - 1);
            long b = sorted.get(mid);
            return (a / 2.0) + (b / 2.0);
        }
    }

    // ──────────────────────────────────────────────────────────────────────
    // Percentile (P95)
    // ──────────────────────────────────────────────────────────────────────

    /**
     * Calculates the given percentile using the <b>nearest-rank method
     * (ceiling variant)</b>.
     *
     * <p><b>Algorithm (deterministic):</b>
     * <ol>
     *   <li>Sort the values in ascending order.</li>
     *   <li>Compute the ordinal rank:
     *       {@code rank = ceil(percentile / 100.0 * N)}, where {@code N}
     *       is the number of values.</li>
     *   <li>Clamp the rank to {@code [1, N]}.</li>
     *   <li>Return the value at index {@code rank - 1} (0-based).</li>
     * </ol>
     *
     * <p><b>Example — P95 of 20 values:</b><br>
     * {@code rank = ceil(0.95 * 20) = ceil(19.0) = 19} → value at index 18.
     *
     * <p><b>Example — P95 of 10 values:</b><br>
     * {@code rank = ceil(0.95 * 10) = ceil(9.5) = 10} → value at index 9
     * (the maximum).
     *
     * <p>This method is widely used (e.g., by Amazon, Wikipedia "percentile
     * rank") and guarantees that at least {@code percentile}% of the values
     * are ≤ the returned value.
     *
     * @param values     list of measurements (must not be null or empty).
     * @param percentile the desired percentile (0 &lt; percentile ≤ 100).
     * @return the percentile value.
     * @throws IllegalArgumentException if the list is null/empty or
     *                                  percentile is out of range.
     */
    public static double calculatePercentile(List<Long> values, double percentile) {
        if (values == null || values.isEmpty()) {
            throw new IllegalArgumentException(
                    "Cannot calculate percentile of an empty or null list.");
        }
        if (percentile <= 0 || percentile > 100) {
            throw new IllegalArgumentException(
                    "Percentile must be in (0, 100], but was: " + percentile);
        }

        List<Long> sorted = new ArrayList<>(values);
        Collections.sort(sorted);

        int n = sorted.size();

        // Nearest-rank (ceiling): rank = ceil(percentile/100 * n)
        int rank = (int) Math.ceil(percentile / 100.0 * n);

        // Clamp to valid range [1, n]
        rank = Math.max(1, Math.min(rank, n));

        return sorted.get(rank - 1);
    }

    /**
     * Convenience method for P95 calculation.
     *
     * @param values list of measurements (must not be null or empty).
     * @return the 95th-percentile value.
     */
    public static double calculateP95(List<Long> values) {
        return calculatePercentile(values, 95.0);
    }
}

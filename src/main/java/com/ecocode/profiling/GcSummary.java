package com.ecocode.profiling;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Immutable summary of Garbage Collection (GC) activity captured during JFR profiling.
 *
 * <p>Aggregates GC cycles and pauses from {@code jdk.GarbageCollection} and
 * {@code jdk.GCPhasePause} events. Tracks the total number of GC events,
 * cumulative pause time, longest single pause, and collector names.</p>
 *
 * <p><b>Legitimate Zero-GC Note:</b> Short benchmarks or lightweight workloads
 * with low memory allocation may complete without triggering a single garbage
 * collection cycle. A zero count is a normal, valid measurement and does not imply
 * GC was disabled or that the profiler failed.</p>
 */
public class GcSummary {

    private final int gcEventCount;
    private final double totalPauseDurationMillis;
    private final double longestPauseMillis;
    private final List<String> gcNames;

    /**
     * Constructs a GC summary record.
     *
     * @param gcEventCount              total count of GC events captured.
     * @param totalPauseDurationMillis  cumulative duration in milliseconds spent in GC pauses.
     * @param longestPauseMillis        duration in milliseconds of the longest individual pause.
     * @param gcNames                   distinct names of garbage collectors triggered.
     */
    public GcSummary(
            int gcEventCount,
            double totalPauseDurationMillis,
            double longestPauseMillis,
            List<String> gcNames) {
        this.gcEventCount = Math.max(0, gcEventCount);
        this.totalPauseDurationMillis = Math.max(0.0, totalPauseDurationMillis);
        this.longestPauseMillis = Math.max(0.0, longestPauseMillis);
        // Store an immutable copy so callers cannot modify profiling results
        // after the benchmark has completed.
        this.gcNames = gcNames != null
                ? Collections.unmodifiableList(new ArrayList<>(gcNames))
                : Collections.emptyList();
    }

    /** Total number of GC events recorded. */
    public int getGcEventCount() {
        return gcEventCount;
    }

    /** Cumulative duration of all GC pauses in milliseconds. */
    public double getTotalPauseDurationMillis() {
        return totalPauseDurationMillis;
    }

    /** Longest single GC pause observed in milliseconds. */
    public double getLongestPauseMillis() {
        return longestPauseMillis;
    }

    /** Unmodifiable list of distinct GC collector names triggered during execution. */
    public List<String> getGcNames() {
        return gcNames;
    }

    /** Indicates whether any GC activity was observed during the profiling run. */
    public boolean hasGCEvents() {
        return gcEventCount > 0;
    }
}

package com.ecocode.profiling;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Immutable summary of heap object allocations captured during JFR profiling.
 *
 * <p>Aggregates both TLAB-based and direct-heap allocation events recorded by JFR.
 * Provides totals and an ordered list of top allocating classes/call sites.</p>
 */
public class AllocationSummary {

    private final long totalAllocatedBytes;
    private final long totalAllocationEvents;
    private final List<AllocationSample> topAllocations;

    /**
     * Constructs an allocation summary.
     *
     * @param totalAllocatedBytes   sum of all allocated bytes in captured events.
     * @param totalAllocationEvents sum of all allocation events captured.
     * @param topAllocations        ranked list of allocation samples (will be copied immutably).
     */
    public AllocationSummary(
            long totalAllocatedBytes,
            long totalAllocationEvents,
            List<AllocationSample> topAllocations) {
        this.totalAllocatedBytes = Math.max(0, totalAllocatedBytes);
        this.totalAllocationEvents = Math.max(0, totalAllocationEvents);
        // Store an immutable copy so callers cannot modify profiling results
        // after the benchmark has completed.
        this.topAllocations = topAllocations != null
                ? Collections.unmodifiableList(new ArrayList<>(topAllocations))
                : Collections.emptyList();
    }

    /** Total bytes allocated across all captured allocation events. */
    public long getTotalAllocatedBytes() {
        return totalAllocatedBytes;
    }

    /** Total number of allocation events captured. */
    public long getTotalAllocationEvents() {
        return totalAllocationEvents;
    }

    /** Unmodifiable list of top allocation records, sorted by size descending. */
    public List<AllocationSample> getTopAllocations() {
        return topAllocations;
    }

    /**
     * Convenience method to convert total allocated bytes to human-readable megabytes.
     *
     * @return total allocated megabytes.
     */
    public double getTotalAllocatedMegabytes() {
        return totalAllocatedBytes / (1024.0 * 1024.0);
    }
}

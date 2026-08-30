package com.ecocode.profiling;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Immutable summary of thread activity observed during JFR profiling.
 *
 * <p>Tracks active threads observed via execution samples and thread lifecycle
 * events ({@code jdk.JavaThreadStatistics}, {@code jdk.ThreadStart}, etc.).
 * Maps each observed thread name to its captured execution sample count.</p>
 *
 * <p><b>Sparse Data Note:</b> For short workloads or single-threaded tasks,
 * thread events may be sparse. The data reflects actual JFR event observations
 * without assuming a fixed number of threads.</p>
 */
public class ThreadSummary {

    private final int threadCount;
    private final List<String> threadNames;
    private final Map<String, Long> threadSampleCounts;

    /**
     * Constructs a thread activity summary.
     *
     * @param threadCount        total count of distinct active threads observed.
     * @param threadNames        list of distinct thread names.
     * @param threadSampleCounts map of thread name to number of CPU samples recorded on that thread.
     */
    public ThreadSummary(
            int threadCount,
            List<String> threadNames,
            Map<String, Long> threadSampleCounts) {
        this.threadCount = Math.max(0, threadCount);
        // Store immutable copies so callers cannot mutate the profiling summary
        this.threadNames = threadNames != null
                ? Collections.unmodifiableList(new ArrayList<>(threadNames))
                : Collections.emptyList();
        this.threadSampleCounts = threadSampleCounts != null
                ? Collections.unmodifiableMap(new LinkedHashMap<>(threadSampleCounts))
                : Collections.emptyMap();
    }

    /** Total number of distinct active threads observed. */
    public int getThreadCount() {
        return threadCount;
    }

    /** Unmodifiable list of distinct thread names recorded. */
    public List<String> getThreadNames() {
        return threadNames;
    }

    /** Unmodifiable map from thread name to sample count. */
    public Map<String, Long> getThreadSampleCounts() {
        return threadSampleCounts;
    }
}

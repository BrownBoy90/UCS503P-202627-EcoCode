package com.ecocode.profiling;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Immutable structured result of a completed JFR profiling session.
 *
 * <p>Contains both the workload outcome (success, execution duration, failure details)
 * and deep runtime profiling evidence extracted from the Java Flight Recorder recording
 * (CPU hotspots, allocation metrics, GC pauses, and thread activity).</p>
 *
 * <p><b>Why Structured Results:</b> Storing typed, immutable profiling data structures
 * allows downstream EcoCode modules (such as M14 Evidence Engine) to programmatically
 * inspect, filter, and correlate profiling data with static code models, completely
 * avoiding error-prone string parsing of unstructured console logs.</p>
 */
public class ProfilingResult {

    private final String workloadName;
    private final Path recordingPath;
    private final boolean workloadSuccess;
    private final long durationMillis;
    private final String failureMessage;

    private final List<CpuHotspot> cpuHotspots;
    private final AllocationSummary allocationSummary;
    private final GcSummary gcSummary;
    private final ThreadSummary threadSummary;

    /**
     * Constructs an immutable profiling result.
     *
     * @param workloadName       label of the profiled workload.
     * @param recordingPath      path to the generated {@code .jfr} file.
     * @param workloadSuccess    {@code true} if the workload executed without error.
     * @param durationMillis     wall-clock execution duration in milliseconds.
     * @param failureMessage     error message if the workload failed, or {@code null}.
     * @param cpuHotspots        ranked list of CPU hotspot methods.
     * @param allocationSummary  heap allocation summary.
     * @param gcSummary          garbage collection activity summary.
     * @param threadSummary      thread execution activity summary.
     */
    public ProfilingResult(
            String workloadName,
            Path recordingPath,
            boolean workloadSuccess,
            long durationMillis,
            String failureMessage,
            List<CpuHotspot> cpuHotspots,
            AllocationSummary allocationSummary,
            GcSummary gcSummary,
            ThreadSummary threadSummary) {
        this.workloadName = workloadName != null ? workloadName : "UnnamedWorkload";
        this.recordingPath = recordingPath;
        this.workloadSuccess = workloadSuccess;
        this.durationMillis = Math.max(0, durationMillis);
        this.failureMessage = failureMessage;

        // Store immutable copies to guarantee result integrity
        this.cpuHotspots = cpuHotspots != null
                ? Collections.unmodifiableList(new ArrayList<>(cpuHotspots))
                : Collections.emptyList();
        this.allocationSummary = allocationSummary != null
                ? allocationSummary
                : new AllocationSummary(0, 0, Collections.emptyList());
        this.gcSummary = gcSummary != null
                ? gcSummary
                : new GcSummary(0, 0, 0, Collections.emptyList());
        this.threadSummary = threadSummary != null
                ? threadSummary
                : new ThreadSummary(0, Collections.emptyList(), Collections.emptyMap());
    }

    public String getWorkloadName() {
        return workloadName;
    }

    public Path getRecordingPath() {
        return recordingPath;
    }

    public boolean isWorkloadSuccess() {
        return workloadSuccess;
    }

    public long getDurationMillis() {
        return durationMillis;
    }

    public String getFailureMessage() {
        return failureMessage;
    }

    public List<CpuHotspot> getCpuHotspots() {
        return cpuHotspots;
    }

    public AllocationSummary getAllocationSummary() {
        return allocationSummary;
    }

    public GcSummary getGcSummary() {
        return gcSummary;
    }

    public ThreadSummary getThreadSummary() {
        return threadSummary;
    }

    /**
     * Formats the profiling results into a comprehensive, human-readable terminal report.
     *
     * @return multi-line formatted summary string.
     */
    public String toReport() {
        StringBuilder sb = new StringBuilder();

        sb.append("========================================\n");
        sb.append("      EcoCode M11 JFR Profiler Report   \n");
        sb.append("========================================\n");
        sb.append(String.format("Workload          : %s%n", workloadName));
        sb.append(String.format("Status            : %s%n", workloadSuccess ? "SUCCESS" : "FAILED"));
        if (!workloadSuccess && failureMessage != null) {
            sb.append(String.format("Failure Detail    : %s%n", failureMessage));
        }
        sb.append(String.format("Duration          : %d ms%n", durationMillis));
        sb.append(String.format("Recording File    : %s%n", recordingPath != null ? recordingPath : "None"));
        sb.append("\n");

        // ── CPU Hotspots ─────────────────────────────────────────────────────
        sb.append("## CPU Hotspots (Execution Sampling)\n");
        if (cpuHotspots.isEmpty()) {
            sb.append("  No CPU execution samples recorded (workload may have been too fast or idle).\n");
        } else {
            int rank = 1;
            for (CpuHotspot hotspot : cpuHotspots) {
                sb.append(String.format("  #%d [%5.1f%% | %4d samples] %s.%s (line %d)%n",
                        rank++,
                        hotspot.getPercentage(),
                        hotspot.getSampleCount(),
                        hotspot.getClassName(),
                        hotspot.getMethodName(),
                        hotspot.getLineNumber()));
            }
        }
        sb.append("\n");

        // ── Allocations ──────────────────────────────────────────────────────
        sb.append("## Memory Allocations (TLAB & Heap)\n");
        sb.append(String.format("  Total Allocated   : %.2f MB (%d events)%n",
                allocationSummary.getTotalAllocatedMegabytes(),
                allocationSummary.getTotalAllocationEvents()));
        if (allocationSummary.getTopAllocations().isEmpty()) {
            sb.append("  No object allocation events recorded.\n");
        } else {
            sb.append("  Top Allocating Sites:\n");
            int rank = 1;
            for (AllocationSample alloc : allocationSummary.getTopAllocations()) {
                sb.append(String.format("    #%d %.2f KB (%d calls) -> %s instantiated by %s.%s%n",
                        rank++,
                        alloc.getTotalBytes() / 1024.0,
                        alloc.getAllocationCount(),
                        alloc.getAllocatedClass(),
                        alloc.getCallerClass(),
                        alloc.getCallerMethod()));
            }
        }
        sb.append("\n");

        // ── GC Activity ──────────────────────────────────────────────────────
        sb.append("## Garbage Collection Activity\n");
        if (!gcSummary.hasGCEvents()) {
            sb.append("  No GC pauses occurred during this workload (normal for lightweight executions).\n");
        } else {
            sb.append(String.format("  GC Pause Events   : %d%n", gcSummary.getGcEventCount()));
            sb.append(String.format("  Total Pause Time  : %.2f ms%n", gcSummary.getTotalPauseDurationMillis()));
            sb.append(String.format("  Longest Pause     : %.2f ms%n", gcSummary.getLongestPauseMillis()));
            if (!gcSummary.getGcNames().isEmpty()) {
                sb.append(String.format("  Collectors Used   : %s%n", String.join(", ", gcSummary.getGcNames())));
            }
        }
        sb.append("\n");

        // ── Thread Activity ──────────────────────────────────────────────────
        sb.append("## Thread Activity\n");
        sb.append(String.format("  Active Threads    : %d%n", threadSummary.getThreadCount()));
        if (threadSummary.getThreadSampleCounts().isEmpty()) {
            sb.append("  No thread execution samples recorded.\n");
        } else {
            for (Map.Entry<String, Long> entry : threadSummary.getThreadSampleCounts().entrySet()) {
                sb.append(String.format("    Thread '%s' -> %d CPU samples%n", entry.getKey(), entry.getValue()));
            }
        }
        sb.append("========================================\n");

        return sb.toString();
    }
}

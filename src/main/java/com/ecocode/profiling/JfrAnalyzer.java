package com.ecocode.profiling;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import jdk.jfr.consumer.RecordedClass;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordedFrame;
import jdk.jfr.consumer.RecordedMethod;
import jdk.jfr.consumer.RecordedStackTrace;
import jdk.jfr.consumer.RecordedThread;
import jdk.jfr.consumer.RecordingFile;

/**
 * Analyzes completed {@code .jfr} recording files and converts raw JFR event streams
 * into structured, immutable runtime profiling metrics.
 *
 * <p>Java Flight Recorder is an event-based diagnostic engine built into the JVM.
 * This analyzer inspects specific event categories:</p>
 *
 * <ul>
 *   <li>{@code jdk.ExecutionSample} &amp; {@code jdk.NativeMethodSample}
 *       &rarr; CPU execution samples / method hotspots</li>
 *   <li>{@code jdk.ObjectAllocationInNewTLAB}
 *       &rarr; Object allocations causing new Thread Local Allocation Buffer allocation</li>
 *   <li>{@code jdk.ObjectAllocationOutsideTLAB}
 *       &rarr; Large object allocations allocated directly on the heap</li>
 *   <li>{@code jdk.GarbageCollection} &amp; {@code jdk.GCPhasePause}
 *       &rarr; Garbage collection pauses and collector invocations</li>
 *   <li>Thread events &amp; sample thread metadata
 *       &rarr; Active thread count and per-thread sample distribution</li>
 * </ul>
 *
 * <p><b>Method Mapping Note:</b> Where available, class name, method name,
 * method descriptor, and source line numbers are preserved in {@link CpuHotspot}
 * and {@link AllocationSample} objects so that EcoCode's M14 Evidence Engine can
 * map runtime hotspots directly to static {@code MethodInfo} / {@code ProjectModel} ASTs.</p>
 */
public class JfrAnalyzer {

    // Common JFR Event Identifier Strings
    public static final String EVENT_EXECUTION_SAMPLE = "jdk.ExecutionSample";
    public static final String EVENT_NATIVE_SAMPLE = "jdk.NativeMethodSample";
    public static final String EVENT_ALLOCATION_IN_NEW_TLAB = "jdk.ObjectAllocationInNewTLAB";
    public static final String EVENT_ALLOCATION_OUTSIDE_TLAB = "jdk.ObjectAllocationOutsideTLAB";
    public static final String EVENT_GARBAGE_COLLECTION = "jdk.GarbageCollection";
    public static final String EVENT_GC_PHASE_PAUSE = "jdk.GCPhasePause";
    public static final String EVENT_THREAD_START = "jdk.ThreadStart";

    /**
     * Parses and analyzes the specified {@code .jfr} recording file.
     *
     * @param recordingPath path to the recording file on disk.
     * @return structured {@link ProfilingResult} populated from the recording events.
     * @throws IllegalArgumentException if recordingPath is null.
     */
    public ProfilingResult analyze(Path recordingPath) {
        if (recordingPath == null) {
            throw new IllegalArgumentException("Recording path must not be null.");
        }

        if (!Files.exists(recordingPath)) {
            return new ProfilingResult(
                    "Unknown",
                    recordingPath,
                    false,
                    0,
                    "Recording file does not exist: " + recordingPath,
                    Collections.emptyList(),
                    new AllocationSummary(0, 0, Collections.emptyList()),
                    new GcSummary(0, 0, 0, Collections.emptyList()),
                    new ThreadSummary(0, Collections.emptyList(), Collections.emptyMap())
            );
        }

        // Temporary data structures for aggregating event streams
        Map<MethodKey, Long> cpuSampleMap = new HashMap<>();
        long totalCpuSamples = 0;

        Map<AllocationKey, AllocationAccumulator> allocationMap = new HashMap<>();
        long totalAllocatedBytes = 0;
        long totalAllocationEvents = 0;

        int gcEventCount = 0;
        double totalGcPauseMillis = 0.0;
        double longestGcPauseMillis = 0.0;
        Set<String> gcNames = new HashSet<>();

        Map<String, Long> threadSampleCounts = new HashMap<>();
        Set<String> allObservedThreads = new HashSet<>();

        // Read through JFR events sequentially using RecordingFile
        try (RecordingFile recordingFile = new RecordingFile(recordingPath)) {
            while (recordingFile.hasMoreEvents()) {
                RecordedEvent event = recordingFile.readEvent();
                String eventName = event.getEventType().getName();

                // Track thread identity from any event carrying thread context
                RecordedThread eventThread = event.getThread();
                if (eventThread != null) {
                    String name = eventThread.getJavaName() != null ? eventThread.getJavaName() : eventThread.getOSName();
                    if (name != null && !name.isBlank()) {
                        allObservedThreads.add(name);
                    }
                }

                // ── 1. CPU Execution Sampling ─────────────────────────────────
                // ExecutionSample events provide periodic stack samples that can be
                // aggregated to identify methods appearing frequently in CPU samples.
                if (EVENT_EXECUTION_SAMPLE.equals(eventName) || EVENT_NATIVE_SAMPLE.equals(eventName)) {
                    totalCpuSamples++;

                    if (eventThread != null) {
                        String threadName = eventThread.getJavaName() != null ? eventThread.getJavaName() : eventThread.getOSName();
                        if (threadName != null && !threadName.isBlank()) {
                            threadSampleCounts.merge(threadName, 1L, Long::sum);
                        }
                    }

                    RecordedStackTrace stackTrace = event.getStackTrace();
                    if (stackTrace != null && !stackTrace.getFrames().isEmpty()) {
                        RecordedFrame topFrame = stackTrace.getFrames().get(0);
                        RecordedMethod method = topFrame.getMethod();
                        if (method != null) {
                            RecordedClass clz = method.getType();
                            String className = clz != null ? clz.getName() : "UnknownClass";
                            String methodName = method.getName() != null ? method.getName() : "unknownMethod";
                            String descriptor = method.getDescriptor() != null ? method.getDescriptor() : "";
                            int lineNumber = topFrame.getLineNumber();

                            // Preserve runtime class/method identity so that M14 can later
                            // correlate this hotspot with the corresponding static MethodInfo.
                            MethodKey key = new MethodKey(className, methodName, descriptor, lineNumber);
                            cpuSampleMap.merge(key, 1L, Long::sum);
                        }
                    }
                }

                // ── 2. Memory Allocations (TLAB & Heap) ───────────────────────
                // Both in-TLAB and out-of-TLAB allocation events are captured to give
                // an accurate assessment of memory allocation hotspots.
                else if (EVENT_ALLOCATION_IN_NEW_TLAB.equals(eventName)
                        || EVENT_ALLOCATION_OUTSIDE_TLAB.equals(eventName)) {
                    totalAllocationEvents++;

                    String allocatedClass = "UnknownType";
                    if (event.hasField("objectClass")) {
                        RecordedClass clz = event.getValue("objectClass");
                        if (clz != null && clz.getName() != null) {
                            allocatedClass = clz.getName();
                        }
                    }

                    long bytes = 0;
                    if (event.hasField("tlabSize")) {
                        bytes = event.getLong("tlabSize");
                    } else if (event.hasField("allocationSize")) {
                        bytes = event.getLong("allocationSize");
                    }
                    totalAllocatedBytes += bytes;

                    String callerClass = "UnknownCaller";
                    String callerMethod = "unknownMethod";

                    RecordedStackTrace stackTrace = event.getStackTrace();
                    if (stackTrace != null && !stackTrace.getFrames().isEmpty()) {
                        RecordedFrame frame = stackTrace.getFrames().get(0);
                        RecordedMethod method = frame.getMethod();
                        if (method != null) {
                            RecordedClass clz = method.getType();
                            if (clz != null && clz.getName() != null) {
                                callerClass = clz.getName();
                            }
                            if (method.getName() != null) {
                                callerMethod = method.getName();
                            }
                        }
                    }

                    AllocationKey allocKey = new AllocationKey(allocatedClass, callerClass, callerMethod);
                    allocationMap.computeIfAbsent(allocKey, k -> new AllocationAccumulator(allocKey))
                            .add(bytes);
                }

                // ── 3. Garbage Collection Events ──────────────────────────────
                // GC pauses and events are recorded when the garbage collector runs.
                else if (EVENT_GARBAGE_COLLECTION.equals(eventName) || EVENT_GC_PHASE_PAUSE.equals(eventName)) {
                    gcEventCount++;

                    if (event.hasField("duration")) {
                        Duration duration = event.getDuration();
                        if (duration != null) {
                            double millis = duration.toNanos() / 1_000_000.0;
                            totalGcPauseMillis += millis;
                            if (millis > longestGcPauseMillis) {
                                longestGcPauseMillis = millis;
                            }
                        }
                    }

                    if (event.hasField("name")) {
                        String name = event.getString("name");
                        if (name != null && !name.isBlank()) {
                            gcNames.add(name);
                        }
                    }
                }

                // ── 4. Thread Lifecycle Events ────────────────────────────────
                else if (EVENT_THREAD_START.equals(eventName)) {
                    if (event.hasField("thread")) {
                        RecordedThread thread = event.getValue("thread");
                        if (thread != null && thread.getJavaName() != null) {
                            allObservedThreads.add(thread.getJavaName());
                        }
                    }
                }
            }
        } catch (IOException e) {
            return new ProfilingResult(
                    "Unknown",
                    recordingPath,
                    false,
                    0,
                    "Failed to read JFR recording: " + e.getMessage(),
                    Collections.emptyList(),
                    new AllocationSummary(0, 0, Collections.emptyList()),
                    new GcSummary(0, 0, 0, Collections.emptyList()),
                    new ThreadSummary(0, Collections.emptyList(), Collections.emptyMap())
            );
        }

        // ── Process CPU Hotspots ─────────────────────────────────────────────
        List<CpuHotspot> cpuHotspots = new ArrayList<>();
        for (Map.Entry<MethodKey, Long> entry : cpuSampleMap.entrySet()) {
            MethodKey key = entry.getKey();
            long count = entry.getValue();
            double percentage = totalCpuSamples > 0 ? (count * 100.0) / totalCpuSamples : 0.0;

            cpuHotspots.add(new CpuHotspot(
                    key.className,
                    key.methodName,
                    key.descriptor,
                    key.lineNumber,
                    count,
                    percentage
            ));
        }
        Collections.sort(cpuHotspots);

        // ── Process Allocations ──────────────────────────────────────────────
        List<AllocationSample> topAllocations = new ArrayList<>();
        for (AllocationAccumulator acc : allocationMap.values()) {
            topAllocations.add(new AllocationSample(
                    acc.key.allocatedClass,
                    acc.key.callerClass,
                    acc.key.callerMethod,
                    acc.totalBytes,
                    acc.count
            ));
        }
        Collections.sort(topAllocations);

        // ── Construct Structured Result Summaries ────────────────────────────
        AllocationSummary allocSummary = new AllocationSummary(
                totalAllocatedBytes,
                totalAllocationEvents,
                topAllocations
        );

        GcSummary gcSummary = new GcSummary(
                gcEventCount,
                totalGcPauseMillis,
                longestGcPauseMillis,
                new ArrayList<>(gcNames)
        );

        ThreadSummary threadSummary = new ThreadSummary(
                allObservedThreads.size(),
                new ArrayList<>(allObservedThreads),
                threadSampleCounts
        );

        return new ProfilingResult(
                "JFR Analysis",
                recordingPath,
                true,
                0,
                null,
                cpuHotspots,
                allocSummary,
                gcSummary,
                threadSummary
        );
    }

    // ── Internal Aggregation Helper Classes ──────────────────────────────────

    private static class MethodKey {
        final String className;
        final String methodName;
        final String descriptor;
        final int lineNumber;

        MethodKey(String className, String methodName, String descriptor, int lineNumber) {
            this.className = className;
            this.methodName = methodName;
            this.descriptor = descriptor;
            this.lineNumber = lineNumber;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            MethodKey methodKey = (MethodKey) o;
            return lineNumber == methodKey.lineNumber
                    && className.equals(methodKey.className)
                    && methodName.equals(methodKey.methodName)
                    && descriptor.equals(methodKey.descriptor);
        }

        @Override
        public int hashCode() {
            int result = className.hashCode();
            result = 31 * result + methodName.hashCode();
            result = 31 * result + descriptor.hashCode();
            result = 31 * result + lineNumber;
            return result;
        }
    }

    private static class AllocationKey {
        final String allocatedClass;
        final String callerClass;
        final String callerMethod;

        AllocationKey(String allocatedClass, String callerClass, String callerMethod) {
            this.allocatedClass = allocatedClass;
            this.callerClass = callerClass;
            this.callerMethod = callerMethod;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            AllocationKey that = (AllocationKey) o;
            return allocatedClass.equals(that.allocatedClass)
                    && callerClass.equals(that.callerClass)
                    && callerMethod.equals(that.callerMethod);
        }

        @Override
        public int hashCode() {
            int result = allocatedClass.hashCode();
            result = 31 * result + callerClass.hashCode();
            result = 31 * result + callerMethod.hashCode();
            return result;
        }
    }

    private static class AllocationAccumulator {
        final AllocationKey key;
        long totalBytes = 0;
        long count = 0;

        AllocationAccumulator(AllocationKey key) {
            this.key = key;
        }

        void add(long bytes) {
            this.totalBytes += bytes;
            this.count++;
        }
    }
}

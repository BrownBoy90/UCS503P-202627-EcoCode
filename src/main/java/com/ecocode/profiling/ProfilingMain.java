package com.ecocode.profiling;

import com.ecocode.benchmark.BenchmarkWorkload;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * ProfilingMain — demonstration driver for the M11 Java Flight Recorder (JFR) Runtime Profiler.
 *
 * <p>This class follows the standard EcoCode milestone demo pattern established in
 * {@link com.ecocode.build.M8TestMain}, {@link com.ecocode.build.M9TestMain}, and
 * {@link com.ecocode.benchmark.BenchmarkMain}: it runs a self-contained demonstration
 * and prints a structured, human-readable terminal report.</p>
 *
 * <p><b>Demonstration Workload Flow:</b></p>
 * <pre>
 *   CPU-intensive work (Recursive computation &amp; sorting)
 *           &darr;
 *   Object allocations (Heap data structures &amp; strings)
 *           &darr;
 *   Multi-threaded activity (Parallel task execution)
 *           &darr;
 *   Garbage collection triggers (Heap memory pressure)
 *           &darr;
 *   JFR Recording Stop &amp; Analysis
 * </pre>
 *
 * <p><i>Note:</i> This synthetic workload is intentionally designed for demonstration and
 * verification purposes so it executes reliably across all environments without external
 * dependencies. In production, any real benchmark or {@link com.ecocode.build.BuildExecutor}
 * call can be wrapped in a {@link BenchmarkWorkload} lambda for JFR profiling.</p>
 *
 * <p>Usage:
 * <pre>
 *   ./gradlew runM11Test
 * </pre>
 * </p>
 */
public class ProfilingMain {

    public static void main(String[] args) {

        System.out.println();
        System.out.println("========================================");
        System.out.println("     EcoCode M11 JFR Runtime Profiler   ");
        System.out.println("========================================");
        System.out.println();

        // ── 1. Define a Multi-Activity Synthetic Workload ───────────────────
        // Combines CPU computation, object allocations, multi-threading, and GC
        // pressure so JFR has observable events in all four categories.
        BenchmarkWorkload demonstrationWorkload = () -> {
            // Stage A: CPU-Intensive Work (Fibonacci & Array Sorts)
            for (int i = 0; i < 50; i++) {
                computeFibonacci(28);
                performSorting(5_000);
            }

            // Stage B: Object Allocations & Heap Pressure
            List<byte[]> memoryChunks = new ArrayList<>();
            for (int i = 0; i < 200; i++) {
                memoryChunks.add(new byte[64 * 1024]); // 64 KB chunks in TLAB/heap
            }

            // Stage C: Multi-Threaded Activity
            ExecutorService executor = Executors.newFixedThreadPool(2);
            try {
                List<Callable<Void>> tasks = Arrays.asList(
                        () -> { computeFibonacci(26); return null; },
                        () -> { computeFibonacci(26); return null; }
                );
                executor.invokeAll(tasks);
            } finally {
                executor.shutdown();
            }

            // Stage D: Induce GC cycle to verify GC event extraction
            memoryChunks.clear();
            System.gc();

            return true;
        };

        // ── 2. Configure the JFR Profiler ────────────────────────────────────
        JfrConfig config = new JfrConfig(
                demonstrationWorkload,
                "Demo Synthetic Workload (CPU + Allocations + Threads + GC)",
                10L, // 10 ms sample interval
                JfrConfig.DEFAULT_OUTPUT_DIRECTORY,
                true,
                true,
                true,
                true
        );

        System.out.println("Workload        : " + config.getWorkloadName());
        System.out.println("Sample Interval : " + config.getSamplingIntervalMillis() + " ms");
        System.out.println("Output Directory: " + config.getOutputDirectory());
        System.out.println("\nStarting JFR profiling session...\n");

        // ── 3. Run Profiling Session ─────────────────────────────────────────
        JfrProfiler profiler = new JfrProfiler();
        ProfilingResult result = profiler.profile(config);

        // ── 4. Print Structured Report ───────────────────────────────────────
        System.out.println(result.toReport());

        // ── 5. Integration Notes ─────────────────────────────────────────────
        System.out.println("----------------------------------------------------------------");
        System.out.println("M10 / M9 Pipeline Integration Note:");
        System.out.println("To profile an M10 benchmark workload or an M9 Docker execution:");
        System.out.println();
        System.out.println("  BenchmarkWorkload workload = () -> {");
        System.out.println("      ExecutionResult r = dockerExecutor.execute(path, options);");
        System.out.println("      return r.isSuccess();");
        System.out.println("  };");
        System.out.println("  ProfilingResult profResult = jfrProfiler.profile(workload, \"Docker Build\");");
        System.out.println("----------------------------------------------------------------");
    }

    private static long computeFibonacci(int n) {
        if (n <= 1) return n;
        return computeFibonacci(n - 1) + computeFibonacci(n - 2);
    }

    private static void performSorting(int size) {
        int[] arr = new int[size];
        for (int i = 0; i < size; i++) {
            arr[i] = (int) (Math.random() * size);
        }
        Arrays.sort(arr);
    }
}

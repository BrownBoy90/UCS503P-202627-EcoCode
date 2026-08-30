package com.ecocode.profiling;

import com.ecocode.benchmark.BenchmarkWorkload;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import jdk.jfr.Recording;

/**
 * Controls the Java Flight Recorder (JFR) lifecycle around a benchmark workload.
 *
 * <p><b>Why Java Flight Recorder:</b> JFR is an industrial-grade, low-overhead
 * profiling and event tracing framework integrated directly into the Java Virtual
 * Machine. Because it operates within the JVM runtime, it provides accurate CPU
 * execution samples, memory allocation traces, garbage collection metrics, and
 * thread states without requiring external third-party native agents.</p>
 *
 * <p><b>JFR Recording Lifecycle:</b></p>
 * <ol>
 *   <li><b>Create:</b> Instantiate {@link jdk.jfr.Recording}.</li>
 *   <li><b>Configure:</b> Enable event categories (CPU, allocations, GC, threads)
 *       and set sampling rates based on {@link JfrConfig}.</li>
 *   <li><b>Start:</b> Begin capturing JVM events.</li>
 *   <li><b>Execute Workload:</b> Run {@link BenchmarkWorkload#execute()} within
 *       the measurement window.</li>
 *   <li><b>Stop:</b> Halt event capture.</li>
 *   <li><b>Dump:</b> Persist the recorded event stream to a {@code .jfr} file.</li>
 *   <li><b>Analyze:</b> Delegate to {@link JfrAnalyzer} to extract structured metrics.</li>
 *   <li><b>Close:</b> Release JVM recording resources safely in a {@code finally} block.</li>
 * </ol>
 *
 * <p><b>Safe Resource Cleanup:</b> The profiler guarantees that active recordings
 * are stopped and closed even if the target workload throws an unhandled exception
 * or returns failure, preventing orphaned recording sessions.</p>
 */
public class JfrProfiler {

    private final JfrAnalyzer analyzer;

    public JfrProfiler() {
        this(new JfrAnalyzer());
    }

    public JfrProfiler(JfrAnalyzer analyzer) {
        this.analyzer = analyzer != null ? analyzer : new JfrAnalyzer();
    }

    /**
     * Profiles a workload using default configuration settings.
     *
     * @param workload     the workload to execute and profile.
     * @param workloadName a human-readable identifier for the workload.
     * @return structured {@link ProfilingResult}.
     */
    public ProfilingResult profile(BenchmarkWorkload workload, String workloadName) {
        return profile(new JfrConfig(workload, workloadName));
    }

    /**
     * Profiles a workload using the provided custom configuration.
     *
     * @param config the JFR configuration specifying settings and workload.
     * @return structured {@link ProfilingResult}.
     * @throws IllegalArgumentException if config is null.
     */
    public ProfilingResult profile(JfrConfig config) {
        if (config == null) {
            throw new IllegalArgumentException("JfrConfig must not be null.");
        }

        BenchmarkWorkload workload = config.getWorkload();
        String workloadName = config.getWorkloadName();
        Path outputDir = config.getOutputDirectory();

        // Ensure output directory exists before creating recording artifacts
        try {
            Files.createDirectories(outputDir);
        } catch (IOException e) {
            return new ProfilingResult(
                    workloadName,
                    null,
                    false,
                    0,
                    "Failed to create profiling output directory: " + e.getMessage(),
                    null,
                    null,
                    null,
                    null
            );
        }

        String safeFileName = workloadName.replaceAll("[^a-zA-Z0-9.-]", "_");
        Path recordingFile = outputDir.resolve(
                String.format("recording-%s-%d.jfr", safeFileName, System.currentTimeMillis()));

        Recording recording = new Recording();
        boolean workloadSuccess = false;
        long durationMillis = 0;
        String failureMessage = null;

        try {
            // ── Step 1: Configure JFR Events ─────────────────────────────────
            configureRecording(recording, config);

            // ── Step 2: Start Recording ──────────────────────────────────────
            recording.start();

            // ── Step 3: Execute Workload ─────────────────────────────────────
            long startNanos = System.nanoTime();
            try {
                workloadSuccess = workload.execute();
                if (!workloadSuccess) {
                    failureMessage = "Workload execution returned false.";
                }
            } catch (Exception e) {
                workloadSuccess = false;
                failureMessage = e.getClass().getSimpleName() + ": " + e.getMessage();
            } finally {
                durationMillis = (System.nanoTime() - startNanos) / 1_000_000;
            }

            // ── Step 4: Stop Recording & Dump File ───────────────────────────
            recording.stop();
            recording.dump(recordingFile);

        } catch (Exception e) {
            if (failureMessage == null) {
                failureMessage = "JFR profiling failure: " + e.getMessage();
            }
        } finally {
            // Guarantee recording is released and closed to prevent JVM leaks
            try {
                recording.close();
            } catch (Exception ignored) {
                // Best effort cleanup
            }
        }

        // ── Step 5: Analyze Recording ────────────────────────────────────────
        ProfilingResult analysisResult;
        if (Files.exists(recordingFile)) {
            analysisResult = analyzer.analyze(recordingFile);
        } else {
            analysisResult = new ProfilingResult(
                    workloadName,
                    recordingFile,
                    workloadSuccess,
                    durationMillis,
                    failureMessage != null ? failureMessage : "Recording file was not created.",
                    null,
                    null,
                    null,
                    null
            );
        }

        // Return a combined result retaining workload execution status and parsed JFR metrics
        return new ProfilingResult(
                workloadName,
                recordingFile,
                workloadSuccess,
                durationMillis,
                failureMessage != null ? failureMessage : analysisResult.getFailureMessage(),
                analysisResult.getCpuHotspots(),
                analysisResult.getAllocationSummary(),
                analysisResult.getGcSummary(),
                analysisResult.getThreadSummary()
        );
    }

    /**
     * Enables and configures JFR event settings based on the supplied configuration.
     */
    private void configureRecording(Recording recording, JfrConfig config) {
        Duration sampleInterval = Duration.ofMillis(config.getSamplingIntervalMillis());

        if (config.isEnableCpuProfiling()) {
            recording.enable(JfrAnalyzer.EVENT_EXECUTION_SAMPLE).withPeriod(sampleInterval);
            recording.enable(JfrAnalyzer.EVENT_NATIVE_SAMPLE).withPeriod(sampleInterval);
        }

        if (config.isEnableAllocationProfiling()) {
            recording.enable(JfrAnalyzer.EVENT_ALLOCATION_IN_NEW_TLAB);
            recording.enable(JfrAnalyzer.EVENT_ALLOCATION_OUTSIDE_TLAB);
        }

        if (config.isEnableGcProfiling()) {
            recording.enable(JfrAnalyzer.EVENT_GARBAGE_COLLECTION);
            recording.enable(JfrAnalyzer.EVENT_GC_PHASE_PAUSE);
        }

        if (config.isEnableThreadProfiling()) {
            recording.enable(JfrAnalyzer.EVENT_THREAD_START);
            recording.enable("jdk.JavaThreadStatistics").withPeriod(Duration.ofMillis(100));
        }
    }
}

package com.ecocode.profiling;

import com.ecocode.benchmark.BenchmarkWorkload;
import java.nio.file.Path;

/**
 * Immutable configuration for a Java Flight Recorder (JFR) profiling session.
 *
 * <p>Specifies the target {@link BenchmarkWorkload} to execute and profile,
 * the execution sampling interval for CPU hotspots, the directory for dumping
 * {@code .jfr} recordings, and feature flags to enable or disable specific
 * event categories (CPU, allocations, GC, threads).</p>
 *
 * <p>Validation is performed eagerly in the constructor to fail fast before
 * any recording or workload resources are allocated.</p>
 */
public class JfrConfig {

    public static final long DEFAULT_SAMPLING_INTERVAL_MILLIS = 10L;
    public static final Path DEFAULT_OUTPUT_DIRECTORY = Path.of("build", "profiling");

    private final BenchmarkWorkload workload;
    private final String workloadName;
    private final long samplingIntervalMillis;
    private final Path outputDirectory;
    private final boolean enableCpuProfiling;
    private final boolean enableAllocationProfiling;
    private final boolean enableGcProfiling;
    private final boolean enableThreadProfiling;

    /**
     * Creates a new JFR profiling configuration with default settings (10ms sample rate,
     * default output directory, and all profiling event categories enabled).
     *
     * @param workload     the workload to execute and profile (must not be null).
     * @param workloadName a human-readable identifier for the workload (must not be null or blank).
     * @throws IllegalArgumentException if workload is null or workloadName is blank.
     */
    public JfrConfig(BenchmarkWorkload workload, String workloadName) {
        this(
                workload,
                workloadName,
                DEFAULT_SAMPLING_INTERVAL_MILLIS,
                DEFAULT_OUTPUT_DIRECTORY,
                true,
                true,
                true,
                true
        );
    }

    /**
     * Creates a fully customized JFR profiling configuration.
     *
     * @param workload                  the workload to execute and profile (must not be null).
     * @param workloadName              human-readable label for reporting (must not be null or blank).
     * @param samplingIntervalMillis    execution sample interval in milliseconds (must be &gt;= 1).
     * @param outputDirectory           directory where {@code .jfr} recordings will be saved (must not be null).
     * @param enableCpuProfiling        flag to enable CPU execution sample events.
     * @param enableAllocationProfiling flag to enable TLAB and non-TLAB object allocation events.
     * @param enableGcProfiling         flag to enable GC pause and collector events.
     * @param enableThreadProfiling     flag to enable thread activity and state events.
     * @throws IllegalArgumentException if any validation rule is violated.
     */
    public JfrConfig(
            BenchmarkWorkload workload,
            String workloadName,
            long samplingIntervalMillis,
            Path outputDirectory,
            boolean enableCpuProfiling,
            boolean enableAllocationProfiling,
            boolean enableGcProfiling,
            boolean enableThreadProfiling) {
        if (workload == null) {
            throw new IllegalArgumentException("BenchmarkWorkload must not be null.");
        }
        if (workloadName == null || workloadName.isBlank()) {
            throw new IllegalArgumentException("Workload name must not be null or blank.");
        }
        if (samplingIntervalMillis < 1) {
            throw new IllegalArgumentException(
                    "Sampling interval must be >= 1 ms, but was: " + samplingIntervalMillis);
        }
        if (outputDirectory == null) {
            throw new IllegalArgumentException("Output directory must not be null.");
        }

        this.workload = workload;
        this.workloadName = workloadName;
        this.samplingIntervalMillis = samplingIntervalMillis;
        this.outputDirectory = outputDirectory;
        this.enableCpuProfiling = enableCpuProfiling;
        this.enableAllocationProfiling = enableAllocationProfiling;
        this.enableGcProfiling = enableGcProfiling;
        this.enableThreadProfiling = enableThreadProfiling;
    }

    public BenchmarkWorkload getWorkload() {
        return workload;
    }

    public String getWorkloadName() {
        return workloadName;
    }

    public long getSamplingIntervalMillis() {
        return samplingIntervalMillis;
    }

    public Path getOutputDirectory() {
        return outputDirectory;
    }

    public boolean isEnableCpuProfiling() {
        return enableCpuProfiling;
    }

    public boolean isEnableAllocationProfiling() {
        return enableAllocationProfiling;
    }

    public boolean isEnableGcProfiling() {
        return enableGcProfiling;
    }

    public boolean isEnableThreadProfiling() {
        return enableThreadProfiling;
    }
}

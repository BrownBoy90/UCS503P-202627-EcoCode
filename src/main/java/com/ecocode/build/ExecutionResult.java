package com.ecocode.build;

import java.nio.file.Path;

/**
 * Result returned by a BuildExecutor after running a target project.
 */
public class ExecutionResult {

    private final boolean success;
    private final int exitCode;
    private final long durationMillis;
    private final String rawOutput;
    private final Path testResultsDirectory;
    private final boolean timedOut;

    public ExecutionResult(
            boolean success,
            int exitCode,
            long durationMillis,
            String rawOutput,
            Path testResultsDirectory,
            boolean timedOut) {
        this.success = success;
        this.exitCode = exitCode;
        this.durationMillis = durationMillis;
        this.rawOutput = rawOutput;
        this.testResultsDirectory = testResultsDirectory;
        this.timedOut = timedOut;
    }

    public boolean isSuccess() {
        return success;
    }

    public int getExitCode() {
        return exitCode;
    }

    public long getDurationMillis() {
        return durationMillis;
    }

    public String getRawOutput() {
        return rawOutput;
    }

    public Path getTestResultsDirectory() {
        return testResultsDirectory;
    }

    public boolean isTimedOut() {
        return timedOut;
    }
}

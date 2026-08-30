package com.ecocode.build;

public class BuildResult {

    private final boolean success;
    private final int testsRun;
    private final int testsPassed;
    private final int testsFailed;
    private final long durationMillis;
    private final String rawOutput;

    public BuildResult(
            boolean success,
            int testsRun,
            int testsPassed,
            int testsFailed,
            long durationMillis,
            String rawOutput) {

        this.success = success;
        this.testsRun = testsRun;
        this.testsPassed = testsPassed;
        this.testsFailed = testsFailed;
        this.durationMillis = durationMillis;
        this.rawOutput = rawOutput;
    }

    public boolean isSuccess() {
        return success;
    }

    public int getTestsRun() {
        return testsRun;
    }

    public int getTestsPassed() {
        return testsPassed;
    }

    public int getTestsFailed() {
        return testsFailed;
    }

    public long getDurationMillis() {
        return durationMillis;
    }

    public String getRawOutput() {
        return rawOutput;
    }
}
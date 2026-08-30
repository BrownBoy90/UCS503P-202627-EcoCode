package com.ecocode.build;

import java.nio.file.Path;

/**
 * BuildEngine — the core build and test execution engine for EcoCode.
 *
 * <p>Supports both isolated containerized execution via Docker (M9)
 * and direct host execution (M8 fallback).
 */
public class BuildEngine {

    private final ExecutionMode defaultMode;
    private final ExecutionOptions defaultOptions;

    public BuildEngine() {
        this(ExecutionMode.DOCKER, new ExecutionOptions());
    }

    public BuildEngine(ExecutionMode defaultMode) {
        this(defaultMode, new ExecutionOptions());
    }

    public BuildEngine(ExecutionMode defaultMode, ExecutionOptions defaultOptions) {
        this.defaultMode = defaultMode;
        this.defaultOptions = defaultOptions;
    }

    /**
     * Primary entry point preserving existing M8 public API.
     * Executes the target project using the default execution mode.
     */
    public BuildResult runBuild(Path projectPath) {
        return runBuild(projectPath, this.defaultMode, this.defaultOptions);
    }

    /**
     * Executes the target project with the specified execution mode.
     */
    public BuildResult runBuild(Path projectPath, ExecutionMode mode) {
        return runBuild(projectPath, mode, this.defaultOptions);
    }

    /**
     * Executes the target project with the specified execution mode and options.
     */
    public BuildResult runBuild(Path projectPath, ExecutionMode mode, ExecutionOptions options) {
        BuildExecutor executor;
        if (mode == ExecutionMode.DOCKER) {
            DockerBuildExecutor dockerExecutor = new DockerBuildExecutor();
            if (!dockerExecutor.isDockerAvailable()) {
                System.out.println("Docker not available. Falling back to local execution.");
                executor = new LocalBuildExecutor();
            } else {
                executor = dockerExecutor;
            }
        } else {
            executor = new LocalBuildExecutor();
        }

        ExecutionResult execResult = executor.execute(projectPath, options);

        if (execResult.getTestResultsDirectory() != null) {
            GradleTestResultParser parser = new GradleTestResultParser();
            return parser.parse(
                    execResult.getTestResultsDirectory(),
                    execResult.isSuccess(),
                    execResult.getDurationMillis(),
                    execResult.getRawOutput()
            );
        } else {
            return new BuildResult(
                    execResult.isSuccess(),
                    0,
                    0,
                    0,
                    execResult.getDurationMillis(),
                    execResult.getRawOutput()
            );
        }
    }
}
package com.ecocode.build;

import java.nio.file.Path;

/**
 * Common contract for building and testing target projects (Local or Docker).
 */
public interface BuildExecutor {

    /**
     * Executes the target project's build and tests with the specified options.
     *
     * @param projectPath Path to the target project on the host system.
     * @param options Execution constraints (timeout, CPU/memory limits, etc.).
     * @return ExecutionResult containing status, duration, output, and test XML path.
     */
    ExecutionResult execute(Path projectPath, ExecutionOptions options);
}

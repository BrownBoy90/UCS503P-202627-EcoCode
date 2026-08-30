package com.ecocode.benchmark;

/**
 * Represents a single unit of work to be benchmarked.
 *
 * <p>This is a functional interface so it can be implemented with a lambda,
 * method reference, or a full class. The workload is intentionally generic —
 * it is not tied to a specific execution type. Possible workloads include:
 * <ul>
 *   <li>A JUnit benchmark or microbenchmark</li>
 *   <li>A Java method invocation</li>
 *   <li>An HTTP endpoint call</li>
 *   <li>A {@link com.ecocode.build.BuildExecutor} execution (M8/M9)</li>
 * </ul>
 *
 * <p>Implementations should perform their work and return {@code true} on
 * success or {@code false} on failure. Throwing an exception is also treated
 * as a failure by {@link BenchmarkManager}.
 */
@FunctionalInterface
public interface BenchmarkWorkload {

    /**
     * Executes the workload once.
     *
     * @return {@code true} if the execution succeeded, {@code false} otherwise.
     * @throws Exception if the workload encounters an unrecoverable error.
     */
    boolean execute() throws Exception;
}

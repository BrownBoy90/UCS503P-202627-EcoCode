package com.ecocode.build;

/**
 * Configuration options for target build execution, including sandbox constraints.
 */
public class ExecutionOptions {

    public static final String DEFAULT_DOCKER_IMAGE = "eclipse-temurin:21-alpine";
    public static final int DEFAULT_TIMEOUT_SECONDS = 180;
    public static final String DEFAULT_CPU_LIMIT = "1.0";
    public static final String DEFAULT_MEMORY_LIMIT = "768m";

    private final int timeoutSeconds;
    private final String cpuLimit;
    private final String memoryLimit;
    private final String dockerImage;

    public ExecutionOptions() {
        this(DEFAULT_TIMEOUT_SECONDS, DEFAULT_CPU_LIMIT, DEFAULT_MEMORY_LIMIT, DEFAULT_DOCKER_IMAGE);
    }

    public ExecutionOptions(int timeoutSeconds, String cpuLimit, String memoryLimit, String dockerImage) {
        this.timeoutSeconds = timeoutSeconds;
        this.cpuLimit = cpuLimit;
        this.memoryLimit = memoryLimit;
        this.dockerImage = dockerImage;
    }

    public int getTimeoutSeconds() {
        return timeoutSeconds;
    }

    public String getCpuLimit() {
        return cpuLimit;
    }

    public String getMemoryLimit() {
        return memoryLimit;
    }

    public String getDockerImage() {
        return dockerImage;
    }
}

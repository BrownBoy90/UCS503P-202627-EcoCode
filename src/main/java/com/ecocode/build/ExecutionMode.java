package com.ecocode.build;

/**
 * ExecutionMode determines whether the target build runs directly on the
 * host operating system or in an isolated Docker container.
 */
public enum ExecutionMode {
    LOCAL,
    DOCKER
}

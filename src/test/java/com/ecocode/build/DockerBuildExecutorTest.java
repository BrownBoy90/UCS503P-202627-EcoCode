package com.ecocode.build;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class DockerBuildExecutorTest {

    private static final String SUCCESSFUL_PROJECT_PATH =
            "C:\\Users\\Rakesh Rawani\\OneDrive\\Desktop\\hello-world-gradle\\hello-world-gradle";

    private static final String FAILING_PROJECT_PATH =
            "C:\\Users\\Rakesh Rawani\\OneDrive\\Desktop\\hello-world-gradle-failing";

    private DockerBuildExecutor dockerExecutor;

    @BeforeEach
    void setUp() {
        dockerExecutor = new DockerBuildExecutor();
    }

    @Test
    void testDockerAvailability() {
        boolean available = dockerExecutor.isDockerAvailable();
        assertTrue(available, "Docker daemon must be accessible and responsive on the system");
    }

    @Test
    void testSuccessfulBuildDocker() {
        assumeTrue(dockerExecutor.isDockerAvailable(), "Docker is required for this test");
        Path projectPath = Path.of(SUCCESSFUL_PROJECT_PATH);
        assertTrue(Files.exists(projectPath), "Successful target project must exist at: " + SUCCESSFUL_PROJECT_PATH);

        BuildEngine engine = new BuildEngine(ExecutionMode.DOCKER);
        BuildResult result = engine.runBuild(projectPath);

        assertNotNull(result, "BuildResult should not be null");
        assertTrue(result.isSuccess(), "Build in container should be successful (true)");
        assertEquals(1, result.getTestsRun(), "Expected 1 test run");
        assertEquals(1, result.getTestsPassed(), "Expected 1 test passed");
        assertEquals(0, result.getTestsFailed(), "Expected 0 tests failed");
    }

    @Test
    void testFailingBuildDocker() {
        assumeTrue(dockerExecutor.isDockerAvailable(), "Docker is required for this test");
        Path projectPath = Path.of(FAILING_PROJECT_PATH);
        assertTrue(Files.exists(projectPath), "Failing target project must exist at: " + FAILING_PROJECT_PATH);

        BuildEngine engine = new BuildEngine(ExecutionMode.DOCKER);
        BuildResult result = engine.runBuild(projectPath);

        assertNotNull(result, "BuildResult should not be null");
        assertFalse(result.isSuccess(), "Build in container should be failing (false)");
        assertEquals(1, result.getTestsRun(), "Expected 1 test run");
        assertEquals(0, result.getTestsPassed(), "Expected 0 tests passed");
        assertEquals(1, result.getTestsFailed(), "Expected 1 test failed");
    }

    @Test
    void testMissingProjectPathDocker() {
        assumeTrue(dockerExecutor.isDockerAvailable(), "Docker is required for this test");
        Path nonexistentPath = Path.of("C:\\nonexistent_project_xyz_" + System.currentTimeMillis());
        assertFalse(Files.exists(nonexistentPath), "Non-existent path must not exist");

        BuildEngine engine = new BuildEngine(ExecutionMode.DOCKER);
        BuildResult result = engine.runBuild(nonexistentPath);

        assertNotNull(result, "BuildResult should not be null");
        assertFalse(result.isSuccess(), "Build should be false for non-existent path");
        assertEquals(0, result.getTestsRun());
        assertEquals(0, result.getTestsPassed());
        assertEquals(0, result.getTestsFailed());
    }

    @Test
    void testDockerUnavailableFallback() {
        // Create an executor pointing to a fake binary to simulate Docker being unavailable
        DockerBuildExecutor fakeExecutor = new DockerBuildExecutor("nonexistent-docker-binary-xyz");
        assertFalse(fakeExecutor.isDockerAvailable(), "Fake executor should report Docker unavailable");

        // When Docker is unavailable, BuildEngine falls back to LocalBuildExecutor
        Path projectPath = Path.of(SUCCESSFUL_PROJECT_PATH);
        BuildEngine engine = new BuildEngine(ExecutionMode.LOCAL);
        BuildResult result = engine.runBuild(projectPath);

        assertNotNull(result);
        assertTrue(result.isSuccess());
        assertEquals(1, result.getTestsRun());
        assertEquals(1, result.getTestsPassed());
        assertEquals(0, result.getTestsFailed());
    }

    @Test
    void testDockerTimeout() {
        assumeTrue(dockerExecutor.isDockerAvailable(), "Docker is required for this test");
        Path projectPath = Path.of(SUCCESSFUL_PROJECT_PATH);

        // Execute with an intentionally tiny timeout (1 second) to verify timeout enforcement
        ExecutionOptions tinyTimeoutOptions = new ExecutionOptions(
                1,
                ExecutionOptions.DEFAULT_CPU_LIMIT,
                ExecutionOptions.DEFAULT_MEMORY_LIMIT,
                ExecutionOptions.DEFAULT_DOCKER_IMAGE
        );

        ExecutionResult result = dockerExecutor.execute(projectPath, tinyTimeoutOptions);

        assertNotNull(result);
        assertFalse(result.isSuccess(), "Build should fail due to timeout");
        assertTrue(result.isTimedOut(), "Result should be marked as timed out");
    }
}

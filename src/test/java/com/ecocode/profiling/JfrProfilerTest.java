package com.ecocode.profiling;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ecocode.benchmark.BenchmarkWorkload;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Automated tests for {@link JfrProfiler} lifecycle and error handling.
 */
public class JfrProfilerTest {

    private Path tempDir;
    private JfrProfiler profiler;

    @BeforeEach
    void setUp() throws IOException {
        tempDir = Files.createTempDirectory("ecocode-jfr-test-");
        profiler = new JfrProfiler();
    }

    @AfterEach
    void tearDown() throws IOException {
        if (tempDir != null && Files.exists(tempDir)) {
            Files.walk(tempDir)
                    .sorted(Comparator.reverseOrder())
                    .forEach(path -> {
                        try {
                            Files.deleteIfExists(path);
                        } catch (IOException ignored) {}
                    });
        }
    }

    @Test
    void testConfigValidation() {
        BenchmarkWorkload dummyWorkload = () -> true;

        // Null workload
        assertThrows(IllegalArgumentException.class, () ->
                new JfrConfig(null, "Test")
        );

        // Blank name
        assertThrows(IllegalArgumentException.class, () ->
                new JfrConfig(dummyWorkload, "  ")
        );

        // Zero / negative sampling interval
        assertThrows(IllegalArgumentException.class, () ->
                new JfrConfig(dummyWorkload, "Test", 0, tempDir, true, true, true, true)
        );

        // Null output directory
        assertThrows(IllegalArgumentException.class, () ->
                new JfrConfig(dummyWorkload, "Test", 10, null, true, true, true, true)
        );
    }

    @Test
    void testSuccessfulProfilingLifecycle() {
        // Use a short synthetic workload so the test creates a real JFR recording
        // without making the test suite unnecessarily slow.
        BenchmarkWorkload workload = () -> {
            long sum = 0;
            for (int i = 0; i < 50_000; i++) {
                sum += i;
            }
            return sum > 0;
        };

        JfrConfig config = new JfrConfig(
                workload,
                "LifecycleTestWorkload",
                5L,
                tempDir,
                true,
                true,
                true,
                true
        );

        ProfilingResult result = profiler.profile(config);

        assertNotNull(result);
        assertTrue(result.isWorkloadSuccess());
        assertEquals("LifecycleTestWorkload", result.getWorkloadName());
        assertNotNull(result.getRecordingPath());
        assertTrue(Files.exists(result.getRecordingPath()), "Recording file must exist on disk");
        assertTrue(result.getDurationMillis() >= 0);
    }

    @Test
    void testWorkloadReturningFalse() {
        BenchmarkWorkload failingWorkload = () -> false;

        JfrConfig config = new JfrConfig(failingWorkload, "FailingWorkload", 10L, tempDir, true, true, true, true);
        ProfilingResult result = profiler.profile(config);

        assertNotNull(result);
        assertFalse(result.isWorkloadSuccess());
        assertNotNull(result.getFailureMessage());
        assertTrue(result.getFailureMessage().contains("false"));
        assertTrue(Files.exists(result.getRecordingPath()));
    }

    @Test
    void testWorkloadThrowingExceptionSafelyClosesJfr() {
        // Verify that when a workload throws an exception, the recording is still safely stopped and closed
        BenchmarkWorkload exceptionalWorkload = () -> {
            throw new IllegalStateException("Simulated workload crash");
        };

        JfrConfig config = new JfrConfig(exceptionalWorkload, "ExceptionalWorkload", 10L, tempDir, true, true, true, true);
        ProfilingResult result = profiler.profile(config);

        assertNotNull(result);
        assertFalse(result.isWorkloadSuccess());
        assertNotNull(result.getFailureMessage());
        assertTrue(result.getFailureMessage().contains("Simulated workload crash"));
        assertTrue(Files.exists(result.getRecordingPath()));
    }
}

package com.ecocode.profiling;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ecocode.benchmark.BenchmarkWorkload;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Automated tests for {@link JfrAnalyzer} event extraction and metric aggregation.
 */
public class JfrAnalyzerTest {

    private Path tempDir;
    private JfrAnalyzer analyzer;
    private JfrProfiler profiler;

    @BeforeEach
    void setUp() throws IOException {
        tempDir = Files.createTempDirectory("ecocode-analyzer-test-");
        analyzer = new JfrAnalyzer();
        profiler = new JfrProfiler(analyzer);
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
    void testAnalyzeNullPath() {
        assertThrows(IllegalArgumentException.class, () -> analyzer.analyze(null));
    }

    @Test
    void testAnalyzeNonExistentFile() {
        Path missing = tempDir.resolve("missing_recording.jfr");
        ProfilingResult result = analyzer.analyze(missing);

        assertNotNull(result);
        assertFalse(result.isWorkloadSuccess());
        assertNotNull(result.getFailureMessage());
        assertTrue(result.getFailureMessage().contains("does not exist"));
    }

    @Test
    void testRealRecordingAnalysis() {
        // Run a synthetic workload designed to generate CPU samples and heap allocations
        BenchmarkWorkload workload = () -> {
            List<byte[]> memory = new ArrayList<>();
            for (int i = 0; i < 50; i++) {
                memory.add(new byte[32 * 1024]);
                computePrimes(1500);
            }
            return true;
        };

        JfrConfig config = new JfrConfig(
                workload,
                "AnalyzerTestWorkload",
                2L, // 2 ms sampling for high sample density in test
                tempDir,
                true,
                true,
                true,
                true
        );

        ProfilingResult result = profiler.profile(config);

        assertNotNull(result);
        assertTrue(result.isWorkloadSuccess());
        assertNotNull(result.getRecordingPath());

        // Verify analyzer correctly parsed CPU hotspots
        List<CpuHotspot> hotspots = result.getCpuHotspots();
        assertNotNull(hotspots);
        for (CpuHotspot hotspot : hotspots) {
            assertNotNull(hotspot.getClassName());
            assertNotNull(hotspot.getMethodName());
            assertTrue(hotspot.getSampleCount() >= 0);
            assertTrue(hotspot.getPercentage() >= 0.0 && hotspot.getPercentage() <= 100.0);
        }

        // Verify allocation extraction
        AllocationSummary allocSummary = result.getAllocationSummary();
        assertNotNull(allocSummary);
        assertTrue(allocSummary.getTotalAllocatedBytes() >= 0);
        assertTrue(allocSummary.getTotalAllocationEvents() >= 0);

        // Verify GC summary integrity
        GcSummary gcSummary = result.getGcSummary();
        assertNotNull(gcSummary);
        assertTrue(gcSummary.getGcEventCount() >= 0);
        assertTrue(gcSummary.getTotalPauseDurationMillis() >= 0.0);

        // Verify thread summary integrity
        ThreadSummary threadSummary = result.getThreadSummary();
        assertNotNull(threadSummary);
        assertTrue(threadSummary.getThreadCount() >= 0);
        assertNotNull(threadSummary.getThreadNames());
        assertNotNull(threadSummary.getThreadSampleCounts());
    }

    private static void computePrimes(int count) {
        int found = 0;
        int num = 2;
        while (found < count) {
            boolean isPrime = true;
            for (int i = 2; i * i <= num; i++) {
                if (num % i == 0) {
                    isPrime = false;
                    break;
                }
            }
            if (isPrime) found++;
            num++;
        }
    }
}

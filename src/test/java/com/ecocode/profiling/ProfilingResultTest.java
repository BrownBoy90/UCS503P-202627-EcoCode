package com.ecocode.profiling;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link ProfilingResult} and its associated immutable data models:
 * {@link CpuHotspot}, {@link AllocationSample}, {@link AllocationSummary},
 * {@link GcSummary}, and {@link ThreadSummary}.
 */
public class ProfilingResultTest {

    @Test
    void testProfilingResultImmutability() {
        List<CpuHotspot> hotspots = new ArrayList<>();
        hotspots.add(new CpuHotspot("com.example.TestClass", "testMethod", "()V", 42, 10, 50.0));

        ProfilingResult result = new ProfilingResult(
                "TestWorkload",
                Path.of("test.jfr"),
                true,
                150L,
                null,
                hotspots,
                null,
                null,
                null
        );

        // Mutating the original source list should not mutate the internal result collection
        hotspots.add(new CpuHotspot("com.example.Other", "otherMethod", "()V", 10, 5, 25.0));
        assertEquals(1, result.getCpuHotspots().size());

        // Attempting to mutate the returned list should throw UnsupportedOperationException
        assertThrows(UnsupportedOperationException.class, () ->
                result.getCpuHotspots().add(new CpuHotspot("A", "b", "()V", 1, 1, 10.0))
        );
    }

    @Test
    void testCpuHotspotOrderingAndProperties() {
        CpuHotspot h1 = new CpuHotspot("com.example.A", "compute", "(I)V", 10, 20, 40.0);
        CpuHotspot h2 = new CpuHotspot("com.example.B", "sort", "()V", 25, 50, 60.0);

        // h2 has more samples, so it should rank before h1 in sorted lists
        assertTrue(h2.compareTo(h1) < 0);
        assertEquals("com.example.A.compute", h1.getQualifiedMethodName());
        assertEquals(10, h1.getLineNumber());
        assertEquals(20, h1.getSampleCount());
        assertEquals(40.0, h1.getPercentage());
    }

    @Test
    void testAllocationSampleAndSummary() {
        AllocationSample sample1 = new AllocationSample(
                "java.lang.String",
                "com.example.Service",
                "buildText",
                2048,
                16
        );

        AllocationSummary summary = new AllocationSummary(
                2048,
                16,
                Collections.singletonList(sample1)
        );

        assertEquals(2048, summary.getTotalAllocatedBytes());
        assertEquals(16, summary.getTotalAllocationEvents());
        assertEquals(1, summary.getTopAllocations().size());
        assertEquals("com.example.Service.buildText", sample1.getQualifiedCaller());
        assertTrue(summary.getTotalAllocatedMegabytes() > 0);
    }

    @Test
    void testGcSummaryBehavior() {
        GcSummary emptyGc = new GcSummary(0, 0.0, 0.0, Collections.emptyList());
        assertFalse(emptyGc.hasGCEvents());
        assertEquals(0, emptyGc.getGcEventCount());

        GcSummary populatedGc = new GcSummary(3, 12.5, 5.2, Arrays.asList("G1 Young", "G1 Old"));
        assertTrue(populatedGc.hasGCEvents());
        assertEquals(3, populatedGc.getGcEventCount());
        assertEquals(12.5, populatedGc.getTotalPauseDurationMillis());
        assertEquals(5.2, populatedGc.getLongestPauseMillis());
        assertEquals(2, populatedGc.getGcNames().size());
    }

    @Test
    void testThreadSummaryBehavior() {
        Map<String, Long> samples = new HashMap<>();
        samples.put("main", 40L);
        samples.put("worker-1", 15L);

        ThreadSummary summary = new ThreadSummary(
                2,
                Arrays.asList("main", "worker-1"),
                samples
        );

        assertEquals(2, summary.getThreadCount());
        assertEquals(40L, summary.getThreadSampleCounts().get("main"));
        assertEquals(15L, summary.getThreadSampleCounts().get("worker-1"));
    }

    @Test
    void testReportFormatting() {
        CpuHotspot hotspot = new CpuHotspot("com.test.Math", "sqrt", "(D)D", 100, 15, 100.0);
        AllocationSample alloc = new AllocationSample("byte[]", "com.test.Buffer", "alloc", 1024 * 1024, 1);
        AllocationSummary allocSummary = new AllocationSummary(1024 * 1024, 1, Collections.singletonList(alloc));
        GcSummary gcSummary = new GcSummary(1, 2.0, 2.0, Collections.singletonList("G1"));
        ThreadSummary threadSummary = new ThreadSummary(1, Collections.singletonList("main"), Collections.singletonMap("main", 15L));

        ProfilingResult result = new ProfilingResult(
                "SampleWorkload",
                Path.of("build/test.jfr"),
                true,
                500L,
                null,
                Collections.singletonList(hotspot),
                allocSummary,
                gcSummary,
                threadSummary
        );

        String report = result.toReport();
        assertNotNull(report);
        assertTrue(report.contains("SampleWorkload"));
        assertTrue(report.contains("SUCCESS"));
        assertTrue(report.contains("com.test.Math.sqrt"));
        assertTrue(report.contains("Memory Allocations"));
        assertTrue(report.contains("Garbage Collection Activity"));
        assertTrue(report.contains("Thread Activity"));
    }
}

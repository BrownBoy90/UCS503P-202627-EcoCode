package com.ecocode.profiling;

import java.util.Objects;

/**
 * Immutable representation of a CPU hotspot identified from JFR execution samples.
 *
 * <p>During execution sampling (via {@code jdk.ExecutionSample} and
 * {@code jdk.NativeMethodSample}), JFR periodically pauses threads and inspects
 * the top frame of their call stacks. Each sample hitting a particular method
 * increments its sample count. The {@link #getPercentage()} field indicates the
 * proportion of total execution samples attributed to this method.</p>
 *
 * <p><b>Important:</b> The percentage represents statistical sample frequency
 * from JFR sampling events, not an exact or fabricated continuous CPU-time measurement.</p>
 *
 * <p><b>Static Model Mapping:</b> Runtime class and method identity
 * ({@code className}, {@code methodName}, {@code methodDescriptor}, {@code lineNumber})
 * are explicitly preserved to enable subsequent milestones (e.g. M14) to map
 * runtime hotspots back to static AST representations such as
 * {@code com.ecocode.model.MethodInfo} without guessing.</p>
 */
public class CpuHotspot implements Comparable<CpuHotspot> {

    private final String className;
    private final String methodName;
    private final String methodDescriptor;
    private final int lineNumber;
    private final long sampleCount;
    private final double percentage;

    /**
     * Constructs a CPU hotspot record.
     *
     * @param className        fully qualified class name where execution was observed.
     * @param methodName       method name executing during sample.
     * @param methodDescriptor bytecode signature/descriptor (or empty if unavailable).
     * @param lineNumber       source line number recorded in the frame (-1 if unavailable).
     * @param sampleCount      number of execution samples observed for this method.
     * @param percentage       percentage of total samples (0.0 to 100.0).
     */
    public CpuHotspot(
            String className,
            String methodName,
            String methodDescriptor,
            int lineNumber,
            long sampleCount,
            double percentage) {
        this.className = className != null ? className : "UnknownClass";
        this.methodName = methodName != null ? methodName : "unknownMethod";
        this.methodDescriptor = methodDescriptor != null ? methodDescriptor : "";
        this.lineNumber = lineNumber;
        this.sampleCount = Math.max(0, sampleCount);
        this.percentage = Math.max(0.0, percentage);
    }

    /** Fully qualified class name of the hotspot method. */
    public String getClassName() {
        return className;
    }

    /** Method name of the hotspot. */
    public String getMethodName() {
        return methodName;
    }

    /** Method descriptor / signature (e.g., {@code (Ljava/lang/String;)V}). */
    public String getMethodDescriptor() {
        return methodDescriptor;
    }

    /** Source code line number if available from debug info, or -1. */
    public int getLineNumber() {
        return lineNumber;
    }

    /** Total number of execution samples attributed to this method. */
    public long getSampleCount() {
        return sampleCount;
    }

    /** Percentage of total CPU execution samples (0.0% - 100.0%). */
    public double getPercentage() {
        return percentage;
    }

    /**
     * Formats class and method name into a qualified identifier.
     *
     * @return qualified method identifier (e.g., "com.example.Service.processData").
     */
    public String getQualifiedMethodName() {
        return className + "." + methodName;
    }

    @Override
    public int compareTo(CpuHotspot other) {
        // Sort descending by sample count so top hotspots appear first
        return Long.compare(other.sampleCount, this.sampleCount);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        CpuHotspot that = (CpuHotspot) o;
        return lineNumber == that.lineNumber
                && sampleCount == that.sampleCount
                && Double.compare(that.percentage, percentage) == 0
                && Objects.equals(className, that.className)
                && Objects.equals(methodName, that.methodName)
                && Objects.equals(methodDescriptor, that.methodDescriptor);
    }

    @Override
    public int hashCode() {
        return Objects.hash(className, methodName, methodDescriptor, lineNumber, sampleCount, percentage);
    }

    @Override
    public String toString() {
        return String.format("%s.%s%s (line %d) — %d samples (%.1f%%)",
                className, methodName, methodDescriptor, lineNumber, sampleCount, percentage);
    }
}

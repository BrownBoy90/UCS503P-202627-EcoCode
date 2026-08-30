package com.ecocode.profiling;

import java.util.Objects;

/**
 * Immutable record representing aggregated object allocations for a specific class/site.
 *
 * <p>JFR captures object allocations through two primary event types:
 * <ul>
 *   <li>{@code jdk.ObjectAllocationInNewTLAB} — recorded when a thread fills its
 *       Thread Local Allocation Buffer (TLAB) and requests a new one.</li>
 *   <li>{@code jdk.ObjectAllocationOutsideTLAB} — recorded when an object is too large
 *       to fit in a TLAB and is allocated directly on the heap.</li>
 * </ul>
 *
 * <p>Aggregating both events provides an accurate view of allocation pressure.
 * The {@link #getAllocatedClass()} represents the type being instantiated, while
 * {@link #getCallerClass()} and {@link #getCallerMethod()} represent the call-site
 * responsible for the allocation (when stack information is present in the JFR event).</p>
 *
 * <p>Runtime identity is preserved here so that a later integration layer (M14)
 * can resolve call sites against static {@code MethodInfo} / {@code ProjectModel}.
 * This class intentionally does not create or duplicate static-model data.</p>
 */
public class AllocationSample implements Comparable<AllocationSample> {

    private final String allocatedClass;
    private final String callerClass;
    private final String callerMethod;
    private final long totalBytes;
    private final long allocationCount;

    /**
     * Constructs an allocation sample record.
     *
     * @param allocatedClass  the class type that was instantiated.
     * @param callerClass     the class containing the method performing the allocation.
     * @param callerMethod    the method performing the allocation.
     * @param totalBytes      total estimated bytes allocated across captured events.
     * @param allocationCount number of allocation events captured for this site.
     */
    public AllocationSample(
            String allocatedClass,
            String callerClass,
            String callerMethod,
            long totalBytes,
            long allocationCount) {
        this.allocatedClass = allocatedClass != null ? allocatedClass : "UnknownType";
        this.callerClass = callerClass != null ? callerClass : "UnknownCaller";
        this.callerMethod = callerMethod != null ? callerMethod : "unknownCallerMethod";
        this.totalBytes = Math.max(0, totalBytes);
        this.allocationCount = Math.max(0, allocationCount);
    }

    /** Fully qualified name of the allocated class. */
    public String getAllocatedClass() {
        return allocatedClass;
    }

    /** Fully qualified name of the class initiating the allocation. */
    public String getCallerClass() {
        return callerClass;
    }

    /** Name of the method initiating the allocation. */
    public String getCallerMethod() {
        return callerMethod;
    }

    /** Total bytes allocated across all captured sample events for this site. */
    public long getTotalBytes() {
        return totalBytes;
    }

    /** Total number of allocation events captured. */
    public long getAllocationCount() {
        return allocationCount;
    }

    /** Formats caller class and method. */
    public String getQualifiedCaller() {
        return callerClass + "." + callerMethod;
    }

    @Override
    public int compareTo(AllocationSample other) {
        // Sort descending by total allocated bytes
        return Long.compare(other.totalBytes, this.totalBytes);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AllocationSample that = (AllocationSample) o;
        return totalBytes == that.totalBytes
                && allocationCount == that.allocationCount
                && Objects.equals(allocatedClass, that.allocatedClass)
                && Objects.equals(callerClass, that.callerClass)
                && Objects.equals(callerMethod, that.callerMethod);
    }

    @Override
    public int hashCode() {
        return Objects.hash(allocatedClass, callerClass, callerMethod, totalBytes, allocationCount);
    }

    @Override
    public String toString() {
        return String.format("%s allocated by %s.%s — %d bytes (%d events)",
                allocatedClass, callerClass, callerMethod, totalBytes, allocationCount);
    }
}

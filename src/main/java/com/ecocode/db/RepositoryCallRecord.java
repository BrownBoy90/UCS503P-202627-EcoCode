package com.ecocode.db;

/**
 * Immutable record representing a logical Spring Data / JPA / DAO repository invocation.
 *
 * <p><b>Important Distinction:</b> A single repository method call (e.g. {@code userRepository.findAll()})
 * does not necessarily equal one database query; it may trigger zero, one, or multiple SQL queries
 * depending on caching, lazy loading, and cascade rules. Therefore repository calls and database
 * queries are tracked and reported as distinct metrics.</p>
 */
public class RepositoryCallRecord {

    private final String repositoryClass;
    private final String methodName;
    private final int queriesTriggered;
    private final long durationMillis;
    private final boolean success;

    /**
     * Constructs a repository call record.
     *
     * @param repositoryClass  the repository interface or class name.
     * @param methodName       the method executed on the repository.
     * @param queriesTriggered the number of SQL queries generated during this call.
     * @param durationMillis   total elapsed duration of the repository call.
     * @param success          {@code true} if the repository call completed successfully.
     */
    public RepositoryCallRecord(
            String repositoryClass,
            String methodName,
            int queriesTriggered,
            long durationMillis,
            boolean success) {
        this.repositoryClass = repositoryClass != null ? repositoryClass : "UnknownRepository";
        this.methodName = methodName != null ? methodName : "unknownMethod";
        this.queriesTriggered = Math.max(0, queriesTriggered);
        this.durationMillis = Math.max(0, durationMillis);
        this.success = success;
    }

    public String getRepositoryClass() {
        return repositoryClass;
    }

    public String getMethodName() {
        return methodName;
    }

    public int getQueriesTriggered() {
        return queriesTriggered;
    }

    public long getDurationMillis() {
        return durationMillis;
    }

    public boolean isSuccess() {
        return success;
    }

    @Override
    public String toString() {
        return String.format("%s.%s() -> %d queries (%d ms)",
                repositoryClass, methodName, queriesTriggered, durationMillis);
    }
}

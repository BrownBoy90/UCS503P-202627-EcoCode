package com.ecocode.db;

/**
 * Immutable record representing an observed entity fetch operation.
 *
 * <p>Captures entity class, fetch frequency, and associated repository/caller identity
 * when observable. Only genuine observable entity information is populated.</p>
 */
public class EntityFetchRecord {

    private final String entityClass;
    private final int fetchCount;
    private final String fetchType; // e.g., "DIRECT", "LAZY_JOIN", "BATCH"
    private final String repositoryClass;

    public EntityFetchRecord(String entityClass, int fetchCount, String fetchType, String repositoryClass) {
        this.entityClass = entityClass != null ? entityClass : "UnknownEntity";
        this.fetchCount = Math.max(0, fetchCount);
        this.fetchType = fetchType != null ? fetchType : "STANDARD";
        this.repositoryClass = repositoryClass;
    }

    public String getEntityClass() {
        return entityClass;
    }

    public int getFetchCount() {
        return fetchCount;
    }

    public String getFetchType() {
        return fetchType;
    }

    public String getRepositoryClass() {
        return repositoryClass;
    }

    @Override
    public String toString() {
        return String.format("%s (fetched %d times via %s, repo: %s)",
                entityClass, fetchCount, fetchType, repositoryClass != null ? repositoryClass : "N/A");
    }
}

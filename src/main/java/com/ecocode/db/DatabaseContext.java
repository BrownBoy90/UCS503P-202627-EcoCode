package com.ecocode.db;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Thread-local context and lifecycle manager for capturing database operations
 * across defined request and workload boundaries.
 *
 * <p><b>Request Boundary Management:</b></p>
 * <pre>
 *   try (DatabaseContext.Scope scope = DatabaseContext.openScope("UserOrderRequest")) {
 *       // Database queries executed here on ProxyDataSource are captured in this scope
 *       service.processRequest();
 *   }
 * </pre>
 *
 * <p>This thread-local isolation ensures that concurrent requests or background tasks
 * do not cross-contaminate each other's query metrics.</p>
 */
public final class DatabaseContext {

    private static final ThreadLocal<RequestScopeData> CURRENT_SCOPE = new ThreadLocal<>();

    private DatabaseContext() {
        // Static context manager
    }

    /**
     * Opens a new request/workload capture scope for the calling thread.
     *
     * @param scopeName the identifier or label for this request.
     * @return an {@link AutoCloseable} {@link Scope} handle.
     */
    public static Scope openScope(String scopeName) {
        RequestScopeData data = new RequestScopeData(scopeName);
        CURRENT_SCOPE.set(data);
        return new Scope(data);
    }

    /**
     * Checks if database activity capture is currently active on this thread.
     *
     * @return {@code true} if an open scope exists on the current thread.
     */
    public static boolean isCapturing() {
        return CURRENT_SCOPE.get() != null;
    }

    /**
     * Records a single database query execution into the active thread scope.
     *
     * @param query the executed query record.
     */
    public static void recordQuery(QueryRecord query) {
        RequestScopeData scope = CURRENT_SCOPE.get();
        if (scope != null && query != null) {
            scope.addQuery(query);
        }
    }

    /**
     * Records a repository invocation into the active thread scope.
     *
     * @param repoCall the repository call record.
     */
    public static void recordRepositoryCall(RepositoryCallRecord repoCall) {
        RequestScopeData scope = CURRENT_SCOPE.get();
        if (scope != null && repoCall != null) {
            scope.addRepositoryCall(repoCall);
        }
    }

    /**
     * Records an entity fetch operation into the active thread scope.
     *
     * @param entityFetch the entity fetch record.
     */
    public static void recordEntityFetch(EntityFetchRecord entityFetch) {
        RequestScopeData scope = CURRENT_SCOPE.get();
        if (scope != null && entityFetch != null) {
            scope.addEntityFetch(entityFetch);
        }
    }

    /**
     * Retrieves the current thread's active scope data, or {@code null} if no scope is active.
     */
    public static RequestScopeData getCurrentScopeData() {
        return CURRENT_SCOPE.get();
    }

    /**
     * Closes the active scope for the current thread.
     */
    public static void closeCurrentScope() {
        CURRENT_SCOPE.remove();
    }

    /**
     * AutoCloseable scope handle.
     */
    public static final class Scope implements AutoCloseable {
        private final RequestScopeData scopeData;

        private Scope(RequestScopeData scopeData) {
            this.scopeData = scopeData;
        }

        public RequestScopeData getScopeData() {
            return scopeData;
        }

        @Override
        public void close() {
            DatabaseContext.closeCurrentScope();
        }
    }

    /**
     * Container holding database events captured within a single request boundary.
     */
    public static final class RequestScopeData {
        private final String scopeName;
        private final List<QueryRecord> queries = new ArrayList<>();
        private final List<RepositoryCallRecord> repositoryCalls = new ArrayList<>();
        private final List<EntityFetchRecord> entityFetches = new ArrayList<>();

        public RequestScopeData(String scopeName) {
            this.scopeName = scopeName != null ? scopeName : "RequestScope";
        }

        public String getScopeName() {
            return scopeName;
        }

        public synchronized void addQuery(QueryRecord record) {
            queries.add(record);
        }

        public synchronized void addRepositoryCall(RepositoryCallRecord call) {
            repositoryCalls.add(call);
        }

        public synchronized void addEntityFetch(EntityFetchRecord fetch) {
            entityFetches.add(fetch);
        }

        public synchronized List<QueryRecord> getQueries() {
            return Collections.unmodifiableList(new ArrayList<>(queries));
        }

        public synchronized List<RepositoryCallRecord> getRepositoryCalls() {
            return Collections.unmodifiableList(new ArrayList<>(repositoryCalls));
        }

        public synchronized List<EntityFetchRecord> getEntityFetches() {
            return Collections.unmodifiableList(new ArrayList<>(entityFetches));
        }

        public synchronized int getQueryCount() {
            return queries.size();
        }
    }
}

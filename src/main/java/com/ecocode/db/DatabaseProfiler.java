package com.ecocode.db;

import com.ecocode.benchmark.BenchmarkWorkload;
import java.util.ArrayList;
import java.util.List;

/**
 * High-level coordinator that manages database observation sessions around
 * {@link BenchmarkWorkload} executions and delegates to {@link DatabaseAnalyzer}
 * to produce immutable {@link DatabaseAnalysisResult}s.
 *
 * <p><b>Execution Workflow:</b></p>
 * <ol>
 *   <li>Validate {@link DatabaseConfig}.</li>
 *   <li>For each requested run, establish a thread-local request boundary using {@link DatabaseContext#openScope(String)}.</li>
 *   <li>Execute the workload, capturing all JDBC statements executed against a {@link com.ecocode.db.proxy.ProxyDataSource}.</li>
 *   <li>Collect per-request query events and calculate aggregate wall-clock execution time.</li>
 *   <li>Delegate event logs to {@link DatabaseAnalyzer} for query count, slow query, N+1, and repository analysis.</li>
 *   <li>Safely release all thread-local resources in {@code finally} blocks.</li>
 * </ol>
 */
public class DatabaseProfiler {

    private final DatabaseAnalyzer analyzer;

    public DatabaseProfiler() {
        this(new DatabaseAnalyzer());
    }

    public DatabaseProfiler(DatabaseAnalyzer analyzer) {
        this.analyzer = analyzer != null ? analyzer : new DatabaseAnalyzer();
    }

    /**
     * Profiles a workload using default configuration.
     *
     * @param workload     the workload to execute.
     * @param workloadName descriptive name for the workload.
     * @return populated {@link DatabaseAnalysisResult}.
     */
    public DatabaseAnalysisResult profile(BenchmarkWorkload workload, String workloadName) {
        return profile(new DatabaseConfig(workload, workloadName));
    }

    /**
     * Profiles a workload using custom slow query threshold.
     *
     * @param workload                 the workload to execute.
     * @param workloadName             descriptive name for the workload.
     * @param slowQueryThresholdMillis slow query threshold in milliseconds.
     * @return populated {@link DatabaseAnalysisResult}.
     */
    public DatabaseAnalysisResult profile(BenchmarkWorkload workload, String workloadName, long slowQueryThresholdMillis) {
        return profile(new DatabaseConfig(
                workload,
                workloadName,
                slowQueryThresholdMillis,
                DatabaseConfig.DEFAULT_N_PLUS_ONE_THRESHOLD,
                true,
                DatabaseConfig.DEFAULT_MEASURED_RUNS
        ));
    }

    /**
     * Profiles a workload using full configuration settings.
     *
     * @param config configuration settings.
     * @return populated {@link DatabaseAnalysisResult}.
     * @throws IllegalArgumentException if config is null.
     */
    public DatabaseAnalysisResult profile(DatabaseConfig config) {
        if (config == null) {
            throw new IllegalArgumentException("DatabaseConfig must not be null.");
        }

        BenchmarkWorkload workload = config.getWorkload();
        String workloadName = config.getWorkloadName();
        int measuredRuns = config.getMeasuredRuns();

        List<DatabaseContext.RequestScopeData> requestScopes = new ArrayList<>();
        boolean overallSuccess = true;
        String failureMessage = null;
        long startNanos = System.nanoTime();

        for (int i = 1; i <= measuredRuns; i++) {
            String scopeLabel = (measuredRuns == 1)
                    ? workloadName
                    : String.format("%s [Run %d/%d]", workloadName, i, measuredRuns);

            try (DatabaseContext.Scope scope = DatabaseContext.openScope(scopeLabel)) {
                boolean runSuccess = false;
                try {
                    runSuccess = workload.execute();
                    if (!runSuccess && overallSuccess) {
                        overallSuccess = false;
                        failureMessage = "Workload execution returned false in run " + i;
                    }
                } catch (Exception e) {
                    overallSuccess = false;
                    failureMessage = e.getClass().getSimpleName() + ": " + e.getMessage();
                }

                // Add scope data after execution
                requestScopes.add(scope.getScopeData());
            } catch (Exception e) {
                if (failureMessage == null) {
                    failureMessage = "Database scope lifecycle error: " + e.getMessage();
                }
            } finally {
                // Ensure thread local cleanup
                DatabaseContext.closeCurrentScope();
            }
        }

        long totalDurationMs = (System.nanoTime() - startNanos) / 1_000_000;

        return analyzer.analyze(
                workloadName,
                overallSuccess,
                totalDurationMs,
                failureMessage,
                requestScopes,
                config.getSlowQueryThresholdMillis(),
                config.getNPlusOneThreshold()
        );
    }
}

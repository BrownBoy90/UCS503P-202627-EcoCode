package com.ecocode.benchmark;

/**
 * BenchmarkMain — demonstration driver for the M10 Benchmark Manager.
 *
 * <p>This class follows the same pattern as
 * {@link com.ecocode.build.M8TestMain} and {@link com.ecocode.build.M9TestMain}:
 * it runs a self-contained demo that prints human-readable output.
 *
 * <p>The demo uses a synthetic workload (simulated computation via
 * {@link Thread#sleep}) so it works on any machine without external
 * project dependencies or Docker. To benchmark a real M9 Docker execution,
 * wrap a {@link com.ecocode.build.BuildExecutor#execute} call inside a
 * {@link BenchmarkWorkload} lambda.
 *
 * <p>Usage:
 * <pre>
 *   ./gradlew runM10Test
 * </pre>
 */
public class BenchmarkMain {

    public static void main(String[] args) {

        System.out.println();
        System.out.println("====================================");
        System.out.println("   EcoCode M10 Benchmark Manager    ");
        System.out.println("====================================");
        System.out.println();

        // ── Define a synthetic workload ──────────────────────────────────
        // Simulates a computation that takes ~50-70 ms per run.
        // This avoids any dependency on external projects or Docker.
        BenchmarkWorkload syntheticWorkload = () -> {
            // Simulate variable computation time (50-70 ms)
            long sleepMs = 50 + (long) (Math.random() * 20);
            Thread.sleep(sleepMs);
            return true;
        };

        // ── Configure the benchmark ─────────────────────────────────────
        BenchmarkConfig config = new BenchmarkConfig(
                syntheticWorkload,
                "Synthetic Workload (50-70 ms sleep)",
                3,   // warm-up runs
                10   // measured runs
        );

        System.out.println("Workload      : " + config.getWorkloadName());
        System.out.println("Warm-up runs  : " + config.getWarmUpRuns());
        System.out.println("Measured runs : " + config.getMeasuredRuns());
        System.out.println();

        // ── Run the benchmark ───────────────────────────────────────────
        BenchmarkManager manager = new BenchmarkManager();
        BenchmarkResult result = manager.run(config);

        // ── Print the structured report ─────────────────────────────────
        System.out.println(result.toReport());

        // ── Demonstrate M9 integration concept ──────────────────────────
        System.out.println("--------------------------------------------");
        System.out.println("M9 Integration Note:");
        System.out.println("To benchmark a Docker build, wrap BuildExecutor:");
        System.out.println();
        System.out.println("  BenchmarkWorkload dockerWorkload = () -> {");
        System.out.println("      ExecutionResult r = dockerExecutor.execute(path, options);");
        System.out.println("      return r.isSuccess();");
        System.out.println("  };");
        System.out.println("--------------------------------------------");
    }
}

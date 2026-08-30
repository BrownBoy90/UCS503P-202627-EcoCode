package com.ecocode.build;

import java.nio.file.Path;

/**
 * M8TestMain — a simple driver to manually test the Build Engine end to end.
 *
 * <p>Usage (from your IDE or command line):
 * <pre>
 *   # Pass the target project path as the first argument:
 *   java M8TestMain "C:\Users\YourName\projects\hello-world-gradle"
 *
 *   # Or run with no argument — it will fall back to the default path below:
 *   java M8TestMain
 * </pre>
 *
 * <p>This class mirrors how {@code Main.java} drives {@code ProjectIndexer},
 * and follows the same M8 Step 6 pattern from the playbook:
 * "Write a short Main-style class that points BuildEngine at your sample
 * project and prints the BuildResult so you can see it working end to end."
 */
public class M8TestMain {

    /**
     * Default target project path — change this to your own project if you
     * prefer not to pass a command-line argument every time.
     *
     * <p>Tip: use a small Gradle project with at least one JUnit test so you
     * can see real passed/failed counts in the output.
     */
    private static final String DEFAULT_TARGET_PROJECT =
            "C:\\Users\\Rakesh Rawani\\OneDrive\\Desktop\\hello-world-gradle\\hello-world-gradle";

    public static void main(String[] args) {

        // --------------------------------------------------------------------
        // Resolve the target project path.
        //
        // Priority:
        //   1. First command-line argument (args[0])  — most flexible
        //   2. DEFAULT_TARGET_PROJECT constant above  — fallback
        //
        // This way you can run M8TestMain directly from IntelliJ without
        // editing the source every time, but you can also override it at the
        // terminal by passing a different path.
        // --------------------------------------------------------------------
        String targetPathString;

        if (args.length > 0 && !args[0].isBlank()) {
            targetPathString = args[0];
            System.out.println("Using path from command-line argument.");
        } else {
            targetPathString = DEFAULT_TARGET_PROJECT;
            System.out.println("No argument given — using default path.");
        }

        Path targetProject = Path.of(targetPathString);

        // --------------------------------------------------------------------
        // Print header
        // --------------------------------------------------------------------
        System.out.println();
        System.out.println("====================================");
        System.out.println("        EcoCode M8 Build Test");
        System.out.println("====================================");
        System.out.println();
        System.out.println("Target project:");
        System.out.println(targetProject.toAbsolutePath());
        System.out.println();
        System.out.println("Starting Gradle build...");
        System.out.println();

        // --------------------------------------------------------------------
        // Run the build
        // --------------------------------------------------------------------
        BuildEngine buildEngine = new BuildEngine();

        BuildResult result = buildEngine.runBuild(targetProject);

        // --------------------------------------------------------------------
        // Print results
        // --------------------------------------------------------------------
        System.out.println();
        System.out.println("====================================");
        System.out.println("          M8 Build Result");
        System.out.println("====================================");
        System.out.println(
                "Build successful : " + result.isSuccess()
        );
        System.out.println(
                "Tests run        : " + result.getTestsRun()
        );
        System.out.println(
                "Tests passed     : " + result.getTestsPassed()
        );
        System.out.println(
                "Tests failed     : " + result.getTestsFailed()
        );
        System.out.println(
                "Execution time   : " + result.getDurationMillis() + " ms"
        );
        System.out.println("====================================");

        // --------------------------------------------------------------------
        // Exit code hint for CI usage (non-zero if build failed)
        // --------------------------------------------------------------------
        if (!result.isSuccess()) {
            System.out.println();
            System.out.println("BUILD FAILED — see output above for details.");
            System.exit(1);
        }
    }
}
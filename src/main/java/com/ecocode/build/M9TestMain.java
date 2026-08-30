package com.ecocode.build;

import java.nio.file.Path;

/**
 * M9TestMain — demonstration runner for isolated Docker build engine execution.
 */
public class M9TestMain {

    private static final String DEFAULT_TARGET_PROJECT =
            "C:\\Users\\Rakesh Rawani\\OneDrive\\Desktop\\hello-world-gradle\\hello-world-gradle";

    public static void main(String[] args) {
        String targetPathString;
        if (args.length > 0 && !args[0].isBlank()) {
            targetPathString = args[0];
            System.out.println("Using path from command-line argument.");
        } else {
            targetPathString = DEFAULT_TARGET_PROJECT;
            System.out.println("No argument given — using default path.");
        }

        Path targetProject = Path.of(targetPathString);

        System.out.println();
        System.out.println("====================================");
        System.out.println("     EcoCode M9 Docker Build Test   ");
        System.out.println("====================================");
        System.out.println();
        System.out.println("Target project:");
        System.out.println(targetProject.toAbsolutePath());
        System.out.println();

        BuildEngine buildEngine = new BuildEngine(ExecutionMode.DOCKER);
        BuildResult result = buildEngine.runBuild(targetProject);

        System.out.println();
        System.out.println("====================================");
        System.out.println("          M9 Build Result");
        System.out.println("====================================");
        System.out.println("Execution mode   : DOCKER");
        System.out.println("Build successful : " + result.isSuccess());
        System.out.println("Tests run        : " + result.getTestsRun());
        System.out.println("Tests passed     : " + result.getTestsPassed());
        System.out.println("Tests failed     : " + result.getTestsFailed());
        System.out.println("Execution time   : " + result.getDurationMillis() + " ms");
        System.out.println("====================================");

        if (!result.isSuccess()) {
            System.out.println();
            System.out.println("BUILD FAILED — see container output above for details.");
            System.exit(1);
        }
    }
}

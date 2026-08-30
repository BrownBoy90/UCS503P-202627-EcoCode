package com.ecocode.build;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * BuildEngine — the core of EcoCode's M8 milestone.
 *
 * <p>Responsibility: take a path to a Gradle-based Java project, run
 * {@code gradlew test} on it in a sub-process, capture the output,
 * and hand the results to {@link GradleTestResultParser} which reads the
 * JUnit XML files Gradle writes to {@code build/test-results/test/}.
 */
public class BuildEngine {

    public BuildResult runBuild(Path projectPath) {

        long startTime = System.currentTimeMillis();
        StringBuilder output = new StringBuilder();
        boolean success = false;

        try {
            System.out.println("Checking target project...");

            if (!Files.exists(projectPath)) {
                System.out.println("ERROR: Target project folder does not exist: " + projectPath);
                return new BuildResult(false, 0, 0, 0, 0, "Target project does not exist.");
            }

            boolean isWindows = System.getProperty("os.name").toLowerCase().contains("win");
            String wrapperName = isWindows ? "gradlew.bat" : "gradlew";

            Path actualProjectPath = projectPath;
            if (!Files.exists(actualProjectPath.resolve(wrapperName))) {
                Path nested = actualProjectPath.resolve(actualProjectPath.getFileName().toString());
                if (Files.exists(nested.resolve(wrapperName))) {
                    actualProjectPath = nested;
                    System.out.println("Auto-detected nested project folder: " + actualProjectPath);
                }
            }

            Path wrapperPath = actualProjectPath.resolve(wrapperName).toAbsolutePath();
            if (!Files.exists(wrapperPath)) {
                System.out.println("ERROR: " + wrapperName + " not found in: " + actualProjectPath);
                return new BuildResult(false, 0, 0, 0, 0, wrapperName + " not found in target project.");
            }

            System.out.println("Target project found: " + actualProjectPath);
            System.out.println("Wrapper executable: " + wrapperPath);

            // Construct process arguments
            List<String> command = new ArrayList<>();
            if (isWindows) {
                command.add("cmd.exe");
                command.add("/c");
            }
            command.add(wrapperPath.toString());
            command.add("test");
            command.add("--console=plain");

            ProcessBuilder processBuilder = new ProcessBuilder(command);
            processBuilder.directory(actualProjectPath.toFile());
            processBuilder.redirectErrorStream(true);

            System.out.println();
            System.out.println("Running: " + String.join(" ", command));
            System.out.println("Working directory: " + actualProjectPath);
            System.out.println();

            Process process = processBuilder.start();

            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream())
            );

            String line;
            while ((line = reader.readLine()) != null) {
                System.out.println(line);
                output.append(line).append(System.lineSeparator());
            }

            int exitCode = process.waitFor();
            success = (exitCode == 0);

            System.out.println();
            System.out.println("Gradle exit code: " + exitCode);
            System.out.println("Build successful: " + success);

            long durationMillis = System.currentTimeMillis() - startTime;
            GradleTestResultParser parser = new GradleTestResultParser();
            return parser.parse(actualProjectPath, success, durationMillis, output.toString());

        } catch (Exception e) {
            System.out.println("ERROR: Could not start the build process.");
            e.printStackTrace();
            output.append(e.getMessage()).append(System.lineSeparator());

            long durationMillis = System.currentTimeMillis() - startTime;
            return new BuildResult(false, 0, 0, 0, durationMillis, output.toString());
        }
    }
}
package com.ecocode.build;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * LocalBuildExecutor runs {@code gradlew test} directly on the host operating system.
 */
public class LocalBuildExecutor implements BuildExecutor {

    @Override
    public ExecutionResult execute(Path projectPath, ExecutionOptions options) {
        long startTime = System.currentTimeMillis();
        StringBuilder output = new StringBuilder();

        if (projectPath == null || !Files.exists(projectPath)) {
            String msg = "ERROR: Target project folder does not exist: " + projectPath;
            System.out.println(msg);
            return new ExecutionResult(false, -1, 0, msg, null, false);
        }

        try {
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
                String msg = "ERROR: " + wrapperName + " not found in: " + actualProjectPath;
                System.out.println(msg);
                return new ExecutionResult(false, -1, 0, msg, null, false);
            }

            List<String> command = new ArrayList<>();
            if (isWindows) {
                command.add("cmd.exe");
                command.add("/c");
            }
            command.add(wrapperPath.toString());
            command.add("test");
            command.add("--no-daemon");
            command.add("--console=plain");

            ProcessBuilder processBuilder = new ProcessBuilder(command);
            processBuilder.directory(actualProjectPath.toFile());
            processBuilder.redirectErrorStream(true);
            processBuilder.environment().put("JAVA_TOOL_OPTIONS", "-Xmx256m -Xms64m");

            System.out.println("Local execution: " + String.join(" ", command));
            Process process = processBuilder.start();

            Thread logReaderThread = new Thread(() -> {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        System.out.println(line);
                        output.append(line).append(System.lineSeparator());
                    }
                } catch (Exception ignored) {
                }
            });
            logReaderThread.start();

            boolean completed = process.waitFor(options.getTimeoutSeconds(), TimeUnit.SECONDS);
            long durationMillis = System.currentTimeMillis() - startTime;

            if (!completed) {
                process.destroyForcibly();
                logReaderThread.interrupt();
                String timeoutMsg = "ERROR: Build timed out after " + options.getTimeoutSeconds() + " seconds.";
                System.out.println(timeoutMsg);
                output.append(timeoutMsg).append(System.lineSeparator());
                return new ExecutionResult(false, -1, durationMillis, output.toString(), null, true);
            }

            logReaderThread.join(2000);
            int exitCode = process.exitValue();
            boolean success = (exitCode == 0);

            return new ExecutionResult(success, exitCode, durationMillis, output.toString(), actualProjectPath, false);

        } catch (Exception e) {
            long durationMillis = System.currentTimeMillis() - startTime;
            output.append("ERROR: ").append(e.getMessage()).append(System.lineSeparator());
            return new ExecutionResult(false, -1, durationMillis, output.toString(), null, false);
        }
    }
}

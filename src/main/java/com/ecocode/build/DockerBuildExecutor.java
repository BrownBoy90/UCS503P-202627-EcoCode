package com.ecocode.build;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * DockerBuildExecutor executes target Gradle builds inside an isolated,
 * resource-constrained Docker container without mounting the host filesystem.
 */
public class DockerBuildExecutor implements BuildExecutor {

    private final String dockerExecutable;

    public DockerBuildExecutor() {
        this.dockerExecutable = resolveDockerExecutable();
    }

    public DockerBuildExecutor(String customDockerExecutable) {
        this.dockerExecutable = customDockerExecutable;
    }

    /**
     * Checks whether Docker is installed and the daemon is reachable.
     */
    public boolean isDockerAvailable() {
        try {
            List<String> cmd = List.of(dockerExecutable, "--version");
            ProcessBuilder pb = new ProcessBuilder(cmd);
            configureEnvironment(pb);
            pb.redirectErrorStream(true);
            Process p = pb.start();
            boolean finished = p.waitFor(5, TimeUnit.SECONDS);
            return finished && p.exitValue() == 0;
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public ExecutionResult execute(Path projectPath, ExecutionOptions options) {
        long startTime = System.currentTimeMillis();
        StringBuilder output = new StringBuilder();

        // 1. Validate target path
        if (projectPath == null || !Files.exists(projectPath)) {
            String msg = "ERROR: Target project folder does not exist: " + projectPath;
            System.out.println(msg);
            return new ExecutionResult(false, -1, 0, msg, null, false);
        }

        // 2. Check Docker availability
        if (!isDockerAvailable()) {
            String msg = "ERROR: Docker is not available or the Docker daemon is not running.";
            System.out.println(msg);
            return new ExecutionResult(false, -1, 0, msg, null, false);
        }

        // 3. Resolve project path (handle auto-detection of nested folder if applicable)
        Path actualProjectPath = projectPath;
        if (!Files.exists(actualProjectPath.resolve("gradlew")) && !Files.exists(actualProjectPath.resolve("gradlew.bat"))) {
            Path nested = actualProjectPath.resolve(actualProjectPath.getFileName().toString());
            if (Files.exists(nested.resolve("gradlew")) || Files.exists(nested.resolve("gradlew.bat"))) {
                actualProjectPath = nested;
                System.out.println("Auto-detected nested project folder: " + actualProjectPath);
            }
        }

        String containerName = "ecocode-build-" + UUID.randomUUID().toString().substring(0, 8);
        Path tempResultsDir = null;

        try {
            tempResultsDir = Files.createTempDirectory("ecocode-test-results-");

            System.out.println("Docker available: true");
            System.out.println("Starting isolated container: " + containerName);
            System.out.println("Image: " + options.getDockerImage());
            System.out.println("CPU limit: " + options.getCpuLimit() + " | Memory limit: " + options.getMemoryLimit());

            // 4. Create container with resource constraints
            List<String> createCmd = new ArrayList<>();
            createCmd.add(dockerExecutable);
            createCmd.add("create");
            createCmd.add("--name");
            createCmd.add(containerName);
            createCmd.add("--cpus=" + options.getCpuLimit());
            createCmd.add("-m");
            createCmd.add(options.getMemoryLimit());
            createCmd.add(options.getDockerImage());
            createCmd.add("sh");
            createCmd.add("-c");
            createCmd.add("cd /workspace && chmod +x ./gradlew 2>/dev/null; ./gradlew test --no-daemon --console=plain");

            int createExit = runProcess(createCmd, output);
            if (createExit != 0) {
                return new ExecutionResult(false, createExit, System.currentTimeMillis() - startTime, output.toString(), null, false);
            }

            // 5. Copy project files into container
            System.out.println("Copying target project into container sandbox...");
            List<String> cpCmd = List.of(
                    dockerExecutable,
                    "cp",
                    actualProjectPath.toAbsolutePath().toString() + File.separator + ".",
                    containerName + ":/workspace"
            );
            int cpExit = runProcess(cpCmd, output);
            if (cpExit != 0) {
                return new ExecutionResult(false, cpExit, System.currentTimeMillis() - startTime, output.toString(), null, false);
            }

            // 6. Start container and stream logs asynchronously
            System.out.println("Running Gradle tests inside container...");
            List<String> startCmd = List.of(dockerExecutable, "start", "-a", containerName);
            ProcessBuilder startPb = new ProcessBuilder(startCmd);
            configureEnvironment(startPb);
            startPb.redirectErrorStream(true);
            Process startProcess = startPb.start();

            Thread logReaderThread = new Thread(() -> {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(startProcess.getInputStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        System.out.println(line);
                        output.append(line).append(System.lineSeparator());
                    }
                } catch (Exception ignored) {
                }
            });
            logReaderThread.start();

            boolean completed = startProcess.waitFor(options.getTimeoutSeconds(), TimeUnit.SECONDS);
            long durationMillis = System.currentTimeMillis() - startTime;

            if (!completed) {
                startProcess.destroyForcibly();
                logReaderThread.interrupt();
                String timeoutMsg = "ERROR: Container execution timed out after " + options.getTimeoutSeconds() + " seconds.";
                System.out.println(timeoutMsg);
                output.append(timeoutMsg).append(System.lineSeparator());
                return new ExecutionResult(false, -1, durationMillis, output.toString(), null, true);
            }

            logReaderThread.join(2000);
            int exitCode = startProcess.exitValue();
            boolean success = (exitCode == 0);

            // 7. Copy test results back from container
            List<String> cpResultsCmd = List.of(
                    dockerExecutable,
                    "cp",
                    containerName + ":/workspace/build/test-results/test/.",
                    tempResultsDir.toAbsolutePath().toString()
            );
            runProcess(cpResultsCmd, new StringBuilder()); // ignore output if no test results exist

            return new ExecutionResult(success, exitCode, durationMillis, output.toString(), tempResultsDir, false);

        } catch (Exception e) {
            long durationMillis = System.currentTimeMillis() - startTime;
            String errorMsg = "ERROR: Docker execution failed: " + e.getMessage();
            System.out.println(errorMsg);
            output.append(errorMsg).append(System.lineSeparator());
            return new ExecutionResult(false, -1, durationMillis, output.toString(), tempResultsDir, false);

        } finally {
            // 8. Always clean up container
            try {
                List<String> rmCmd = List.of(dockerExecutable, "rm", "-f", containerName);
                runProcess(rmCmd, new StringBuilder());
            } catch (Exception ignored) {
            }
        }
    }

    private int runProcess(List<String> cmd, StringBuilder outputCapture) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(cmd);
        configureEnvironment(pb);
        pb.redirectErrorStream(true);
        Process p = pb.start();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
            String l;
            while ((l = r.readLine()) != null) {
                outputCapture.append(l).append(System.lineSeparator());
            }
        }
        p.waitFor();
        return p.exitValue();
    }

    private static void configureEnvironment(ProcessBuilder pb) {
        String userHome = System.getProperty("user.home");
        String dockerBin = userHome + "\\AppData\\Local\\Programs\\DockerDesktop\\resources\\bin";
        String dockerDir = userHome + "\\AppData\\Local\\Programs\\DockerDesktop";
        String currentPath = pb.environment().getOrDefault("PATH", System.getenv("PATH"));
        if (currentPath == null) currentPath = "";
        pb.environment().put("PATH", dockerBin + ";" + dockerDir + ";" + currentPath);
    }

    private static String resolveDockerExecutable() {
        String custom = System.getenv("DOCKER_BIN");
        if (custom != null && !custom.isBlank() && Files.exists(Path.of(custom))) {
            return custom;
        }

        // Try user AppData Docker Desktop path on Windows first
        String userHome = System.getProperty("user.home");
        Path userDocker = Path.of(userHome, "AppData", "Local", "Programs", "DockerDesktop", "resources", "bin", "docker.exe");
        if (Files.exists(userDocker)) {
            return userDocker.toAbsolutePath().toString();
        }

        // Try Program Files path on Windows
        Path progFilesDocker = Path.of("C:", "Program Files", "Docker", "Docker", "resources", "bin", "docker.exe");
        if (Files.exists(progFilesDocker)) {
            return progFilesDocker.toAbsolutePath().toString();
        }

        // Try standard PATH
        try {
            Process p = new ProcessBuilder("docker", "--version").start();
            if (p.waitFor(2, TimeUnit.SECONDS) && p.exitValue() == 0) {
                return "docker";
            }
        } catch (Exception ignored) {
        }

        return "docker";
    }
}

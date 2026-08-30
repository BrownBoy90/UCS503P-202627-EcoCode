package com.ecocode.build;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class BuildEngineTest {

    private static final String SUCCESSFUL_PROJECT_PATH =
            "C:\\Users\\Rakesh Rawani\\OneDrive\\Desktop\\hello-world-gradle\\hello-world-gradle";

    @Test
    void testSuccessfulBuild() {
        Path projectPath = Path.of(SUCCESSFUL_PROJECT_PATH);
        assertTrue(Files.exists(projectPath), "Successful target project must exist at: " + SUCCESSFUL_PROJECT_PATH);

        BuildEngine engine = new BuildEngine(ExecutionMode.LOCAL);
        BuildResult result = engine.runBuild(projectPath);

        assertNotNull(result, "BuildResult should not be null");
        assertTrue(result.isSuccess(), "Build should be successful (true)");
        assertEquals(1, result.getTestsRun(), "Expected 1 test run");
        assertEquals(1, result.getTestsPassed(), "Expected 1 test passed");
        assertEquals(0, result.getTestsFailed(), "Expected 0 tests failed");
    }

    @Test
    void testFailingBuild(@TempDir Path tempDir) throws IOException {
        Path srcProject = Path.of(SUCCESSFUL_PROJECT_PATH);
        assertTrue(Files.exists(srcProject), "Source successful target project must exist");

        // Copy source project to temporary directory, skipping .gradle and build folders
        copyDirectory(srcProject, tempDir);

        // Find AppTest.java in the temporary copy and modify it to cause a failure.
        Path appTestPath = tempDir.resolve("src").resolve("test").resolve("java")
                .resolve("com").resolve("example").resolve("AppTest.java");
        assertTrue(Files.exists(appTestPath), "Copied AppTest.java must exist");

        String content = Files.readString(appTestPath);
        // Replace assertion so that it fails intentionally
        String modifiedContent = content.replace(
                "assertEquals(\"Hello, World!\", classUnderTest.getGreeting(),",
                "assertEquals(\"Intentionally Failing Greeting\", classUnderTest.getGreeting(),"
        );
        Files.writeString(appTestPath, modifiedContent);

        BuildEngine engine = new BuildEngine(ExecutionMode.LOCAL);
        BuildResult result = engine.runBuild(tempDir);

        assertNotNull(result, "BuildResult should not be null");
        assertFalse(result.isSuccess(), "Build should be failing (false)");
        assertEquals(1, result.getTestsRun(), "Expected 1 test run");
        assertEquals(0, result.getTestsPassed(), "Expected 0 tests passed");
        assertEquals(1, result.getTestsFailed(), "Expected 1 test failed");
    }

    @Test
    void testMissingProjectPath() {
        Path nonexistentPath = Path.of("C:\\nonexistent_project_path_xyz_" + System.currentTimeMillis());
        assertFalse(Files.exists(nonexistentPath), "Non-existent path must not exist");

        BuildEngine engine = new BuildEngine(ExecutionMode.LOCAL);
        BuildResult result = engine.runBuild(nonexistentPath);

        assertNotNull(result, "BuildResult should not be null");
        assertFalse(result.isSuccess(), "Build should not be successful");
        assertEquals(0, result.getTestsRun(), "Tests run should be 0");
        assertEquals(0, result.getTestsPassed(), "Tests passed should be 0");
        assertEquals(0, result.getTestsFailed(), "Tests failed should be 0");
    }

    private void copyDirectory(Path source, Path target) throws IOException {
        Files.walk(source).forEach(path -> {
            Path relPath = source.relativize(path);
            // Skip gradle build-specific directories to keep the build clean and fast
            if (isExcluded(relPath)) {
                return;
            }
            try {
                Path dest = target.resolve(relPath);
                if (Files.isDirectory(path)) {
                    if (!Files.exists(dest)) {
                        Files.createDirectories(dest);
                    }
                } else {
                    Files.copy(path, dest, StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException e) {
                throw new RuntimeException("Failed to copy path: " + path, e);
            }
        });
    }

    private boolean isExcluded(Path relPath) {
        for (int i = 0; i < relPath.getNameCount(); i++) {
            String name = relPath.getName(i).toString();
            if (name.equals(".gradle") || name.equals("build")) {
                return true;
            }
        }
        return false;
    }
}

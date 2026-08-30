package com.ecocode.build;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class GradleTestResultParserTest {

    @Test
    void testParseSingleXmlFile(@TempDir Path tempDir) throws IOException {
        // Create directory structure: build/test-results/test/
        Path testDir = tempDir.resolve("build").resolve("test-results").resolve("test");
        Files.createDirectories(testDir);

        // Write a mock XML file with 5 tests, 1 failure, 1 error, 1 skipped.
        // Therefore: run = 5, failed = 2 (failures + errors), skipped = 1, passed = 5 - 2 - 1 = 2.
        String xmlContent = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<testsuite name=\"com.example.AppTest\" tests=\"5\" failures=\"1\" errors=\"1\" skipped=\"1\" time=\"0.05\">\n"
                + "  <testcase name=\"test1\" classname=\"com.example.AppTest\" time=\"0.01\"/>\n"
                + "</testsuite>";
        Files.writeString(testDir.resolve("TEST-com.example.AppTest.xml"), xmlContent);

        GradleTestResultParser parser = new GradleTestResultParser();
        BuildResult result = parser.parse(tempDir, true, 1200L, "Sample Console Output");

        assertTrue(result.isSuccess(), "Success should match input success flag");
        assertEquals(5, result.getTestsRun(), "Tests run should be 5");
        assertEquals(2, result.getTestsFailed(), "Tests failed should be 2 (1 failure + 1 error)");
        assertEquals(2, result.getTestsPassed(), "Tests passed should be 2 (5 total - 2 failed - 1 skipped)");
        assertEquals(1200L, result.getDurationMillis(), "Duration should match input");
        assertEquals("Sample Console Output", result.getRawOutput(), "Raw output should match input");
    }

    @Test
    void testParseMultipleXmlFilesAndAggregation(@TempDir Path tempDir) throws IOException {
        Path testDir = tempDir.resolve("build").resolve("test-results").resolve("test");
        Files.createDirectories(testDir);

        // File 1: tests=3, failures=0, errors=0, skipped=0 -> run=3, failed=0, skipped=0, passed=3
        String xmlContent1 = "<testsuite name=\"com.example.FirstTest\" tests=\"3\" failures=\"0\" errors=\"0\" skipped=\"0\">\n"
                + "</testsuite>";
        // File 2: tests=7, failures=2, errors=1, skipped=1 -> run=7, failed=3, skipped=1, passed=3
        String xmlContent2 = "<testsuite name=\"com.example.SecondTest\" tests=\"7\" failures=\"2\" errors=\"1\" skipped=\"1\">\n"
                + "</testsuite>";

        Files.writeString(testDir.resolve("TEST-com.example.FirstTest.xml"), xmlContent1);
        Files.writeString(testDir.resolve("TEST-com.example.SecondTest.xml"), xmlContent2);

        GradleTestResultParser parser = new GradleTestResultParser();
        // Aggregated: run = 3 + 7 = 10; failed = 0 + 3 = 3; skipped = 0 + 1 = 1; passed = 10 - 3 - 1 = 6.
        BuildResult result = parser.parse(tempDir, true, 2000L, "Console Output");

        assertEquals(10, result.getTestsRun(), "Aggregated tests run should be 10");
        assertEquals(3, result.getTestsFailed(), "Aggregated tests failed should be 3");
        assertEquals(6, result.getTestsPassed(), "Aggregated tests passed should be 6");
    }

    @Test
    void testParseVerifyNotHardcoded(@TempDir Path tempDir) throws IOException {
        Path testDir = tempDir.resolve("build").resolve("test-results").resolve("test");
        Files.createDirectories(testDir);

        // Using different numbers to prove they are dynamically read and not hardcoded
        int dynamicTests = 12;
        int dynamicFailures = 4;
        int dynamicErrors = 1;
        int dynamicSkipped = 2;
        // Expected passed: 12 - 5 - 2 = 5

        String xmlContent = String.format(
                "<testsuite tests=\"%d\" failures=\"%d\" errors=\"%d\" skipped=\"%d\">\n</testsuite>",
                dynamicTests, dynamicFailures, dynamicErrors, dynamicSkipped
        );
        Files.writeString(testDir.resolve("TEST-dynamic.xml"), xmlContent);

        GradleTestResultParser parser = new GradleTestResultParser();
        BuildResult result = parser.parse(tempDir, true, 800L, "");

        assertEquals(dynamicTests, result.getTestsRun());
        assertEquals(dynamicFailures + dynamicErrors, result.getTestsFailed());
        assertEquals(dynamicTests - (dynamicFailures + dynamicErrors) - dynamicSkipped, result.getTestsPassed());
    }

    @Test
    void testParseMissingFolder(@TempDir Path tempDir) {
        // We do not create build/test-results/test/ directory in this test
        GradleTestResultParser parser = new GradleTestResultParser();
        BuildResult result = parser.parse(tempDir, true, 500L, "output");

        // The parser should handle it gracefully without crashing, returning 0 tests run/passed/failed
        assertTrue(result.isSuccess());
        assertEquals(0, result.getTestsRun());
        assertEquals(0, result.getTestsPassed());
        assertEquals(0, result.getTestsFailed());
    }
}

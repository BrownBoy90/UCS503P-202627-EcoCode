package com.ecocode.build;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class GradleTestResultParser {

    public BuildResult parse(
            Path projectPath,
            boolean success,
            long durationMillis,
            String rawOutput) {

        AtomicInteger testsRun = new AtomicInteger(0);
        AtomicInteger testsFailed = new AtomicInteger(0);
        AtomicInteger testsSkipped = new AtomicInteger(0);

        // Location of Gradle XML test results
        Path testResultsPath = projectPath
                .resolve("build")
                .resolve("test-results")
                .resolve("test");

        // If the standard nested path doesn't exist, check if projectPath itself contains results directly (e.g. extracted from container)
        if (!Files.exists(testResultsPath) && Files.exists(projectPath)) {
            testResultsPath = projectPath;
        }

        System.out.println();
        System.out.println("Test results folder:");
        System.out.println(testResultsPath);

        // Check whether the folder exists
        if (!Files.exists(testResultsPath)) {

            System.out.println("Test results folder does not exist.");

            return new BuildResult(
                    success,
                    0,
                    0,
                    0,
                    durationMillis,
                    rawOutput
            );
        }

        System.out.println("Test results folder found.");

        try {

            Files.walk(testResultsPath)
                    .filter(path -> path.toString().endsWith(".xml"))
                    .forEach(path -> {

                        System.out.println();
                        System.out.println("Reading test result file:");
                        System.out.println(path);

                        try {

                            String xmlContent =
                                    Files.readString(path);

                            /*
                             * Gradle/JUnit XML normally contains
                             * attributes such as:
                             *
                             * tests="1"
                             * failures="0"
                             * errors="0"
                             * skipped="0"
                             */

                            int tests =
                                    extractNumber(
                                            xmlContent,
                                            "tests"
                                    );

                            int failures =
                                    extractNumber(
                                            xmlContent,
                                            "failures"
                                    );

                            int errors =
                                    extractNumber(
                                            xmlContent,
                                            "errors"
                                    );

                            int skipped =
                                    extractNumber(
                                            xmlContent,
                                            "skipped"
                                    );

                            testsRun.addAndGet(tests);

                            testsFailed.addAndGet(
                                    failures + errors
                            );

                            testsSkipped.addAndGet(skipped);

                        } catch (IOException e) {

                            System.out.println(
                                    "Could not read test result file:"
                            );

                            System.out.println(path);

                            e.printStackTrace();
                        }
                    });

        } catch (IOException e) {

            System.out.println(
                    "Could not access test results folder."
            );

            e.printStackTrace();
        }

        // Calculate passed tests
        int testsPassed =
                testsRun.get()
                        - testsFailed.get()
                        - testsSkipped.get();

        // Safety check
        if (testsPassed < 0) {
            testsPassed = 0;
        }

        System.out.println();
        System.out.println("Parsed test results:");
        System.out.println(
                "Tests run     : " + testsRun.get()
        );
        System.out.println(
                "Tests passed  : " + testsPassed
        );
        System.out.println(
                "Tests failed  : " + testsFailed.get()
        );
        System.out.println(
                "Tests skipped : " + testsSkipped.get()
        );

        // Return the final BuildResult
        return new BuildResult(
                success,
                testsRun.get(),
                testsPassed,
                testsFailed.get(),
                durationMillis,
                rawOutput
        );
    }


    /*
     * Extract a number from XML.
     *
     * Example:
     *
     * tests="1"
     *
     * Calling:
     *
     * extractNumber(xml, "tests")
     *
     * returns:
     *
     * 1
     */
    private int extractNumber(
            String xml,
            String attributeName) {

        Pattern pattern =
                Pattern.compile(
                        attributeName + "=\"(\\d+)\""
                );

        Matcher matcher =
                pattern.matcher(xml);

        if (matcher.find()) {

            return Integer.parseInt(
                    matcher.group(1)
            );
        }

        return 0;
    }
}
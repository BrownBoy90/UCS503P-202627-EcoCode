package com.ecocode.build;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

public class BuildResultTest {

    @Test
    void testConstructorAndGetters_SuccessCase() {
        BuildResult result = new BuildResult(true, 10, 8, 2, 1500L, "Build successful output");

        assertTrue(result.isSuccess(), "Success flag should be true");
        assertEquals(10, result.getTestsRun(), "Tests run should match constructor input");
        assertEquals(8, result.getTestsPassed(), "Tests passed should match constructor input");
        assertEquals(2, result.getTestsFailed(), "Tests failed should match constructor input");
        assertEquals(1500L, result.getDurationMillis(), "Duration should match constructor input");
        assertEquals("Build successful output", result.getRawOutput(), "Raw output should match constructor input");
    }

    @Test
    void testConstructorAndGetters_FailureCase() {
        BuildResult result = new BuildResult(false, 5, 2, 3, 500L, "Build failure output");

        assertFalse(result.isSuccess(), "Success flag should be false");
        assertEquals(5, result.getTestsRun(), "Tests run should match constructor input");
        assertEquals(2, result.getTestsPassed(), "Tests passed should match constructor input");
        assertEquals(3, result.getTestsFailed(), "Tests failed should match constructor input");
        assertEquals(500L, result.getDurationMillis(), "Duration should match constructor input");
        assertEquals("Build failure output", result.getRawOutput(), "Raw output should match constructor input");
    }
}

package com.ecocode.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

public class DatabaseConfigTest {

    @Test
    void testValidDefaultConfig() {
        DatabaseConfig config = new DatabaseConfig(() -> true, "TestWorkload");
        assertNotNull(config.getWorkload());
        assertEquals("TestWorkload", config.getWorkloadName());
        assertEquals(DatabaseConfig.DEFAULT_SLOW_QUERY_THRESHOLD_MS, config.getSlowQueryThresholdMillis());
        assertEquals(DatabaseConfig.DEFAULT_N_PLUS_ONE_THRESHOLD, config.getNPlusOneThreshold());
        assertTrue(config.isCaptureCallerStackTrace());
        assertEquals(1, config.getMeasuredRuns());
    }

    @Test
    void testCustomConfig() {
        DatabaseConfig config = new DatabaseConfig(
                () -> true,
                "CustomWorkload",
                150L,
                5,
                false,
                3
        );
        assertEquals("CustomWorkload", config.getWorkloadName());
        assertEquals(150L, config.getSlowQueryThresholdMillis());
        assertEquals(5, config.getNPlusOneThreshold());
        assertEquals(3, config.getMeasuredRuns());
    }

    @Test
    void testNullWorkloadThrowsException() {
        assertThrows(IllegalArgumentException.class, () -> new DatabaseConfig(null, "Test"));
    }

    @Test
    void testNegativeSlowQueryThresholdThrowsException() {
        assertThrows(IllegalArgumentException.class, () -> new DatabaseConfig(
                () -> true, "Test", -10L, 3, true, 1
        ));
    }

    @Test
    void testInvalidNPlusOneThresholdThrowsException() {
        assertThrows(IllegalArgumentException.class, () -> new DatabaseConfig(
                () -> true, "Test", 50L, 1, true, 1
        ));
    }

    @Test
    void testInvalidMeasuredRunsThrowsException() {
        assertThrows(IllegalArgumentException.class, () -> new DatabaseConfig(
                () -> true, "Test", 50L, 3, true, 0
        ));
    }
}

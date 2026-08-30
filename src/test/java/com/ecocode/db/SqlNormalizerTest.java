package com.ecocode.db;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

public class SqlNormalizerTest {

    @Test
    void testNormalizeEmptyAndNull() {
        assertEquals("", SqlNormalizer.normalize(null));
        assertEquals("", SqlNormalizer.normalize(""));
        assertEquals("", SqlNormalizer.normalize("   \n\t  "));
    }

    @Test
    void testNormalizeNumericLiterals() {
        String sql = "SELECT * FROM users WHERE id = 42 AND age > 18";
        String normalized = SqlNormalizer.normalize(sql);
        assertEquals("SELECT * FROM users WHERE id = ? AND age > ?", normalized);
    }

    @Test
    void testNormalizeStringLiterals() {
        String sql = "SELECT * FROM users WHERE name = 'Alice Smith' AND email = 'alice@example.com'";
        String normalized = SqlNormalizer.normalize(sql);
        assertEquals("SELECT * FROM users WHERE name = ? AND email = ?", normalized);
    }

    @Test
    void testNormalizeEscapedStrings() {
        String sql = "SELECT * FROM customers WHERE note = 'O''Connor''s order'";
        String normalized = SqlNormalizer.normalize(sql);
        assertEquals("SELECT * FROM customers WHERE note = ?", normalized);
    }

    @Test
    void testNormalizeInClause() {
        String sql = "SELECT * FROM orders WHERE id IN (?, ?, ?)";
        String normalized = SqlNormalizer.normalize(sql);
        assertEquals("SELECT * FROM orders WHERE id IN (?)", normalized);
    }

    @Test
    void testNormalizeWhitespaceAndNewlines() {
        String sql = "SELECT\n  id,\n  name\nFROM\n  users\nWHERE\n  active = 1";
        String normalized = SqlNormalizer.normalize(sql);
        assertEquals("SELECT id, name FROM users WHERE active = ?", normalized);
    }

    @Test
    void testNormalizeInsertValues() {
        String sql = "INSERT INTO items (id, name, price) VALUES (101, 'Widget', 19.99)";
        String normalized = SqlNormalizer.normalize(sql);
        assertEquals("INSERT INTO items (id, name, price) VALUES (?, ?, ?)", normalized);
    }
}

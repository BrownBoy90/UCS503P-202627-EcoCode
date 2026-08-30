package com.ecocode.db;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Normalizes SQL query strings into canonical parameter-agnostic templates.
 *
 * <p><b>Normalization Strategy:</b></p>
 * <ul>
 *   <li>Collapses multiple consecutive whitespace characters and newlines into a single space.</li>
 *   <li>Replaces single-quoted string literals (e.g. {@code 'John Doe'}) with {@code '?'}.</li>
 *   <li>Replaces standalone numeric literals (e.g. {@code id = 42}) with {@code ?}.</li>
 *   <li>Consolidates variable-length {@code IN (?, ?, ...)} lists into {@code IN (?)}.</li>
 *   <li>Preserves SQL keywords, table identifiers, column names, join clauses, and operators.</li>
 * </ul>
 *
 * <p>This enables deterministic grouping of repetitive queries to detect N+1 query patterns
 * without altering SQL query structure or semantics.</p>
 */
public final class SqlNormalizer {

    // Matches single-quoted string literals (handling escaped quotes '')
    private static final Pattern STRING_LITERAL_PATTERN = Pattern.compile("'(?:''|[^'])*'");

    // Matches integer and floating point numbers (avoiding identifier parts)
    private static final Pattern NUMERIC_LITERAL_PATTERN = Pattern.compile("(?<=\\s|=|<|>|!|\\(|,)\\b\\d+(?:\\.\\d+)?\\b");

    // Matches IN lists containing multiple ? or literals: e.g., IN (?, ?, ?) or IN (1, 2, 3)
    private static final Pattern IN_LIST_PATTERN = Pattern.compile("(?i)\\bIN\\s*\\(\\s*\\?(?:\\s*,\\s*\\?)+\\s*\\)");

    // Matches multiple whitespace characters
    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s+");

    private SqlNormalizer() {
        // Utility class
    }

    /**
     * Normalizes a raw SQL string into a template where literals are replaced with parameter markers.
     *
     * @param sql the raw SQL query to normalize.
     * @return the normalized SQL template, or empty string if input is null/empty.
     */
    public static String normalize(String sql) {
        if (sql == null || sql.isBlank()) {
            return "";
        }

        // Step 1: Replace string literals with '?'
        String normalized = STRING_LITERAL_PATTERN.matcher(sql).replaceAll("?");

        // Step 2: Replace numeric literals with ?
        normalized = NUMERIC_LITERAL_PATTERN.matcher(normalized).replaceAll("?");

        // Step 3: Normalize whitespace and collapse newlines/tabs
        normalized = WHITESPACE_PATTERN.matcher(normalized.trim()).replaceAll(" ");

        // Step 4: Normalize IN (?, ?, ...) lists to IN (?)
        normalized = IN_LIST_PATTERN.matcher(normalized).replaceAll("IN (?)");

        return normalized.trim();
    }
}

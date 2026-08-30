package com.ecocode.db;

/**
 * Categorizes database operations by their primary SQL statement type.
 */
public enum QueryType {
    SELECT,
    INSERT,
    UPDATE,
    DELETE,
    DDL,
    OTHER;

    /**
     * Determines the {@link QueryType} from the beginning of a SQL string.
     *
     * @param sql the SQL statement string.
     * @return the resolved {@link QueryType}, or {@link #OTHER} if unrecognizable or null.
     */
    public static QueryType fromSql(String sql) {
        if (sql == null || sql.isBlank()) {
            return OTHER;
        }
        String trimmed = sql.trim().toUpperCase();
        if (trimmed.startsWith("SELECT") || trimmed.startsWith("WITH")) {
            return SELECT;
        } else if (trimmed.startsWith("INSERT")) {
            return INSERT;
        } else if (trimmed.startsWith("UPDATE")) {
            return UPDATE;
        } else if (trimmed.startsWith("DELETE")) {
            return DELETE;
        } else if (trimmed.startsWith("CREATE") || trimmed.startsWith("ALTER")
                || trimmed.startsWith("DROP") || trimmed.startsWith("TRUNCATE")) {
            return DDL;
        }
        return OTHER;
    }
}

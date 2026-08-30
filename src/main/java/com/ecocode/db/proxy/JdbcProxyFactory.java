package com.ecocode.db.proxy;

import com.ecocode.db.DatabaseContext;
import com.ecocode.db.QueryRecord;
import com.ecocode.db.QueryType;
import com.ecocode.db.SqlNormalizer;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;

/**
 * Factory for creating dynamic JDBC proxy wrappers around Connections, Statements,
 * and PreparedStatements.
 *
 * <p>Using dynamic reflection proxies guarantees full forward and backward compatibility
 * with all standard JDBC interfaces (JDBC 3/4/4.2/4.3) across different database drivers
 * without fragile method stubbing.</p>
 */
public final class JdbcProxyFactory {

    private JdbcProxyFactory() {
        // Utility factory
    }

    /**
     * Wraps a {@link Connection} to return proxied statements.
     */
    public static Connection wrapConnection(Connection delegate) {
        if (delegate == null) return null;
        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                new ConnectionInvocationHandler(delegate)
        );
    }

    /**
     * Wraps a {@link Statement} to intercept SQL executions.
     */
    public static Statement wrapStatement(Statement delegate) {
        if (delegate == null) return null;
        return (Statement) Proxy.newProxyInstance(
                Statement.class.getClassLoader(),
                new Class<?>[]{Statement.class},
                new StatementInvocationHandler(delegate, null)
        );
    }

    /**
     * Wraps a {@link PreparedStatement} to intercept SQL executions with pre-bound SQL.
     */
    public static PreparedStatement wrapPreparedStatement(PreparedStatement delegate, String sql) {
        if (delegate == null) return null;
        return (PreparedStatement) Proxy.newProxyInstance(
                PreparedStatement.class.getClassLoader(),
                new Class<?>[]{PreparedStatement.class},
                new StatementInvocationHandler(delegate, sql)
        );
    }

    /**
     * Wraps a {@link CallableStatement} to intercept stored procedure executions.
     */
    public static CallableStatement wrapCallableStatement(CallableStatement delegate, String sql) {
        if (delegate == null) return null;
        return (CallableStatement) Proxy.newProxyInstance(
                CallableStatement.class.getClassLoader(),
                new Class<?>[]{CallableStatement.class},
                new StatementInvocationHandler(delegate, sql)
        );
    }

    private static class ConnectionInvocationHandler implements InvocationHandler {
        private final Connection delegate;

        public ConnectionInvocationHandler(Connection delegate) {
            this.delegate = delegate;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            String name = method.getName();
            try {
                Object result = method.invoke(delegate, args);

                if ("createStatement".equals(name) && result instanceof Statement) {
                    return wrapStatement((Statement) result);
                } else if ("prepareStatement".equals(name) && result instanceof PreparedStatement) {
                    String sql = (args != null && args.length > 0 && args[0] instanceof String)
                            ? (String) args[0]
                            : null;
                    return wrapPreparedStatement((PreparedStatement) result, sql);
                } else if ("prepareCall".equals(name) && result instanceof CallableStatement) {
                    String sql = (args != null && args.length > 0 && args[0] instanceof String)
                            ? (String) args[0]
                            : null;
                    return wrapCallableStatement((CallableStatement) result, sql);
                }

                return result;
            } catch (InvocationTargetException e) {
                throw e.getTargetException();
            }
        }
    }

    private static class StatementInvocationHandler implements InvocationHandler {
        private final Statement delegate;
        private final String preparedSql;

        public StatementInvocationHandler(Statement delegate, String preparedSql) {
            this.delegate = delegate;
            this.preparedSql = preparedSql;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            String name = method.getName();

            // Intercept query execution methods: executeQuery, executeUpdate, execute, executeBatch, executeLargeUpdate
            boolean isExecution = name.startsWith("execute");

            if (!isExecution) {
                try {
                    return method.invoke(delegate, args);
                } catch (InvocationTargetException e) {
                    throw e.getTargetException();
                }
            }

            // Determine the SQL being executed
            String sql = preparedSql;
            if (args != null && args.length > 0 && args[0] instanceof String) {
                sql = (String) args[0];
            } else if (sql == null && "executeBatch".equals(name)) {
                sql = "[BATCH STATEMENT]";
            }

            if (sql == null || sql.isBlank()) {
                sql = "[UNSPECIFIED SQL]";
            }

            long startEpoch = System.currentTimeMillis();
            long startNanos = System.nanoTime();
            boolean success = false;
            String failureMessage = null;
            Object result = null;

            try {
                result = method.invoke(delegate, args);
                success = true;
                return result;
            } catch (InvocationTargetException e) {
                Throwable cause = e.getTargetException();
                failureMessage = cause.getClass().getSimpleName() + ": " + cause.getMessage();
                throw cause;
            } finally {
                long durationNanos = System.nanoTime() - startNanos;

                // Inspect stack trace for application caller and repository identity
                StackTraceInspector.CallerLocation caller = StackTraceInspector.inspect();

                String normalized = SqlNormalizer.normalize(sql);
                QueryType type = QueryType.fromSql(sql);

                QueryRecord record = new QueryRecord(
                        sql,
                        normalized,
                        type,
                        durationNanos,
                        startEpoch,
                        success,
                        failureMessage,
                        caller.getClassName(),
                        caller.getMethodName(),
                        caller.getLineNumber(),
                        caller.getRepositoryIdentity()
                );

                DatabaseContext.recordQuery(record);
            }
        }
    }
}

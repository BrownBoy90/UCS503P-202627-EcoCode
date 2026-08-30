package com.ecocode.db.proxy;

/**
 * Utility for extracting calling application class, method, and repository identity
 * from the execution thread stack trace.
 */
public final class StackTraceInspector {

    private StackTraceInspector() {
        // Utility class
    }

    /**
     * Caller details extracted from the stack trace.
     */
    public static final class CallerLocation {
        private final String className;
        private final String methodName;
        private final int lineNumber;
        private final String repositoryIdentity;

        public CallerLocation(String className, String methodName, int lineNumber, String repositoryIdentity) {
            this.className = className;
            this.methodName = methodName;
            this.lineNumber = lineNumber;
            this.repositoryIdentity = repositoryIdentity;
        }

        public String getClassName() {
            return className;
        }

        public String getMethodName() {
            return methodName;
        }

        public int getLineNumber() {
            return lineNumber;
        }

        public String getRepositoryIdentity() {
            return repositoryIdentity;
        }
    }

    /**
     * Inspects the current stack trace to identify the application caller and repository identity.
     *
     * @return a {@link CallerLocation} populated with genuine observable stack information, or nulls if undetected.
     */
    public static CallerLocation inspect() {
        StackTraceElement[] elements = Thread.currentThread().getStackTrace();
        if (elements == null || elements.length == 0) {
            return new CallerLocation(null, null, -1, null);
        }

        String callerClass = null;
        String callerMethod = null;
        int callerLine = -1;
        String repositoryIdentity = null;

        for (StackTraceElement elem : elements) {
            String cls = elem.getClassName();
            if (isInfrastructureClass(cls)) {
                continue;
            }

            // First non-infrastructure frame is our immediate application caller
            if (callerClass == null) {
                callerClass = cls;
                callerMethod = elem.getMethodName();
                callerLine = elem.getLineNumber();
            }

            // Check if this frame or any outer application frame represents a Repository or DAO
            if (isRepositoryClass(cls) && repositoryIdentity == null) {
                repositoryIdentity = cls + "." + elem.getMethodName();
            }

            // Once both caller and repository are identified, we can stop
            if (callerClass != null && repositoryIdentity != null) {
                break;
            }
        }

        // If repository wasn't found in a separate frame, check if caller itself is a repository
        if (callerClass != null && repositoryIdentity == null && isRepositoryClass(callerClass)) {
            repositoryIdentity = callerClass + "." + callerMethod;
        }

        return new CallerLocation(callerClass, callerMethod, callerLine, repositoryIdentity);
    }

    private static boolean isInfrastructureClass(String className) {
        if (className == null) return true;
        return className.startsWith("java.")
                || className.startsWith("javax.")
                || className.startsWith("jdk.")
                || className.startsWith("sun.")
                || className.startsWith("org.h2.")
                || className.startsWith("com.mysql.")
                || className.startsWith("org.postgresql.")
                || className.startsWith("org.mariadb.")
                || className.startsWith("com.zaxxer.hikari.")
                || className.startsWith("org.apache.commons.dbcp")
                || className.startsWith("org.apache.tomcat.jdbc")
                || className.startsWith("com.ecocode.db.proxy.")
                || className.startsWith("com.ecocode.db.DatabaseContext")
                || className.startsWith("com.ecocode.db.SqlNormalizer");
    }

    private static boolean isRepositoryClass(String className) {
        if (className == null) return false;
        String lower = className.toLowerCase();
        return lower.endsWith("repository")
                || lower.endsWith("repo")
                || lower.endsWith("dao")
                || lower.contains("repository")
                || lower.contains("dao");
    }
}

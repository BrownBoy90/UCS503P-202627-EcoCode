package com.ecocode.db;

import com.ecocode.benchmark.BenchmarkWorkload;
import com.ecocode.db.proxy.ProxyDataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.h2.jdbcx.JdbcDataSource;

/**
 * Demonstration driver for the M12 Database Analysis module.
 *
 * <p>Executes a realistic Spring-like target workload (Controller &rarr; Service &rarr; Repository &rarr; Database)
 * on an embedded in-memory H2 database through {@link ProxyDataSource} to measure:
 * <ul>
 *   <li>Queries per request</li>
 *   <li>Query execution durations</li>
 *   <li>Slow query detection</li>
 *   <li>Deterministic N+1 query pattern detection</li>
 *   <li>Repository invocations vs raw database queries</li>
 *   <li>Entity fetch summaries</li>
 * </ul>
 * </p>
 *
 * <p>Usage:
 * <pre>
 *   ./gradlew runM12Test
 * </pre>
 * </p>
 */
public class DatabaseMain {

    public static void main(String[] args) throws Exception {

        System.out.println();
        System.out.println("========================================");
        System.out.println("     EcoCode M12 Database Analysis      ");
        System.out.println("========================================");
        System.out.println();

        // ── 1. Initialize In-Memory Target Database ──────────────────────────
        JdbcDataSource rawDataSource = new JdbcDataSource();
        rawDataSource.setURL("jdbc:h2:mem:ecocode_db_demo;DB_CLOSE_DELAY=-1");
        rawDataSource.setUser("sa");
        rawDataSource.setPassword("");

        // Wrap with M12 ProxyDataSource for transparent JDBC query interception
        ProxyDataSource proxyDataSource = new ProxyDataSource(rawDataSource);

        // Seed schema and initial data
        initializeDatabase(proxyDataSource);

        // ── 2. Create Target Spring-Style Repositories and Services ──────────
        UserRepository userRepository = new UserRepository(proxyDataSource);
        OrderRepository orderRepository = new OrderRepository(proxyDataSource);
        OrderService orderService = new OrderService(userRepository, orderRepository);

        // ── 3. Define Workload Simulating Real Requests ──────────────────────
        // Simulates typical REST API calls:
        // - Request Flow A: Fetch user by ID (single fast query)
        // - Request Flow B: N+1 order retrieval (loads all users, then queries orders per user)
        // - Request Flow C: Heavy/Slow query analysis
        BenchmarkWorkload targetWorkload = () -> {
            // Flow A: Clean single query
            userRepository.findById(1);

            // Flow B: Service flow exhibiting N+1 query behavior
            orderService.getUserOrdersWithNPlusOne();

            // Flow C: Query triggering a slow query threshold evaluation
            orderRepository.findSlowReportingOrders();

            return true;
        };

        // ── 4. Configure and Execute Database Profiling ──────────────────────
        DatabaseConfig config = new DatabaseConfig(
                targetWorkload,
                "Spring Boot User & Order REST Flow",
                10L, // 10 ms slow query threshold for demo
                3,   // 3 repeated queries triggers N+1 detection
                true,
                1    // 1 measured request iteration
        );

        System.out.println("Workload             : " + config.getWorkloadName());
        System.out.println("Slow Query Threshold : " + config.getSlowQueryThresholdMillis() + " ms");
        System.out.println("N+1 Pattern Threshold: " + config.getNPlusOneThreshold() + " repetitions");
        System.out.println("\nExecuting database workload under M12 observation...\n");

        DatabaseProfiler profiler = new DatabaseProfiler();
        DatabaseAnalysisResult result = profiler.profile(config);

        // ── 5. Print Structured Terminal Report ──────────────────────────────
        System.out.println(result.toReport());

        // ── 6. Integration Architecture Notes ────────────────────────────────
        System.out.println("----------------------------------------------------------------");
        System.out.println("M10 / M11 / M14 Pipeline Integration Note:");
        System.out.println("M12 provides deep database-level telemetry that complements M10 benchmark");
        System.out.println("timings and M11 JFR JVM profiling. In M14, these results will be correlated");
        System.out.println("with AST models to generate energy-efficiency evidence reports.");
        System.out.println("----------------------------------------------------------------");
    }

    private static void initializeDatabase(ProxyDataSource ds) throws Exception {
        try (Connection conn = ds.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE users (id INT PRIMARY KEY, name VARCHAR(100), email VARCHAR(100));");
            stmt.execute("CREATE TABLE orders (id INT PRIMARY KEY, user_id INT, amount DECIMAL(10,2), status VARCHAR(20));");

            stmt.execute("INSERT INTO users VALUES (1, 'Alice Smith', 'alice@example.com');");
            stmt.execute("INSERT INTO users VALUES (2, 'Bob Jones', 'bob@example.com');");
            stmt.execute("INSERT INTO users VALUES (3, 'Charlie Brown', 'charlie@example.com');");
            stmt.execute("INSERT INTO users VALUES (4, 'Diana Prince', 'diana@example.com');");

            stmt.execute("INSERT INTO orders VALUES (101, 1, 150.00, 'COMPLETED');");
            stmt.execute("INSERT INTO orders VALUES (102, 1, 45.50, 'COMPLETED');");
            stmt.execute("INSERT INTO orders VALUES (103, 2, 299.99, 'PENDING');");
            stmt.execute("INSERT INTO orders VALUES (104, 3, 12.00, 'COMPLETED');");
            stmt.execute("INSERT INTO orders VALUES (105, 4, 89.00, 'SHIPPED');");
        }
    }

    // ── Target Application Classes (Controller / Service / Repository) ───────

    public static class UserRepository {
        private final ProxyDataSource dataSource;

        public UserRepository(ProxyDataSource dataSource) {
            this.dataSource = dataSource;
        }

        public String findById(int id) {
            long start = System.currentTimeMillis();
            try (Connection conn = dataSource.getConnection();
                 PreparedStatement ps = conn.prepareStatement("SELECT * FROM users WHERE id = ?")) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return rs.getString("name");
                    }
                }
            } catch (Exception e) {
                throw new RuntimeException(e);
            } finally {
                long duration = System.currentTimeMillis() - start;
                DatabaseContext.recordRepositoryCall(new RepositoryCallRecord("UserRepository", "findById", 1, duration, true));
                DatabaseContext.recordEntityFetch(new EntityFetchRecord("User", 1, "DIRECT_PK", "UserRepository"));
            }
            return null;
        }

        public List<Integer> findAllUserIds() {
            long start = System.currentTimeMillis();
            List<Integer> ids = new ArrayList<>();
            try (Connection conn = dataSource.getConnection();
                 PreparedStatement ps = conn.prepareStatement("SELECT id FROM users")) {
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        ids.add(rs.getInt("id"));
                    }
                }
            } catch (Exception e) {
                throw new RuntimeException(e);
            } finally {
                long duration = System.currentTimeMillis() - start;
                DatabaseContext.recordRepositoryCall(new RepositoryCallRecord("UserRepository", "findAllUserIds", 1, duration, true));
                DatabaseContext.recordEntityFetch(new EntityFetchRecord("User", ids.size(), "ALL_USERS", "UserRepository"));
            }
            return ids;
        }
    }

    public static class OrderRepository {
        private final ProxyDataSource dataSource;

        public OrderRepository(ProxyDataSource dataSource) {
            this.dataSource = dataSource;
        }

        public List<String> findByUserId(int userId) {
            long start = System.currentTimeMillis();
            List<String> orders = new ArrayList<>();
            try (Connection conn = dataSource.getConnection();
                 PreparedStatement ps = conn.prepareStatement("SELECT * FROM orders WHERE user_id = ?")) {
                ps.setInt(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        orders.add(rs.getString("status"));
                    }
                }
            } catch (Exception e) {
                throw new RuntimeException(e);
            } finally {
                long duration = System.currentTimeMillis() - start;
                DatabaseContext.recordRepositoryCall(new RepositoryCallRecord("OrderRepository", "findByUserId", 1, duration, true));
                DatabaseContext.recordEntityFetch(new EntityFetchRecord("Order", orders.size(), "LAZY_CHILD", "OrderRepository"));
            }
            return orders;
        }

        public void findSlowReportingOrders() {
            long start = System.currentTimeMillis();
            // Executes an intensive analytical SQL query taking real database engine processing time
            try (Connection conn = dataSource.getConnection();
                 PreparedStatement ps = conn.prepareStatement(
                         "SELECT COUNT(*) FROM SYSTEM_RANGE(1, 1500000) r JOIN users u ON u.id = 1")) {
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        rs.getLong(1);
                    }
                }
            } catch (Exception e) {
                throw new RuntimeException(e);
            } finally {
                long duration = System.currentTimeMillis() - start;
                DatabaseContext.recordRepositoryCall(new RepositoryCallRecord("OrderRepository", "findSlowReportingOrders", 1, duration, true));
            }
        }
    }

    public static class OrderService {
        private final UserRepository userRepository;
        private final OrderRepository orderRepository;

        public OrderService(UserRepository userRepository, OrderRepository orderRepository) {
            this.userRepository = userRepository;
            this.orderRepository = orderRepository;
        }

        public void getUserOrdersWithNPlusOne() {
            // 1 Initial query to get all user IDs
            List<Integer> userIds = userRepository.findAllUserIds();

            // N sequential child queries (classic N+1 pattern)
            for (Integer id : userIds) {
                orderRepository.findByUserId(id);
            }
        }
    }
}

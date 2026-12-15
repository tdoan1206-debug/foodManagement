import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Pattern;

/** Initialize a NEW test database only. Run from the project root with the MySQL JDBC driver on the classpath. */
public class InitializeTestDatabase {
    private static final String DATABASE = "food_management_test";
    private static final Set<String> TABLES = Set.of("roles", "users", "restaurant_tables", "categories",
            "promotions", "foods", "orders", "order_details", "invoices");

    public static void main(String[] args) throws Exception {
        List<String> schema = checkedStatements(Path.of("database/schema.sql"), true);
        List<String> seed = checkedStatements(Path.of("database/seed.sql"), false);
        if (args.length == 1 && args[0].equals("--validate")) {
            System.out.println("Validated schema and seed statements. No database connection opened.");
            return;
        }
        boolean existing = args.length == 1 && args[0].equals("--initialize-empty");
        if (args.length != 0 && !existing) throw new IllegalArgumentException("Use --validate, --initialize-empty, or no arguments.");
        Properties config = new Properties();
        try (var reader = Files.newBufferedReader(Path.of("database-test.properties"))) {
            config.load(reader);
        }
        String url = config.getProperty("db.url", "");
        if (!url.matches("jdbc:mysql://[^/?#]+/food_management_test(?:\\?[^#]*)?")) {
            throw new IllegalArgumentException("The JDBC URL must select food_management_test.");
        }
        String serverUrl = url.replaceFirst("/food_management_test(?=\\?|$)", "/");
        String username = config.getProperty("db.username");
        String password = config.getProperty("db.password");
        if (username == null || password == null || username.equals("CHANGE_ME") || password.equals("CHANGE_ME")) {
            throw new IllegalArgumentException("Configure a local test account first.");
        }
        if (existing) {
            try (Connection connection = DriverManager.getConnection(url, username, password)) {
                if (!DATABASE.equals(database(connection))) throw new IllegalStateException("Unexpected database.");
                try (var statement = connection.createStatement();
                     var result = statement.executeQuery("SELECT CURRENT_USER()")) {
                    result.next();
                    if (!result.getString(1).startsWith("food_test@")) {
                        throw new IllegalStateException("Use the dedicated food_test account.");
                    }
                }
                for (String metadata : List.of("TABLES", "ROUTINES", "EVENTS", "TRIGGERS")) {
                    String column = switch (metadata) {
                        case "TABLES" -> "TABLE_SCHEMA";
                        case "ROUTINES" -> "ROUTINE_SCHEMA";
                        case "EVENTS" -> "EVENT_SCHEMA";
                        default -> "TRIGGER_SCHEMA";
                    };
                    try (var statement = connection.createStatement();
                         var result = statement.executeQuery("SELECT COUNT(*) FROM information_schema." + metadata
                                 + " WHERE " + column + " = DATABASE()")) {
                        result.next();
                        if (result.getLong(1) != 0) throw new IllegalStateException("Test database is not empty; inspect it manually.");
                    }
                }
                initialize(connection, schema, seed);
            }
            System.out.println("Initialized empty food_management_test.");
            return;
        }
        try (Connection connection = DriverManager.getConnection(serverUrl, username, password)) {
            if (database(connection) != null) throw new IllegalStateException("Unexpected server database.");
            try (var statement = connection.createStatement();
                 var result = statement.executeQuery("SELECT COUNT(*) FROM information_schema.SCHEMATA "
                         + "WHERE SCHEMA_NAME = 'food_management_test'")) {
                result.next();
                if (result.getInt(1) != 0) throw new IllegalStateException("Test database already exists; inspect it manually.");
            }
            // Without IF NOT EXISTS, a concurrent creation fails safely.
            try (var statement = connection.createStatement()) {
                statement.executeUpdate("CREATE DATABASE food_management_test CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci");
            }
        }
        try (Connection connection = DriverManager.getConnection(url, username, password)) {
            initialize(connection, schema, seed);
        }
        System.out.println("Initialized food_management_test.");
    }

    private static void initialize(Connection connection, List<String> schema, List<String> seed) throws Exception {
        for (String sql : schema) executeInTestDatabase(connection, sql);
        connection.setAutoCommit(false);
        try {
            for (String sql : seed) executeInTestDatabase(connection, sql);
            connection.commit();
        } catch (Exception failure) {
            try { connection.rollback(); } catch (Exception rollbackFailure) { failure.addSuppressed(rollbackFailure); }
            throw failure;
        }
    }

    private static String database(Connection connection) throws Exception {
        try (var statement = connection.createStatement(); var result = statement.executeQuery("SELECT DATABASE()")) {
            result.next();
            return result.getString(1);
        }
    }

    private static void executeInTestDatabase(Connection connection, String sql) throws Exception {
        if (!DATABASE.equals(database(connection))) throw new IllegalStateException("Unexpected database.");
        try (var statement = connection.createStatement()) { statement.execute(sql); }
    }

    private static List<String> checkedStatements(Path path, boolean schema) throws Exception {
        List<String> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        int uses = 0;
        int creates = 0;
        for (String sql : splitStatements(Files.readString(path))) {
            if (sql.equalsIgnoreCase("USE food_management")) { uses++; continue; }
            if (schema && sql.matches("(?is)CREATE DATABASE IF NOT EXISTS food_management\\s+"
                    + "CHARACTER SET utf8mb4\\s+COLLATE utf8mb4_0900_ai_ci")) { creates++; continue; }
            String checked = sql.replaceAll("(?i)ON (?:DELETE|UPDATE) RESTRICT", "");
            if (Pattern.compile("(?i)\\bfood_management\\b|\\b(?:DROP|ALTER|TRUNCATE|DELETE|REPLACE|GRANT|CALL|LOAD|OUTFILE|DATABASE|SCHEMA|USE)\\b|[\\x60.]")
                    .matcher(checked.replaceAll("(?<=\\d)\\.(?=\\d)", "")).find()) {
                throw new IllegalStateException("Unexpected SQL directive in " + path);
            }
            var match = Pattern.compile(schema ? "(?is)^CREATE TABLE IF NOT EXISTS\\s+(\\w+)\\s*\\("
                    : "(?is)^INSERT INTO\\s+(\\w+)\\s*\\(").matcher(sql);
            if (!match.find() || !TABLES.contains(match.group(1)) || !seen.add(match.group(1))) {
                throw new IllegalStateException("Unexpected SQL statement in " + path);
            }
            result.add(sql);
        }
        if (!seen.equals(TABLES) || uses != 1 || creates != (schema ? 1 : 0)) {
            throw new IllegalStateException("Unexpected SQL layout in " + path);
        }
        return result;
    }

    private static List<String> splitStatements(String source) {
        if (source.contains("/*") || source.indexOf('\0') >= 0) throw new IllegalStateException("Unsupported SQL.");
        List<String> statements = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < source.length(); i++) {
            char ch = source.charAt(i);
            if (!quoted && ch == '-' && i + 1 < source.length() && source.charAt(i + 1) == '-') {
                while (i < source.length() && source.charAt(i) != '\n') i++;
                current.append('\n');
            } else if (ch == '\'') {
                current.append(ch);
                if (quoted && i + 1 < source.length() && source.charAt(i + 1) == '\'') {
                    current.append(ch);
                    i++;
                } else quoted = !quoted;
            } else if (ch == '\\' && quoted) {
                throw new IllegalStateException("Unsupported SQL escape.");
            } else if (ch == ';' && !quoted) {
                if (!current.toString().isBlank()) statements.add(current.toString().trim());
                current.setLength(0);
            } else current.append(ch);
        }
        if (quoted || !current.toString().isBlank()) throw new IllegalStateException("Incomplete SQL.");
        return statements;
    }
}

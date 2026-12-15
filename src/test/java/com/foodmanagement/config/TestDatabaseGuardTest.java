package com.foodmanagement.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;

class TestDatabaseGuardTest {
    @TempDir Path temporaryDirectory;

    @Test
    void acceptsOnlyTheDedicatedTestDatabaseUrl() throws Exception {
        DatabaseConnection.requireTestUrl("jdbc:mysql://localhost:3306/food_management_test?serverTimezone=Asia/Ho_Chi_Minh");
        for (String url : new String[]{null, "jdbc:mysql://localhost/food_management",
                "jdbc:mysql://localhost/food_management_test_other", "jdbc:mysql://localhost/"}) {
            assertThrows(DatabaseConnection.UnsafeTestDatabaseException.class,
                    () -> DatabaseConnection.requireTestUrl(url));
        }
    }

    @Test
    void verifiesTheActualDatabaseBeforeReturningAConnection() throws Exception {
        DatabaseConnection.requireTestDatabase(connectionReporting("food_management_test"));
        assertThrows(DatabaseConnection.UnsafeTestDatabaseException.class,
                () -> DatabaseConnection.requireTestDatabase(connectionReporting("food_management")));
        assertThrows(DatabaseConnection.UnsafeTestDatabaseException.class,
                () -> DatabaseConnection.requireTestDatabase(connectionReporting(null)));
        assertThrows(DatabaseConnection.UnsafeTestDatabaseException.class,
                () -> DatabaseConnection.requireTestDatabase(connectionReporting("food_management_test", "root@localhost")));
    }

    @Test
    void missingOrMainDatabaseTestConfigNeverFallsBack() throws Exception {
        String previousMode = System.getProperty("foodmanagement.integrationTest");
        String previousPath = System.getProperty("foodmanagement.testConfig");
        Path config = temporaryDirectory.resolve("test.properties");
        try {
            System.setProperty("foodmanagement.integrationTest", "true");
            System.setProperty("foodmanagement.testConfig", config.toString());
            assertThrows(IllegalStateException.class, DatabaseConnection::open);
            Files.writeString(config, "db.url=jdbc:mysql://localhost/food_management\n"
                    + "db.username=unused\ndb.password=unused\n");
            assertThrows(DatabaseConnection.UnsafeTestDatabaseException.class, DatabaseConnection::open);
        } finally {
            restoreProperty("foodmanagement.integrationTest", previousMode);
            restoreProperty("foodmanagement.testConfig", previousPath);
        }
    }

    private static void restoreProperty(String key, String value) {
        if (value == null) System.clearProperty(key);
        else System.setProperty(key, value);
    }

    private static Connection connectionReporting(String database) {
        return connectionReporting(database, "food_test@localhost");
    }

    private static Connection connectionReporting(String database, String account) {
        ResultSet result = ResultSet.class.cast(Proxy.newProxyInstance(ResultSet.class.getClassLoader(),
                new Class<?>[]{ResultSet.class}, (instance, method, arguments) -> switch (method.getName()) {
            case "next" -> true;
            case "getString" -> ((Integer) arguments[0]) == 1 ? database : account;
            case "close" -> null;
            default -> throw new UnsupportedOperationException(method.getName());
        }));
        Statement statement = proxy(Statement.class, (method) -> switch (method) {
            case "executeQuery" -> result;
            case "close" -> null;
            default -> throw new UnsupportedOperationException(method);
        });
        return proxy(Connection.class, (method) -> {
            if (method.equals("createStatement")) return statement;
            throw new UnsupportedOperationException(method);
        });
    }

    private static <T> T proxy(Class<T> type, java.util.function.Function<String, Object> handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (instance, method, arguments) -> handler.apply(method.getName())));
    }
}

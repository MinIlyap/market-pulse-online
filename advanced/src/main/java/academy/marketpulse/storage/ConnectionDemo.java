package academy.marketpulse.storage;

import academy.marketpulse.config.AppSettings;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;
import org.postgresql.ds.PGSimpleDataSource;

public final class ConnectionDemo {
    public static void main(String[] args) throws SQLException {
        var settings = AppSettings.load();
        for (int i = 0; i < 3; i++) {
            try (var connection = DriverManager.getConnection(
                    settings.jdbcUrl(), settings.dbUser(), settings.dbPassword())) {
                System.out.println("DriverManager PID = " + backendPid(connection));
            }
        }

        var direct = new PGSimpleDataSource();
        direct.setURL(settings.jdbcUrl());
        direct.setUser(settings.dbUser());
        direct.setPassword(settings.dbPassword());
        for (int i = 0; i < 3; i++) {
            try (var connection = direct.getConnection()) {
                System.out.println("PGSimpleDataSource PID = " + backendPid(connection));
            }
        }

        var config = new HikariConfig();
        config.setDataSource(direct);
        config.setMaximumPoolSize(1);
        config.setConnectionTimeout(500);
        try (var pool = new HikariDataSource(config)) {
            for (int i = 0; i < 3; i++) {
                try (var connection = pool.getConnection()) {
                    System.out.println("HikariCP PID = " + backendPid(connection));
                }
            }
            try (var held = pool.getConnection()) {
                System.out.println("Единственное соединение занято, PID = " + backendPid(held));
                long started = System.nanoTime();
                try (var spare = pool.getConnection()) {
                    throw new IllegalStateException("Неожиданное второе соединение " + backendPid(spare));
                } catch (SQLTransientConnectionException expected) {
                    System.out.printf("Пул исчерпан, ожидание %d мс%n", (System.nanoTime() - started) / 1_000_000);
                }
            }
            try (var connection = pool.getConnection()) {
                System.out.println("Соединение снова доступно, PID = " + backendPid(connection));
            }
        }
    }

    private static int backendPid(Connection connection) throws SQLException {
        try (var statement = connection.createStatement();
                var result = statement.executeQuery("SELECT pg_backend_pid()")) {
            result.next();
            return result.getInt(1);
        }
    }
}

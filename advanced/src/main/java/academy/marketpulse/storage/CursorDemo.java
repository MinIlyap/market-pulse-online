package academy.marketpulse.storage;

import academy.marketpulse.config.AppSettings;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;

public final class CursorDemo {
    public static void main(String[] args) throws SQLException {
        var settings = AppSettings.load();
        try (var connection = DriverManager.getConnection(settings.jdbcUrl(), settings.dbUser(), settings.dbPassword())) {
            connection.setAutoCommit(false);
            try (var statement = connection.createStatement(ResultSet.TYPE_FORWARD_ONLY, ResultSet.CONCUR_READ_ONLY)) {
                statement.setFetchSize(128);
                int rows = 0;
                long sum = 0;
                try (var result = statement.executeQuery("SELECT n FROM generate_series(1, 10000) AS series(n)")) {
                    while (result.next()) {
                        sum += result.getInt(1);
                        rows++;
                    }
                }
                connection.commit();
                System.out.printf("Прочитано строк: %d, сумма: %d, fetchSize: %d%n", rows, sum, statement.getFetchSize());
            } catch (SQLException e) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }
                throw e;
            }
        }
    }
}

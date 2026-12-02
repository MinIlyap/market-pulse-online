package academy.marketpulse.repository.jdbc;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;

public final class PostgresSchema {
    private PostgresSchema() {
    }

    public static void initialize(DataSource dataSource) throws IOException, SQLException {
        String schemaSql = readSchema();
        try (var connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try (var statement = connection.createStatement()) {
                // Несколько экземпляров приложения могут запускаться одновременно.
                statement.execute("SELECT pg_advisory_xact_lock(130013)");
                statement.execute(schemaSql);
                connection.commit();
            } catch (SQLException failure) {
                JdbcTransactions.rollback(connection, failure);
                throw failure;
            }
        }
    }

    private static String readSchema() throws IOException {
        try (var resource = PostgresSchema.class.getResourceAsStream("/schema.sql")) {
            if (resource == null) {
                throw new IOException("schema.sql отсутствует в classpath");
            }
            return new String(resource.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}

package academy.marketpulse.bootstrap;

import academy.marketpulse.config.AppConfig;
import lombok.experimental.UtilityClass;
import org.postgresql.ds.PGSimpleDataSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;

@UtilityClass
class PostgresSchemaInitializer {

    static void initialize(AppConfig config) {
        var dataSource = new PGSimpleDataSource();
        dataSource.setURL(config.getJdbcUrl());
        try (var connection = dataSource.getConnection(config.getDbUser(), config.getDbPassword())) {
            applySchema(connection, readSchema());
        } catch (IOException | SQLException failure) {
            throw new IllegalStateException("Не удалось подготовить схему PostgreSQL", failure);
        }
    }

    private static void applySchema(Connection connection, String ddl) throws SQLException {
        connection.setAutoCommit(false);
        try (var statement = connection.createStatement()) {
            // Несколько экземпляров приложения могут запускаться одновременно.
            statement.execute("SELECT pg_advisory_xact_lock(130013)");
            statement.execute(ddl);
            connection.commit();
        } catch (SQLException failure) {
            try {
                connection.rollback();
            } catch (SQLException rollbackFailure) {
                failure.addSuppressed(rollbackFailure);
            }
            throw failure;
        }
    }

    private static String readSchema() throws IOException {
        try (var resource = PostgresSchemaInitializer.class.getResourceAsStream("/schema.sql")) {
            if (resource == null) {
                throw new IOException("schema.sql отсутствует в classpath");
            }
            return new String(resource.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}

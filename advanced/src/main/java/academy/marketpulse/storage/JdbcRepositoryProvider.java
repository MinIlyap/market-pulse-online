package academy.marketpulse.storage;

import academy.marketpulse.config.AppSettings;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import javax.sql.DataSource;

public final class JdbcRepositoryProvider implements RepositoryProvider {
    @Override
    public String name() {
        return "jdbc";
    }

    @Override
    public Storage open(AppSettings settings) {
        var config = new HikariConfig();
        config.setDriverClassName(org.postgresql.Driver.class.getName());
        config.setJdbcUrl(settings.jdbcUrl());
        config.setUsername(settings.dbUser());
        config.setPassword(settings.dbPassword());
        config.setMaximumPoolSize(settings.poolSize());
        var pool = new HikariDataSource(config);
        try {
            applySchema(pool);
            return new JdbcStorage(new JdbcSubscriptionRepository(pool), pool);
        } catch (IOException | SQLException | RuntimeException e) {
            pool.close();
            throw new IllegalStateException("Не удалось подготовить хранилище PostgreSQL", e);
        }
    }

    static void applySchema(DataSource dataSource) throws IOException, SQLException {
        String sql;
        try (var resource = JdbcRepositoryProvider.class.getResourceAsStream("/schema.sql")) {
            if (resource == null) {
                throw new IOException("schema.sql отсутствует в classpath");
            }
            sql = new String(resource.readAllBytes(), StandardCharsets.UTF_8);
        }
        try (var connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try (var statement = connection.createStatement()) {
                // Все экземпляры приложения берут один и тот же lock до начала DDL.
                statement.execute("SELECT pg_advisory_xact_lock(130013)");
                statement.execute(sql);
                connection.commit();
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

    private record JdbcStorage(SubscriptionRepository repository, HikariDataSource pool) implements Storage {
        @Override
        public void close() {
            pool.close();
        }
    }
}

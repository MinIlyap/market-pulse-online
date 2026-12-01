package academy.marketpulse.storage.jdbc;

import academy.marketpulse.config.AppSettings;
import academy.marketpulse.storage.RepositoryProvider;
import academy.marketpulse.storage.Storage;
import academy.marketpulse.storage.SubscriptionRepository;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.io.IOException;
import java.sql.SQLException;

public final class JdbcRepositoryProvider implements RepositoryProvider {
    private static HikariDataSource createPool(AppSettings settings) {
        var config = new HikariConfig();
        config.setDriverClassName(org.postgresql.Driver.class.getName());
        config.setJdbcUrl(settings.jdbcUrl());
        config.setUsername(settings.dbUser());
        config.setPassword(settings.dbPassword());
        config.setMaximumPoolSize(settings.poolSize());
        return new HikariDataSource(config);
    }

    @Override
    public String name() {
        return "jdbc";
    }

    @Override
    public Storage open(AppSettings settings) {
        var pool = createPool(settings);
        try {
            PostgresSchema.initialize(pool);
            return new JdbcStorage(new JdbcSubscriptionRepository(pool), pool);
        } catch (IOException | SQLException | RuntimeException failure) {
            pool.close();
            throw new IllegalStateException("Не удалось подготовить хранилище PostgreSQL", failure);
        }
    }

    private record JdbcStorage(SubscriptionRepository repository, HikariDataSource pool) implements Storage {
        @Override
        public void close() {
            pool.close();
        }
    }
}

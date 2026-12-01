package academy.marketpulse.repository.jdbc;

import academy.marketpulse.config.AppConfig;
import academy.marketpulse.repository.RepositoryProvider;
import academy.marketpulse.repository.Storage;
import academy.marketpulse.repository.SubscriptionRepository;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import lombok.Data;

import java.io.IOException;
import java.sql.SQLException;

public final class JdbcRepositoryProvider implements RepositoryProvider {
    private static HikariDataSource createPool(AppConfig appConfig) {
        var config = new HikariConfig();
        config.setDriverClassName(org.postgresql.Driver.class.getName());
        config.setJdbcUrl(appConfig.getJdbcUrl());
        config.setUsername(appConfig.getDbUser());
        config.setPassword(appConfig.getDbPassword());
        config.setMaximumPoolSize(appConfig.getPoolSize());
        return new HikariDataSource(config);
    }

    @Override
    public String name() {
        return "jdbc";
    }

    @Override
    public Storage open(AppConfig appConfig) {
        var pool = createPool(appConfig);
        try {
            PostgresSchema.initialize(pool);
            return new JdbcStorage(new JdbcSubscriptionRepository(pool), pool);
        } catch (IOException | SQLException | RuntimeException failure) {
            pool.close();
            throw new IllegalStateException("Не удалось подготовить хранилище PostgreSQL", failure);
        }
    }

    @Data
    private static final class JdbcStorage implements Storage {
        private final SubscriptionRepository repository;
        private final HikariDataSource pool;

        @Override
        public void close() {
            pool.close();
        }
    }
}

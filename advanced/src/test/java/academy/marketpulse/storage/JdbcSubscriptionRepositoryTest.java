package academy.marketpulse.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import academy.marketpulse.config.AppSettings;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.postgresql.ds.PGSimpleDataSource;

/** Запуск после лайвкодинга: -Djdbc.practice=true. Временная схема отдельна от данных занятия. */
@EnabledIfSystemProperty(named = "jdbc.practice", matches = "true")
class JdbcSubscriptionRepositoryTest {
    private final PGSimpleDataSource dataSource = new PGSimpleDataSource();
    private final String schema = "practice_" + UUID.randomUUID().toString().replace("-", "");
    private final SubscriptionRepository repository = new JdbcSubscriptionRepository(dataSource);
    private boolean created;

    @BeforeEach
    void prepareSchema() throws Exception {
        var settings = AppSettings.load();
        dataSource.setURL(settings.jdbcUrl());
        dataSource.setUser(settings.dbUser());
        dataSource.setPassword(settings.dbPassword());
        execute("CREATE SCHEMA " + schema);
        created = true;
        dataSource.setCurrentSchema(schema);
        JdbcRepositoryProvider.applySchema(dataSource);
    }

    @AfterEach
    void dropPracticeSchema() throws SQLException {
        if (created) {
            execute("DROP SCHEMA " + schema + " CASCADE");
        }
    }

    @Test
    void repeatedMigrationPreservesSubscriptionAndSingleEvent() throws Exception {
        assertTrue(repository.subscribe("alice", "SBER"));
        JdbcRepositoryProvider.applySchema(dataSource);
        assertFalse(repository.subscribe("alice", "SBER"));
        assertTrue(repository.subscribe("bob", "SBER"));
        assertEquals(List.of("SBER"), repository.find("alice", "", 0, 10));
        assertEquals(2, count("SELECT count(*) FROM subscription_events WHERE event_type = 'CREATED'"));
    }

    @Test
    void failedEventRollsBackSubscriptionAndAllowsRetry() throws SQLException {
        execute("ALTER TABLE subscription_events ADD CONSTRAINT demo_failure CHECK (ticker <> 'FAIL')");
        assertThrows(IllegalStateException.class, () -> repository.subscribe("alice", "FAIL"));
        assertEquals(0, count("SELECT count(*) FROM subscriptions"));
        assertEquals(0, count("SELECT count(*) FROM subscription_events"));
        execute("ALTER TABLE subscription_events DROP CONSTRAINT demo_failure");
        assertTrue(repository.subscribe("alice", "FAIL"));
    }

    @Test
    void filtersAndOrdersBeforeSelectingPage() {
        for (String ticker : List.of("YDEX", "SBERP", "SELG", "SBER", "AFLT")) {
            repository.subscribe("alice", ticker);
        }
        repository.subscribe("bob", "SBERX");
        assertEquals(List.of("SBERP", "SELG"), repository.find("alice", "S", 1, 2));
        assertTrue(repository.find("alice", "%", 0, 10).isEmpty());
        assertTrue(repository.find("alice", "_", 0, 10).isEmpty());
        assertTrue(repository.find("alice", "", 12, 4).isEmpty());
    }

    private void execute(String sql) throws SQLException {
        try (var connection = dataSource.getConnection(); var statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private int count(String sql) throws SQLException {
        try (var connection = dataSource.getConnection();
                var statement = connection.createStatement();
                var result = statement.executeQuery(sql)) {
            result.next();
            return result.getInt(1);
        }
    }
}

package academy.marketpulse.repository.jdbc;

import academy.marketpulse.repository.SubscriptionRepository;
import com.google.inject.Inject;
import lombok.RequiredArgsConstructor;

import javax.sql.DataSource;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class JdbcSubscriptionRepository implements SubscriptionRepository {
    private final DataSource dataSource;

    @Override
    public boolean subscribe(String userId, String ticker) {
        String insertSubscription = """
                INSERT INTO subscriptions (user_id, ticker)
                VALUES (?, ?)
                ON CONFLICT (user_id, ticker) DO NOTHING
                """;
        String insertEvent = """
                INSERT INTO subscription_events (user_id, ticker, event_type)
                VALUES (?, ?, 'CREATED')
                """;

        try (var connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                boolean created;
                try (var statement = connection.prepareStatement(insertSubscription)) {
                    statement.setString(1, userId);
                    statement.setString(2, ticker);
                    created = statement.executeUpdate() == 1;
                }

                if (created) {
                    try (var statement = connection.prepareStatement(insertEvent)) {
                        statement.setString(1, userId);
                        statement.setString(2, ticker);
                        statement.executeUpdate();
                    }
                }

                connection.commit();
                return created;
            } catch (SQLException | RuntimeException failure) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                }
                throw failure;
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("Не удалось сохранить подписку", failure);
        }
    }

    @Override
    public List<String> find(String userId, String tickerPrefix, int offset, int limit) {
        String sql = """
                SELECT ticker
                FROM subscriptions
                WHERE user_id = ? AND starts_with(ticker, ?)
                ORDER BY ticker
                LIMIT ? OFFSET ?
                """;

        try (var connection = dataSource.getConnection();
             var statement = connection.prepareStatement(sql)) {
            statement.setString(1, userId);
            statement.setString(2, tickerPrefix);
            statement.setInt(3, limit);
            statement.setInt(4, offset);

            try (var rows = statement.executeQuery()) {
                var tickers = new ArrayList<String>();

                while (rows.next()) {
                    tickers.add(rows.getString("ticker"));
                }

                return List.copyOf(tickers);
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("Не удалось загрузить подписки", failure);
        }
    }

    /**
     * Есть ли подписка на этот тикер у конкретного пользователя?
     */
    public boolean isSubscribed(String userId, String ticker) {
        String sql = """
                SELECT EXISTS (
                    SELECT ticker 
                    FROM subscriptions 
                    WHERE user_id = ? AND ticker = ?
                ) AS subscribed
                """;

        try (var connection = dataSource.getConnection();
             var statement = connection.prepareStatement(sql)) {
            statement.setString(1, userId);
            statement.setString(2, ticker);

            try (var rows = statement.executeQuery()) {
                return rows.next() && rows.getBoolean("subscribed");
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("Не удалось проверить подписку", failure);
        }
    }

    /**
     * Сколько пользователей подписано на каждый тикер?
     */
    public Map<String, Long> countSubscribersByTicker() {
        String sql = """
                SELECT ticker, COUNT(*) AS subscribers
                FROM subscriptions
                GROUP BY ticker
                ORDER BY ticker
                """;

        try (var connection = dataSource.getConnection();
             var statement = connection.prepareStatement(sql);
             var rows = statement.executeQuery()) {
            var counts = new LinkedHashMap<String, Long>();

            while (rows.next()) {
                counts.put(rows.getString("ticker"), rows.getLong("subscribers"));
            }

            return counts;
        } catch (SQLException failure) {
            throw new IllegalStateException("Не удалось подсчитать подписчиков", failure);
        }
    }
}

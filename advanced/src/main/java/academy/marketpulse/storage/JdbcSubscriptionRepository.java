package academy.marketpulse.storage;

import java.util.List;
import javax.sql.DataSource;

public final class JdbcSubscriptionRepository implements SubscriptionRepository {
    private final DataSource dataSource;

    public JdbcSubscriptionRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public boolean subscribe(String userId, String ticker) {
        // TODO Семинар 13: атомарно сохранить подписку и событие, при повторе вернуть false.
        throw new UnsupportedOperationException("Реализуйте запись подписки через JDBC");
    }

    @Override
    public List<String> find(String userId, String tickerPrefix, int offset, int limit) {
        // TODO Семинар 13: выбрать страницу в SQL и вернуть соединение до загрузки котировок.
        throw new UnsupportedOperationException("Реализуйте выборку подписок через JDBC");
    }
}

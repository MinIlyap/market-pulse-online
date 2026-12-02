package academy.marketpulse.repository.jdbc;

import academy.marketpulse.repository.SubscriptionRepository;
import com.google.inject.Inject;
import lombok.RequiredArgsConstructor;

import javax.sql.DataSource;
import java.util.List;
import java.util.Map;

@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class JdbcSubscriptionRepository implements SubscriptionRepository {
    private final DataSource dataSource;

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

    /**
     * Есть ли подписка на этот тикер у конкретного пользователя?
     */
    public boolean isSubscribed(String userId, String ticker) {
        // TODO Семинар 13: привязать оба параметра и прочитать результат SELECT EXISTS.
        throw new UnsupportedOperationException("Реализуйте проверку подписки");
    }

    /**
     * Сколько пользователей подписано на каждый тикер?
     */
    public Map<String, Long> countSubscribersByTicker() {
        // TODO Семинар 13: сгруппировать подписки по тикеру и собрать результаты COUNT(*).
        throw new UnsupportedOperationException("Реализуйте подсчёт подписчиков по тикерам");
    }
}

package academy.marketpulse.repository;

import java.util.List;

public interface SubscriptionRepository {
    /**
     * true, если появилась новая подписка. Тикер уже нормализован.
     */
    boolean subscribe(String userId, String ticker);

    /**
     * Страница тикеров одного пользователя по алфавиту. Пустой префикс подходит всем тикерам.
     */
    List<String> find(String userId, String tickerPrefix, int offset, int limit);
}

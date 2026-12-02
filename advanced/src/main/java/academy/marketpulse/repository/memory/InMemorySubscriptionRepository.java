package academy.marketpulse.repository.memory;

import academy.marketpulse.repository.SubscriptionRepository;
import com.google.inject.Inject;
import lombok.NoArgsConstructor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableSet;
import java.util.TreeSet;

@NoArgsConstructor(onConstructor_ = @Inject)
public final class InMemorySubscriptionRepository implements SubscriptionRepository {
    private final Map<String, NavigableSet<String>> subscriptions = new HashMap<>();

    @Override
    public synchronized boolean subscribe(String userId, String ticker) {
        return subscriptions.computeIfAbsent(userId, key -> new TreeSet<>()).add(ticker);
    }

    @Override
    public synchronized List<String> find(String userId, String tickerPrefix, int offset, int limit) {
        NavigableSet<String> tickers = subscriptions.get(userId);
        if (tickers == null) {
            return List.of();
        }
        return tickers.tailSet(tickerPrefix, true).stream()
                .takeWhile(ticker -> ticker.startsWith(tickerPrefix))
                .skip(offset)
                .limit(limit)
                .toList();
    }
}

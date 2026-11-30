package academy.marketpulse.service;

import academy.marketpulse.quotes.QuoteCard;
import academy.marketpulse.quotes.QuoteGateway;
import academy.marketpulse.storage.SubscriptionRepository;
import com.google.inject.Inject;
import java.util.List;
import java.util.concurrent.ExecutorService;

public final class SubscriptionService {
    private final SubscriptionRepository repository;
    private final QuoteGateway quotes;
    private final ExecutorService executor;

    @Inject
    public SubscriptionService(SubscriptionRepository repository, QuoteGateway quotes,
                               ExecutorService executor) {
        this.repository = repository;
        this.quotes = quotes;
        this.executor = executor;
    }

    public boolean subscribe(String userId, String ticker) {
        return repository.subscribe(userId, ticker);
    }

    public List<QuoteCard> cards(String userId, String tickerPrefix, int offset, int limit) {
        // Практика: собрать страницу избранного даже при сбое одного или всех поставщиков.
        throw new UnsupportedOperationException("Семинар 13: реализуйте SubscriptionService.cards");
    }
}

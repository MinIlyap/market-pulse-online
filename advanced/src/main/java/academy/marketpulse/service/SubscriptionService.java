package academy.marketpulse.service;

import academy.marketpulse.client.QuoteApi;
import academy.marketpulse.dto.quote.QuoteCard;
import academy.marketpulse.repository.SubscriptionRepository;
import com.google.inject.Inject;
import lombok.RequiredArgsConstructor;

import java.util.List;
import java.util.concurrent.ExecutorService;

@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class SubscriptionService {

    private final QuoteApi quoteApi;
    private final ExecutorService executor;
    private final PriceStatisticsService statistics;
    private final SubscriptionRepository repository;

    public boolean subscribe(String userId, String ticker) {
        return repository.subscribe(userId, ticker);
    }

    public List<QuoteCard> getSubscriptions(String userId, String ticker, int offset, int limit) {
        throw new UnsupportedOperationException("Not implemented yet");
    }
}

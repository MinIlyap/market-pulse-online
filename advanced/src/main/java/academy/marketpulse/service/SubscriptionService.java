package academy.marketpulse.service;

import academy.marketpulse.client.QuoteApi;
import academy.marketpulse.dictionary.PriceSource;
import academy.marketpulse.dto.quote.Price;
import academy.marketpulse.dto.quote.QuoteCard;
import academy.marketpulse.repository.SubscriptionRepository;
import academy.marketpulse.tracing.TraceContext;
import com.google.inject.Inject;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.function.Supplier;

@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class SubscriptionService {

    private final QuoteApi quoteApi;
    private final ExecutorService executor;
    private final PriceStatisticsService statistics;
    private final SubscriptionRepository repository;

    public boolean subscribe(String userId, String ticker) {
        return repository.subscribe(userId, ticker);
    }

    public List<QuoteCard> getSubscriptions(String userId, String tickerPrefix, int offset, int limit) {
        var tickers = repository.find(userId, tickerPrefix, offset, limit);
        var cards = tickers.stream().map(this::loadCard).toList();

        return collectInOrder(cards).join();
    }

    private CompletableFuture<QuoteCard> loadCard(String ticker) {
        var name = submit(() -> quoteApi.fetchName(ticker));

        return name.thenCombine(loadPrices(ticker),
                (company, prices) -> new QuoteCard(ticker, company.orElse(null), statistics.summarize(prices)));
    }

    private CompletableFuture<List<Price>> loadPrices(String ticker) {
        var requests = Arrays.stream(PriceSource.values())
                .map(source -> submit(() -> quoteApi.fetchPrice(ticker, source)))
                .toList();

        return collectInOrder(requests).thenApply(prices -> prices.stream()
                        .flatMap(Optional::stream)
                        .toList());
    }

    private <T> CompletableFuture<T> submit(Supplier<T> request) {
        return CompletableFuture.supplyAsync(TraceContext.capture(request), executor);
    }

    private static <T> CompletableFuture<List<T>> collectInOrder(List<CompletableFuture<T>> tasks) {
        return CompletableFuture.allOf(tasks.toArray(CompletableFuture<?>[]::new))
                .thenApply(ignored -> tasks.stream().map(CompletableFuture::join).toList());
    }
}

package academy.marketpulse.service;

import academy.marketpulse.quotes.Price;
import academy.marketpulse.quotes.PriceSource;
import academy.marketpulse.quotes.QuoteCard;
import academy.marketpulse.quotes.client.QuoteGateway;
import academy.marketpulse.storage.SubscriptionRepository;
import academy.marketpulse.tracing.TraceContext;
import com.google.inject.Inject;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.function.Supplier;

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

    private static <T> CompletableFuture<List<T>> inOrder(List<CompletableFuture<T>> tasks) {
        return CompletableFuture.allOf(tasks.toArray(CompletableFuture<?>[]::new))
                .thenApply(done -> tasks.stream().map(CompletableFuture::join).toList());
    }

    public boolean subscribe(String userId, String ticker) {
        return repository.subscribe(userId, ticker);
    }

    public List<QuoteCard> cards(String userId, String tickerPrefix, int offset, int limit) {
        var tickers = repository.find(userId, tickerPrefix, offset, limit);
        var cards = tickers.stream().map(this::loadCard).toList();
        return inOrder(cards).join();
    }

    private CompletableFuture<QuoteCard> loadCard(String ticker) {
        var name = submit(() -> quotes.fetchName(ticker));
        return name.thenCombine(loadPrices(ticker),
                (company, prices) -> QuoteCard.of(ticker, company, prices));
    }

    private CompletableFuture<List<Price>> loadPrices(String ticker) {
        var requests = Arrays.stream(PriceSource.values())
                .map(source -> submit(() -> quotes.fetchPrice(ticker, source)))
                .toList();
        return inOrder(requests).thenApply(prices -> prices.stream().flatMap(Optional::stream).toList());
    }

    private <T> CompletableFuture<T> submit(Supplier<T> request) {
        return CompletableFuture.supplyAsync(TraceContext.capture(request), executor);
    }
}

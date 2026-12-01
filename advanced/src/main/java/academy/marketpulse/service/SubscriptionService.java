package academy.marketpulse.service;

import academy.marketpulse.quotes.PriceSource;
import academy.marketpulse.quotes.QuoteCard;
import academy.marketpulse.quotes.QuoteGateway;
import academy.marketpulse.storage.SubscriptionRepository;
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

    public boolean subscribe(String userId, String ticker) {
        return repository.subscribe(userId, ticker);
    }

    /** JDBC и внешние вызовы выполняются в рабочих потоках. Порядок карточек задаёт репозиторий. */
    public CompletableFuture<List<QuoteCard>> cardsAsync(String userId, String tickerPrefix, int offset, int limit) {
        return submit(() -> {
            var tickers = repository.find(userId, tickerPrefix, offset, limit);
            var cards = tickers.stream().map(this::loadCard).toList();
            return inOrder(cards);
        }).thenCompose(page -> page);
    }

    private CompletableFuture<QuoteCard> loadCard(String ticker) {
        var name = submit(() -> quotes.name(ticker));
        var prices = Arrays.stream(PriceSource.values())
                .map(source -> submit(() -> quotes.price(ticker, source)))
                .toList();
        return name.thenCombine(inOrder(prices), (company, observations) ->
                QuoteCard.of(ticker, company, observations.stream().flatMap(Optional::stream).toList()));
    }

    private <T> CompletableFuture<T> submit(Supplier<T> request) {
        return CompletableFuture.supplyAsync(TraceContext.capture(request), executor);
    }

    private static <T> CompletableFuture<List<T>> inOrder(List<CompletableFuture<T>> tasks) {
        return CompletableFuture.allOf(tasks.toArray(CompletableFuture[]::new))
                .thenApply(done -> tasks.stream().map(CompletableFuture::join).toList());
    }
}

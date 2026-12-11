package academy.backend.market_pulse.practice.batch.loader;

import academy.backend.market_pulse.practice.batch.client.WatchlistClient;
import academy.backend.market_pulse.practice.batch.dto.PriceSource;
import academy.backend.market_pulse.practice.batch.dto.QuoteCard;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

public final class QuoteBatchLoaderV2 implements QuoteBatchLoader {
    private static final int MAX_CONCURRENT_REQUESTS = 16;

    @Override
    public CompletableFuture<List<QuoteCard>> load(String userId, WatchlistClient client) {
        var executor = Executors.newFixedThreadPool(MAX_CONCURRENT_REQUESTS);
        try {
            var cards = client.getWatchlist(userId).stream()
                    .map(ticker -> loadCard(ticker, client, executor))
                    .toList();

            return CompletableFuture.allOf(cards.toArray(CompletableFuture<?>[]::new))
                    .thenApply(ignored -> cards.stream().map(CompletableFuture::join).toList());
        } finally {
            executor.shutdown();
        }
    }

    private CompletableFuture<QuoteCard> loadCard(String ticker, WatchlistClient client, ExecutorService executor) {
        var name = requestIfAvailable(executor, () -> client.getInstrumentName(ticker));
        var prices = Arrays.stream(PriceSource.values())
                .map(source -> requestIfAvailable(executor, () -> client.getPrice(ticker, source)))
                .toList();

        var pricesReady = CompletableFuture.allOf(prices.toArray(CompletableFuture<?>[]::new));
        return name.thenCombine(pricesReady, (instrumentName, ignored) -> {
            var availablePrices = prices.stream()
                    .map(CompletableFuture::join)
                    .flatMap(Optional::stream)
                    .toList();
            return new QuoteCard(ticker, instrumentName, QuoteCard.summarize(availablePrices));
        });
    }

    private <T> CompletableFuture<Optional<T>> requestIfAvailable(ExecutorService executor, Supplier<T> request) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return Optional.of(request.get());
            } catch (WatchlistClient.Unavailable unavailable) {
                return Optional.empty();
            }
        }, executor);
    }
}

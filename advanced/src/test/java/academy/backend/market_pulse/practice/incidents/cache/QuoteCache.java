package academy.backend.market_pulse.practice.incidents.cache;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

final class QuoteCache {
    record Quote(String ticker, long revision, BigDecimal price) {}

    @FunctionalInterface
    interface QuoteFeed {
        CompletableFuture<Quote> fetch(String ticker);
    }

    private final QuoteFeed feed;
    private final ConcurrentMap<String, Quote> quotesByTicker = new ConcurrentHashMap<>();

    QuoteCache(QuoteFeed feed) {
        this.feed = feed;
    }

    CompletableFuture<Void> refresh(String ticker) {
        return feed.fetch(ticker).thenAccept(quote -> quotesByTicker.merge(
                quote.ticker(), quote,
                (current, incoming) -> incoming.revision() > current.revision() ? incoming : current));
    }

    Optional<Quote> current(String ticker) {
        return Optional.ofNullable(quotesByTicker.get(ticker));
    }
}

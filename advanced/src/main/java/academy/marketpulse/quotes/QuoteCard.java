package academy.marketpulse.quotes;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public record QuoteCard(String ticker, String name, PriceStats prices) {
    public record PriceStats(BigDecimal min, BigDecimal max, BigDecimal median, Price latest, int sourceCount) {}

    public static QuoteCard of(String ticker, Optional<String> name, List<Price> successfulPrices) {
        if (successfulPrices.isEmpty()) {
            return new QuoteCard(ticker, name.orElse(null), null);
        }

        var amounts = successfulPrices.stream().map(Price::amount).sorted().toList();
        int count = amounts.size();
        var median = amounts.get((count - 1) / 2).add(amounts.get(count / 2)).divide(BigDecimal.TWO);
        var latest = successfulPrices.stream()
                .max(Comparator.comparing(Price::timestamp).thenComparing(Price::amount))
                .orElseThrow();

        var stats = new PriceStats(amounts.getFirst(), amounts.getLast(), median, latest, count);
        return new QuoteCard(ticker, name.orElse(null), stats);
    }
}

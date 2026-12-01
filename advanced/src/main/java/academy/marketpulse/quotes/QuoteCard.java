package academy.marketpulse.quotes;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public record QuoteCard(String ticker, String name, PriceStats prices) {
    public static QuoteCard of(String ticker, Optional<String> name, List<Price> successfulPrices) {
        var stats = successfulPrices.isEmpty() ? null : PriceStats.summarize(successfulPrices);
        return new QuoteCard(ticker, name.orElse(null), stats);
    }

    public record PriceStats(BigDecimal min, BigDecimal max, BigDecimal median, Price latest, int sourceCount) {
        private static PriceStats summarize(List<Price> prices) {
            var amounts = prices.stream().map(Price::amount).sorted().toList();
            int count = amounts.size();
            var lowerMiddle = amounts.get((count - 1) / 2);
            var upperMiddle = amounts.get(count / 2);
            var median = lowerMiddle.add(upperMiddle).divide(BigDecimal.TWO);
            var latest = prices.stream()
                    .max(Comparator.comparing(Price::timestamp).thenComparing(Price::amount))
                    .orElseThrow();
            return new PriceStats(amounts.getFirst(), amounts.getLast(), median, latest, count);
        }
    }
}

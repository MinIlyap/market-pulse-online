package academy.marketpulse.service;

import academy.marketpulse.dto.quote.Price;
import academy.marketpulse.dto.quote.PriceStats;
import com.google.inject.Inject;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

@NoArgsConstructor(onConstructor_ = @Inject)
final class PriceStatisticsService {
    PriceStats summarize(List<Price> prices) {
        if (prices.isEmpty()) {
            return null;
        }
        var amounts = prices.stream().map(Price::getAmount).sorted().toList();
        int count = amounts.size();
        var lowerMiddle = amounts.get((count - 1) / 2);
        var upperMiddle = amounts.get(count / 2);
        var median = lowerMiddle.add(upperMiddle).divide(BigDecimal.TWO);
        var latest = prices.stream()
                .max(Comparator.comparing(Price::getTimestamp).thenComparing(Price::getAmount))
                .orElseThrow();
        return new PriceStats(amounts.getFirst(), amounts.getLast(), median, latest, count);
    }
}

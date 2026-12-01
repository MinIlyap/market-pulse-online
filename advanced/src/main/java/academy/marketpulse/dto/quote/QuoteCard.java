package academy.marketpulse.dto.quote;

import lombok.Data;

@Data
public final class QuoteCard {
    private final String ticker;
    private final String name;
    private final PriceStats prices;
}

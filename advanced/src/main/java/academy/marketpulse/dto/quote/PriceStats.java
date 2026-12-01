package academy.marketpulse.dto.quote;

import lombok.Data;

import java.math.BigDecimal;

@Data
public final class PriceStats {
    private final BigDecimal min;
    private final BigDecimal max;
    private final BigDecimal median;
    private final Price latest;
    private final int sourceCount;
}

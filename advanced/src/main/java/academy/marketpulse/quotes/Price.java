package academy.marketpulse.quotes;

import java.math.BigDecimal;
import java.time.Instant;

public record Price(BigDecimal amount, Instant timestamp) {
}

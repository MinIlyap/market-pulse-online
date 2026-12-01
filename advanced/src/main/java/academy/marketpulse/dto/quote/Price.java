package academy.marketpulse.dto.quote;

import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

@Data
public final class Price {
    private final BigDecimal amount;
    private final Instant timestamp;
}

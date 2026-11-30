package academy.marketpulse.quotes;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.Instant;

public record Price(BigDecimal amount, @JsonFormat(shape = JsonFormat.Shape.STRING) Instant timestamp) {}

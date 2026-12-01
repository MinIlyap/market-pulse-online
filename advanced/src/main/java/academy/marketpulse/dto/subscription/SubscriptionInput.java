package academy.marketpulse.dto.subscription;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public final class SubscriptionInput {
    @Pattern(regexp = TickerFormat.PATTERN,
            message = "Тикер: от 1 до 16 символов A-Z, 0-9, точки или дефиса, начиная с буквы или цифры")
    private final String ticker;

    @JsonCreator(mode = JsonCreator.Mode.PROPERTIES)
    public SubscriptionInput(@JsonProperty("ticker") String ticker) {
        this.ticker = TickerFormat.normalize(ticker);
    }
}

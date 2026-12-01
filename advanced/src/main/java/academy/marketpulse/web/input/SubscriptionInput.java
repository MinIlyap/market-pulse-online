package academy.marketpulse.web.input;

import jakarta.validation.constraints.Pattern;

import java.util.Locale;

public record SubscriptionInput(
        @Pattern(regexp = "[A-Z0-9][A-Z0-9.-]{0,15}",
                message = "Тикер: от 1 до 16 символов A-Z, 0-9, точки или дефиса, начиная с буквы или цифры")
        String ticker) {

    public SubscriptionInput {
        ticker = normalize(ticker);
    }

    static String normalize(String value) {
        return value == null ? "" : value.strip().toUpperCase(Locale.ROOT);
    }
}

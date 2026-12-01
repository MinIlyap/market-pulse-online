package academy.marketpulse.web.input;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;

public record PageInput(
        @Pattern(regexp = "(?:[A-Z0-9][A-Z0-9.-]{0,15})?", message = "Проверьте префикс тикера")
        String ticker,
        @Min(value = 0, message = "Номер страницы начинается с 0") int page,
        @Min(value = 1, message = "Размер страницы должен быть не меньше 1")
        @Max(value = 100, message = "Размер страницы должен быть не больше 100") int size) {

    public PageInput {
        ticker = SubscriptionInput.normalize(ticker);
    }

    public static PageInput from(String ticker, String page, String size) {
        return new PageInput(ticker, numberOrDefault(page, 0), numberOrDefault(size, 10));
    }

    private static int numberOrDefault(String raw, int fallback) {
        return raw == null ? fallback : Integer.parseInt(raw);
    }

    @AssertTrue(message = "Номер страницы слишком велик")
    public boolean isOffsetInRange() {
        return (long) page * size <= Integer.MAX_VALUE;
    }

    public int offset() {
        return Math.multiplyExact(page, size);
    }
}

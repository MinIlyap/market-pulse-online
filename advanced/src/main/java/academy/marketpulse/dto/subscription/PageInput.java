package academy.marketpulse.dto.subscription;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public final class PageInput {
    @Pattern(regexp = "(?:" + TickerFormat.PATTERN + ")?", message = "Проверьте префикс тикера")
    private final String ticker;

    @Min(value = 0, message = "Номер страницы начинается с 0")
    private final int page;

    @Min(value = 1, message = "Размер страницы должен быть не меньше 1")
    @Max(value = 100, message = "Размер страницы должен быть не больше 100")
    private final int size;

    public PageInput(String ticker, int page, int size) {
        this.ticker = TickerFormat.normalize(ticker);
        this.page = page;
        this.size = size;
    }

    @AssertTrue(message = "Номер страницы слишком велик")
    public boolean isOffsetInRange() {
        return (long) page * size <= Integer.MAX_VALUE;
    }

    public int getOffset() {
        return Math.multiplyExact(page, size);
    }

    public static PageInput fromRequest(HttpServletRequest request) {
        return new PageInput(
                request.getParameter("ticker"),
                integerParameter(request, "page", 0),
                integerParameter(request, "size", 10));
    }

    private static int integerParameter(HttpServletRequest request, String name, int defaultValue) {
        try {
            String value = request.getParameter(name);
            return value == null ? defaultValue : Integer.parseInt(value);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(
                    "Некорректное значение параметра %s. Ожидалось целочисленное значение!".formatted(name), ex);
        }
    }
}

package academy.marketpulse.dto.subscription;

import lombok.experimental.UtilityClass;

import java.util.Locale;

@UtilityClass
class TickerFormat {
    static final String PATTERN = "[A-Z0-9][A-Z0-9.-]{0,15}";

    static String normalize(String ticker) {
        return ticker == null ? "" : ticker.strip().toUpperCase(Locale.ROOT);
    }
}

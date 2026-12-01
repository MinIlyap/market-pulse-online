package academy.marketpulse.dto.subscription;

import java.util.Locale;

final class TickerFormat {
    static final String PATTERN = "[A-Z0-9][A-Z0-9.-]{0,15}";

    private TickerFormat() {
    }

    static String normalize(String ticker) {
        return ticker == null ? "" : ticker.strip().toUpperCase(Locale.ROOT);
    }
}

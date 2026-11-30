package academy.marketpulse.quotes;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class QuoteCardTest {
    private static final Instant EARLIER = Instant.parse("2026-11-27T07:01:00Z");
    private static final Instant LATER = Instant.parse("2026-11-27T07:03:00.123456789Z");

    @Test
    void summarizesOnlyAvailablePricesAndKeepsSourceTimestampInJson() throws Exception {
        var recent = new Price(new BigDecimal("310.00"), LATER);
        var older = new Price(new BigDecimal("314.01"), EARLIER);
        var card = QuoteCard.of("T", Optional.of("Т-Технологии"), List.of(recent, older));
        var stats = card.prices();
        assertEquals(2, stats.sourceCount());
        assertEquals(recent.amount(), stats.min());
        assertEquals(older.amount(), stats.max());
        assertEquals(new BigDecimal("312.005"), stats.median());
        assertEquals(recent, stats.latest());

        var json = new ObjectMapper().registerModule(new JavaTimeModule()).valueToTree(card);
        assertEquals("T", json.path("ticker").asText());
        assertEquals("Т-Технологии", json.path("name").asText());
        assertEquals(LATER.toString(), json.at("/prices/latest/timestamp").asText());
    }

    @Test
    void resolvesTimestampTieByAmountAndFindsMiddleOfThree() {
        var first = new Price(new BigDecimal("310"), LATER);
        var second = new Price(new BigDecimal("312"), LATER);
        var third = new Price(new BigDecimal("314"), EARLIER);
        var stats = QuoteCard.of("T", Optional.empty(), List.of(second, third, first)).prices();
        assertEquals(3, stats.sourceCount());
        assertEquals(second.amount(), stats.median());
        assertEquals(second, stats.latest());
    }

    @Test
    void preservesTickerAndAnyAvailableNameWhenAllPricesAreMissing() {
        var unknown = QuoteCard.of("UNKNOWN", Optional.empty(), List.of());
        assertEquals("UNKNOWN", unknown.ticker());
        assertNull(unknown.name());
        assertNull(unknown.prices());

        var known = QuoteCard.of("T", Optional.of("Т-Технологии"), List.of());
        assertEquals("Т-Технологии", known.name());
        assertNull(known.prices());
    }
}

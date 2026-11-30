package academy.marketpulse.quotes;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.CancellationException;

import static org.junit.jupiter.api.Assertions.*;

class QuoteGatewayTest {
    private HttpServer server;
    private HttpClient client;
    private QuoteGateway gateway;

    @BeforeEach
    void startSupplier() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.start();
        client = HttpClient.newHttpClient();
        gateway = new QuoteGateway(client, URI.create("http://127.0.0.1:" + server.getAddress().getPort()));
    }

    @AfterEach
    void close() {
        server.stop(0);
        client.close();
    }

    @Test
    void readsNameAmountAndExactTimestampFromIndependentSources() {
        respond("/instruments/T", 200, "{\"name\":\"Т-Технологии\"}");
        respond("/prices/BROKER/T", 200, """
                {"amount": 314.01234567890123456789, "timestamp": "2026-11-27T10:03:00.123456789+03:00"}
                """);
        respond("/prices/PARTNER/T", 503, "");
        assertEquals(Optional.of("Т-Технологии"), gateway.name("T"));
        assertEquals(Optional.of(new Price(new BigDecimal("314.01234567890123456789"),
                Instant.parse("2026-11-27T07:03:00.123456789Z"))), gateway.price("T", PriceSource.BROKER));
        assertTrue(gateway.price("T", PriceSource.PARTNER).isEmpty());
        assertTrue(gateway.name("UNKNOWN").isEmpty());
    }

    @Test
    void ignoresMalformedSupplierData() {
        respond("/instruments/T", 200, "{\"name\":\"  \"}");
        respond("/prices/BROKER/T", 200, "{\"amount\":\"314\",\"timestamp\":\"yesterday\"}");
        respond("/prices/EXCHANGE/T", 200, "{}");
        respond("/prices/PARTNER/T", 200, "{");
        assertTrue(gateway.name("T").isEmpty());
        for (var source : PriceSource.values()) {
            assertTrue(gateway.price("T", source).isEmpty());
        }
    }

    @Test
    void propagatesInterruptionAndRestoresFlag() {
        Thread.currentThread().interrupt();
        try {
            assertThrows(CancellationException.class, () -> gateway.name("T"));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }

    private void respond(String path, int status, String body) {
        server.createContext(path, exchange -> {
            try (exchange) {
                var bytes = body.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(status, bytes.length);
                exchange.getResponseBody().write(bytes);
            }
        });
    }
}

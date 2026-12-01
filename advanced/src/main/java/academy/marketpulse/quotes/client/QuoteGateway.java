package academy.marketpulse.quotes.client;

import academy.marketpulse.quotes.Price;
import academy.marketpulse.quotes.PriceSource;
import academy.marketpulse.tracing.TraceContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Optional;
import java.util.concurrent.CancellationException;
import java.util.function.Function;

public final class QuoteGateway {
    private static final Logger LOG = LoggerFactory.getLogger(QuoteGateway.class);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(2);
    private final ObjectMapper json;
    private final HttpClient http;
    private final URI baseUri;

    public QuoteGateway(HttpClient http, URI baseUri, ObjectMapper json) {
        this.http = http;
        this.baseUri = baseUri;
        this.json = json;
    }

    private static Price readPrice(JsonNode body) {
        var amount = new BigDecimal(body.required("amount").asText());
        var updatedAt = Instant.parse(body.required("timestamp").asText());
        return new Price(amount, updatedAt);
    }

    public Optional<String> fetchName(String ticker) {
        return get("/instruments/" + ticker, body -> body.path("name").textValue())
                .filter(name -> !name.isBlank());
    }

    public Optional<Price> fetchPrice(String ticker, PriceSource source) {
        return get("/prices/" + source + "/" + ticker, QuoteGateway::readPrice);
    }

    private <T> Optional<T> get(String path, Function<JsonNode, T> decode) {
        var request = HttpRequest.newBuilder(baseUri.resolve(path)).timeout(REQUEST_TIMEOUT).GET();
        String traceId = MDC.get(TraceContext.MDC_KEY);
        if (traceId != null) {
            request.header(TraceContext.HEADER, traceId);
        }
        try {
            LOG.debug("GET {}", path);
            var response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                LOG.debug("{} вернул HTTP {}", path, response.statusCode());
                return Optional.empty();
            }
            return Optional.ofNullable(json.readTree(response.body())).map(decode);
        } catch (IOException | IllegalArgumentException | DateTimeParseException e) {
            LOG.warn("Не удалось прочитать {}: {}", path, e.getMessage());
            return Optional.empty();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            var cancellation = new CancellationException("Запрос прерван: " + path);
            cancellation.initCause(e);
            throw cancellation;
        }
    }
}

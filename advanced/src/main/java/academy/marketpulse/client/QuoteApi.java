package academy.marketpulse.client;

import academy.marketpulse.config.AppConfig;
import academy.marketpulse.dictionary.PriceSource;
import academy.marketpulse.dto.quote.Price;
import academy.marketpulse.tracing.TraceContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.inject.Inject;
import lombok.extern.slf4j.Slf4j;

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

@Slf4j
public final class QuoteApi {
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(2);

    private final HttpClient http;
    private final URI baseUri;
    private final ObjectMapper json;

    @Inject
    public QuoteApi(HttpClient http, AppConfig config, ObjectMapper json) {
        this.http = http;
        this.baseUri = config.getQuotesUrl();
        this.json = json;
    }

    public Optional<String> fetchName(String ticker) {
        return get("/instruments/" + ticker, body -> body.path("name").textValue())
                .filter(name -> !name.isBlank());
    }

    public Optional<Price> fetchPrice(String ticker, PriceSource source) {
        return get("/prices/" + source + "/" + ticker, QuoteApi::readPrice);
    }

    private <T> Optional<T> get(String path, Function<JsonNode, T> decode) {
        var request = HttpRequest.newBuilder(baseUri.resolve(path)).timeout(REQUEST_TIMEOUT).GET();
        TraceContext.propagateTo(request);
        try {
            log.debug("GET {}", path);
            var response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.debug("{} вернул HTTP {}", path, response.statusCode());
                return Optional.empty();
            }
            return Optional.ofNullable(json.readTree(response.body())).map(decode);
        } catch (IOException | IllegalArgumentException | DateTimeParseException e) {
            log.warn("Не удалось прочитать {}: {}", path, e.getMessage());
            return Optional.empty();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            var cancellation = new CancellationException("Запрос прерван: " + path);
            cancellation.initCause(e);
            throw cancellation;
        }
    }

    private static Price readPrice(JsonNode body) {
        var amount = new BigDecimal(body.required("amount").asText());
        var updatedAt = Instant.parse(body.required("timestamp").asText());
        return new Price(amount, updatedAt);
    }
}

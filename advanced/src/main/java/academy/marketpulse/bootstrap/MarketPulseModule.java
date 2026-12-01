package academy.marketpulse.bootstrap;

import academy.marketpulse.config.AppSettings;
import academy.marketpulse.quotes.client.QuoteGateway;
import academy.marketpulse.storage.SubscriptionRepository;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.google.inject.Module;
import jakarta.validation.Validator;

import java.net.http.HttpClient;
import java.util.concurrent.ExecutorService;

final class MarketPulseModule {
    private MarketPulseModule() {
    }

    static Module create(AppSettings settings, SubscriptionRepository repository, HttpClient http,
                         ExecutorService executor, Validator validator) {
        var mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
                .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
        var quotes = new QuoteGateway(http, settings.quotesUrl(), mapper);

        return binder -> {
            binder.bind(AppSettings.class).toInstance(settings);
            binder.bind(SubscriptionRepository.class).toInstance(repository);
            binder.bind(ObjectMapper.class).toInstance(mapper);
            binder.bind(QuoteGateway.class).toInstance(quotes);
            binder.bind(ExecutorService.class).toInstance(executor);
            binder.bind(Validator.class).toInstance(validator);
        };
    }
}

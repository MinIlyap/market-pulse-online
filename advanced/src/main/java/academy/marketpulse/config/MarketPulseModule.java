package academy.marketpulse.config;

import academy.marketpulse.quotes.QuoteGateway;
import academy.marketpulse.storage.SubscriptionRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.google.inject.AbstractModule;
import jakarta.validation.Validator;
import java.net.http.HttpClient;
import java.util.concurrent.ExecutorService;

final class MarketPulseModule extends AbstractModule {
    private final AppSettings settings;
    private final SubscriptionRepository repository;
    private final HttpClient http;
    private final ExecutorService executor;
    private final Validator validator;

    MarketPulseModule(AppSettings settings, SubscriptionRepository repository, HttpClient http,
                      ExecutorService executor, Validator validator) {
        this.settings = settings;
        this.repository = repository;
        this.http = http;
        this.executor = executor;
        this.validator = validator;
    }

    @Override
    protected void configure() {
        bind(AppSettings.class).toInstance(settings);
        bind(SubscriptionRepository.class).toInstance(repository);
        bind(QuoteGateway.class).toInstance(new QuoteGateway(http, settings.quotesUrl()));
        bind(ExecutorService.class).toInstance(executor);
        bind(Validator.class).toInstance(validator);
        bind(ObjectMapper.class).toInstance(new ObjectMapper().registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS));
    }
}

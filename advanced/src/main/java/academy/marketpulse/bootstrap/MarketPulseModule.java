package academy.marketpulse.bootstrap;

import academy.marketpulse.client.QuoteApi;
import academy.marketpulse.config.AppConfig;
import academy.marketpulse.repository.SubscriptionRepository;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.cfg.CoercionAction;
import com.fasterxml.jackson.databind.cfg.CoercionInputShape;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.google.inject.Module;
import jakarta.validation.Validator;

import java.net.http.HttpClient;
import java.util.concurrent.ExecutorService;

final class MarketPulseModule {
    private MarketPulseModule() {
    }

    static Module create(AppConfig config, SubscriptionRepository repository, HttpClient http,
                         ExecutorService executor, Validator validator) {
        var mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
                .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
        mapper.coercionConfigFor(String.class)
                .setCoercion(CoercionInputShape.Boolean, CoercionAction.Fail)
                .setCoercion(CoercionInputShape.Integer, CoercionAction.Fail)
                .setCoercion(CoercionInputShape.Float, CoercionAction.Fail);
        var quotes = new QuoteApi(http, config.getQuotesUrl(), mapper);

        return binder -> {
            binder.bind(AppConfig.class).toInstance(config);
            binder.bind(SubscriptionRepository.class).toInstance(repository);
            binder.bind(ObjectMapper.class).toInstance(mapper);
            binder.bind(QuoteApi.class).toInstance(quotes);
            binder.bind(ExecutorService.class).toInstance(executor);
            binder.bind(Validator.class).toInstance(validator);
        };
    }
}

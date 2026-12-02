package academy.marketpulse.bootstrap;

import academy.marketpulse.config.AppConfig;
import academy.marketpulse.config.AppConfigLoader;
import academy.marketpulse.controller.HomeServlet;
import academy.marketpulse.controller.SubscribeServlet;
import academy.marketpulse.controller.SubscriptionServlet;
import academy.marketpulse.filter.AccessLogFilter;
import academy.marketpulse.filter.BasicAuthFilter;
import academy.marketpulse.filter.TraceFilter;
import academy.marketpulse.repository.SubscriptionRepository;
import academy.marketpulse.repository.jdbc.JdbcSubscriptionRepository;
import academy.marketpulse.repository.jdbc.PostgresSchema;
import academy.marketpulse.repository.memory.InMemorySubscriptionRepository;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.cfg.CoercionAction;
import com.fasterxml.jackson.databind.cfg.CoercionInputShape;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.Provides;
import com.google.inject.Singleton;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.Filter;
import jakarta.servlet.Servlet;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator;

import javax.sql.DataSource;
import java.io.IOException;
import java.net.http.HttpClient;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MarketPulseModule extends AbstractModule implements ServletContextListener {
    private final Deque<AutoCloseable> resources = new ArrayDeque<>();

    @Override
    public void contextInitialized(ServletContextEvent event) {
        var context = event.getServletContext();
        try {
            var injector = Guice.createInjector(this);
            registerFilter(context, injector.getInstance(TraceFilter.class));
            registerFilter(context, injector.getInstance(AccessLogFilter.class));
            registerFilter(context, injector.getInstance(BasicAuthFilter.class));
            registerServlet(context, injector.getInstance(HomeServlet.class), "/home");
            registerServlet(context, injector.getInstance(SubscribeServlet.class), "/subscribe");
            registerServlet(context, injector.getInstance(SubscriptionServlet.class), "/subscriptions");
        } catch (RuntimeException | Error failure) {
            releaseResources(context);
            throw failure;
        }
    }

    @Override
    protected void configure() {
        binder().requireAtInjectOnConstructors();
        var config = AppConfigLoader.load();
        bind(AppConfig.class).toInstance(config);
        switch (config.getRepository()) {
            case "memory" -> bind(SubscriptionRepository.class).to(InMemorySubscriptionRepository.class).in(Singleton.class);
            case "jdbc" -> {
                bind(DataSource.class).toInstance(createDataSource(config));
                bind(SubscriptionRepository.class).to(JdbcSubscriptionRepository.class).in(Singleton.class);
            }
            default -> throw new IllegalArgumentException("Неизвестный тип репозитория: " + config.getRepository());
        }
    }

    private DataSource createDataSource(AppConfig config) {
        var poolConfig = new HikariConfig();
        poolConfig.setDriverClassName(org.postgresql.Driver.class.getName());
        poolConfig.setJdbcUrl(config.getJdbcUrl());
        poolConfig.setUsername(config.getDbUser());
        poolConfig.setPassword(config.getDbPassword());
        poolConfig.setMaximumPoolSize(config.getPoolSize());

        var pool = manage(new HikariDataSource(poolConfig));
        try {
            PostgresSchema.initialize(pool);
            return pool;
        } catch (IOException | SQLException failure) {
            throw new IllegalStateException("Не удалось подготовить схему PostgreSQL", failure);
        }
    }

    @Provides
    @Singleton
    ObjectMapper createObjectMapper() {
        var mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
                .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
        mapper.coercionConfigFor(String.class)
                .setCoercion(CoercionInputShape.Boolean, CoercionAction.Fail)
                .setCoercion(CoercionInputShape.Integer, CoercionAction.Fail)
                .setCoercion(CoercionInputShape.Float, CoercionAction.Fail);
        return mapper;
    }

    @Provides
    @Singleton
    Validator createValidator() {
        var factory = manage(Validation.byDefaultProvider().configure()
                .messageInterpolator(new ParameterMessageInterpolator()).buildValidatorFactory());
        return factory.getValidator();
    }

    @Provides
    @Singleton
    HttpClient createHttpClient() {
        return manage(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
    }

    @Provides
    @Singleton
    ExecutorService createExecutor() {
        return manage(Executors.newVirtualThreadPerTaskExecutor());
    }

    private <T extends AutoCloseable> T manage(T resource) {
        resources.push(resource);
        return resource;
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        releaseResources(event.getServletContext());
    }

    private void releaseResources(ServletContext context) {
        while (!resources.isEmpty()) {
            try {
                resources.pop().close();
            } catch (Exception failure) {
                context.log("Не удалось освободить ресурс Market Pulse", failure);
            }
        }
        for (var driver : DriverManager.drivers().toList()) {
            if (driver.getClass().getClassLoader() == getClass().getClassLoader()) {
                try {
                    DriverManager.deregisterDriver(driver);
                } catch (SQLException failure) {
                    context.log("Не удалось освободить JDBC-драйвер приложения", failure);
                }
            }
        }
    }

    private static void registerFilter(ServletContext context, Filter filter) {
        var registration = context.addFilter(filter.getClass().getSimpleName(), filter);
        registration.addMappingForUrlPatterns(EnumSet.of(DispatcherType.REQUEST), true, "/*");
    }

    private static void registerServlet(ServletContext context, Servlet servlet, String path) {
        var registration = context.addServlet(servlet.getClass().getSimpleName(), servlet);
        registration.setLoadOnStartup(1);
        var conflicts = registration.addMapping(path);
        if (!conflicts.isEmpty()) {
            throw new IllegalStateException("Маршрут уже зарегистрирован: " + conflicts);
        }
    }
}

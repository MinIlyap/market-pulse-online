package academy.marketpulse.bootstrap;

import academy.marketpulse.config.AppConfig;
import academy.marketpulse.config.AppConfigLoader;
import academy.marketpulse.controller.HomeServlet;
import academy.marketpulse.controller.SubscribeServlet;
import academy.marketpulse.controller.SubscriptionServlet;
import academy.marketpulse.filter.AccessLogFilter;
import academy.marketpulse.filter.BasicAuthFilter;
import academy.marketpulse.filter.TraceFilter;
import academy.marketpulse.repository.RepositoryProvider;
import academy.marketpulse.repository.Storage;
import com.google.inject.Guice;
import com.google.inject.Injector;
import jakarta.servlet.*;
import jakarta.validation.Validation;
import org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator;

import java.net.http.HttpClient;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumSet;
import java.util.ServiceLoader;
import java.util.concurrent.Executors;

public final class ApplicationStartup implements ServletContextListener {
    private final Deque<AutoCloseable> resources = new ArrayDeque<>();

    private static Storage openStorage(AppConfig config) {
        for (var provider : ServiceLoader.load(RepositoryProvider.class)) {
            if (provider.name().equals(config.getRepository())) {
                return provider.open(config);
            }
        }
        throw new IllegalArgumentException("Неизвестный провайдер репозитория: " + config.getRepository());
    }

    private static void registerServlet(ServletContext context, Servlet servlet, String path) {
        var registration = context.addServlet(servlet.getClass().getSimpleName(), servlet);
        registration.setLoadOnStartup(1);
        var conflicts = registration.addMapping(path);
        if (!conflicts.isEmpty()) {
            throw new IllegalStateException("Маршрут уже зарегистрирован: " + conflicts);
        }
    }

    private static void registerFilter(ServletContext context, Filter filter) {
        var registration = context.addFilter(filter.getClass().getSimpleName(), filter);
        registration.addMappingForUrlPatterns(EnumSet.of(DispatcherType.REQUEST), true, "/*");
    }

    @Override
    public void contextInitialized(ServletContextEvent event) {
        var context = event.getServletContext();
        try {
            var injector = createInjector(AppConfigLoader.load());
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

    private Injector createInjector(AppConfig config) {
        var storage = manage(openStorage(config));
        var validators = manage(Validation.byDefaultProvider().configure()
                .messageInterpolator(new ParameterMessageInterpolator()).buildValidatorFactory());
        var http = manage(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        var executor = manage(Executors.newVirtualThreadPerTaskExecutor());

        return Guice.createInjector(MarketPulseModule.create(
                config, storage.getRepository(), http, executor, validators.getValidator()));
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
}

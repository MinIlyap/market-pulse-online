package academy.marketpulse.bootstrap;

import academy.marketpulse.config.AppSettings;
import academy.marketpulse.storage.RepositoryProvider;
import academy.marketpulse.storage.Storage;
import academy.marketpulse.web.HomeServlet;
import academy.marketpulse.web.SubscribeServlet;
import academy.marketpulse.web.SubscriptionServlet;
import academy.marketpulse.web.filter.AccessLogFilter;
import academy.marketpulse.web.filter.BasicAuthFilter;
import academy.marketpulse.web.filter.TraceFilter;
import com.google.inject.Guice;
import com.google.inject.Injector;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.Filter;
import jakarta.servlet.Servlet;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.validation.Validation;
import java.net.http.HttpClient;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumSet;
import java.util.ServiceLoader;
import java.util.concurrent.Executors;
import org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator;

public final class ApplicationStartup implements ServletContextListener {
    private final Deque<AutoCloseable> resources = new ArrayDeque<>();

    @Override
    public void contextInitialized(ServletContextEvent event) {
        var context = event.getServletContext();
        try {
            var injector = createInjector(AppSettings.load());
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

    private Injector createInjector(AppSettings settings) {
        var storage = manage(openStorage(settings));
        var validators = manage(Validation.byDefaultProvider().configure()
                .messageInterpolator(new ParameterMessageInterpolator()).buildValidatorFactory());
        var http = manage(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        var executor = manage(Executors.newVirtualThreadPerTaskExecutor());

        return Guice.createInjector(MarketPulseModule.create(
                settings, storage.repository(), http, executor, validators.getValidator()));
    }

    private static Storage openStorage(AppSettings settings) {
        for (var provider : ServiceLoader.load(RepositoryProvider.class)) {
            if (provider.name().equals(settings.repository())) {
                return provider.open(settings);
            }
        }
        throw new IllegalArgumentException("Неизвестный провайдер репозитория: " + settings.repository());
    }

    private <T extends AutoCloseable> T manage(T resource) {
        resources.push(resource);
        return resource;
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

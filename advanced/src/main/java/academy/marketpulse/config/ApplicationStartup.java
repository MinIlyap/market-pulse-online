package academy.marketpulse.config;

import academy.marketpulse.storage.RepositoryProvider;
import academy.marketpulse.web.AccessLogFilter;
import academy.marketpulse.web.AsyncDemoServlet;
import academy.marketpulse.web.BasicAuthFilter;
import academy.marketpulse.web.HomeServlet;
import academy.marketpulse.web.SubscriptionServlet;
import academy.marketpulse.web.TraceFilter;
import com.google.inject.Guice;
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
        var settings = AppSettings.load();
        try {
            var provider = ServiceLoader.load(RepositoryProvider.class).stream()
                    .map(ServiceLoader.Provider::get)
                    .filter(candidate -> candidate.name().equals(settings.repository()))
                    .findFirst().orElseThrow(() -> new IllegalArgumentException(
                            "Неизвестный провайдер репозитория: " + settings.repository()));

            var storage = provider.open(settings);
            resources.push(storage);
            var validation = Validation.byDefaultProvider().configure()
                    .messageInterpolator(new ParameterMessageInterpolator()).buildValidatorFactory();
            resources.push(validation);
            var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
            resources.push(http);
            var executor = Executors.newVirtualThreadPerTaskExecutor();
            resources.push(executor);

            var injector = Guice.createInjector(new MarketPulseModule(settings, storage.repository(),
                    http, executor, validation.getValidator()));
            registerFilter(context, injector.getInstance(TraceFilter.class));
            registerFilter(context, injector.getInstance(AccessLogFilter.class));
            registerFilter(context, injector.getInstance(BasicAuthFilter.class));
            registerServlet(context, injector.getInstance(HomeServlet.class), "/home");
            registerServlet(context, injector.getInstance(SubscriptionServlet.class), "/subscribe", "/subscriptions");
            registerServlet(context, injector.getInstance(AsyncDemoServlet.class), "/demo/async");
        } catch (RuntimeException | Error failure) {
            releaseResources(context);
            throw failure;
        }
    }

    private static void registerServlet(ServletContext context, Servlet servlet, String... paths) {
        var registration = context.addServlet(servlet.getClass().getSimpleName(), servlet);
        registration.setAsyncSupported(true);
        registration.setLoadOnStartup(1);
        var conflicts = registration.addMapping(paths);
        if (!conflicts.isEmpty()) {
            throw new IllegalStateException("Маршрут уже зарегистрирован: " + conflicts);
        }
    }

    private static void registerFilter(ServletContext context, Filter filter) {
        var registration = context.addFilter(filter.getClass().getSimpleName(), filter);
        registration.setAsyncSupported(true);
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

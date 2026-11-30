package academy.marketpulse.web;

import academy.marketpulse.service.TraceContext;
import com.google.inject.Inject;
import jakarta.servlet.AsyncContext;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class AsyncDemoServlet extends HttpServlet {
    private static final Logger LOG = LoggerFactory.getLogger(AsyncDemoServlet.class);
    private final JsonResponses json;

    @Inject
    public AsyncDemoServlet(JsonResponses json) {
        this.json = json;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) {
        String requestThread = Thread.currentThread().getName();
        AsyncContext async = request.startAsync();
        Supplier<String> work = TraceContext.capture(() -> {
            String worker = Thread.currentThread().getName();
            LOG.info("Preparing async response on {}", worker);
            return worker;
        });
        async.start(() -> {
            try {
                json.write(response, HttpServletResponse.SC_OK,
                        Map.of("requestThread", requestThread, "workerThread", work.get()));
            } catch (IOException error) {
                LOG.warn("Could not write async response", error);
            } finally {
                async.complete();
            }
        });
    }
}

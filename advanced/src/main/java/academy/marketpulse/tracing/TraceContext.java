package academy.marketpulse.tracing;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;

import java.net.http.HttpRequest;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.regex.Pattern;

@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class TraceContext implements AutoCloseable {
    private static final String HEADER = "X-Trace-Id";
    private static final String MDC_KEY = "trace_id";
    private static final Pattern VALID_TRACE_ID = Pattern.compile("[a-zA-Z0-9._-]{1,80}");

    private final String traceId;
    private final String previousTraceId;

    public void writeTo(HttpServletResponse response) {
        response.setHeader(HEADER, traceId);
    }

    @Override
    public void close() {
        if (previousTraceId == null) {
            MDC.remove(MDC_KEY);
        } else {
            MDC.put(MDC_KEY, previousTraceId);
        }
    }

    public static TraceContext open(HttpServletRequest request) {
        String incoming = request.getHeader(HEADER);
        String traceId = incoming != null && VALID_TRACE_ID.matcher(incoming).matches()
                ? incoming : UUID.randomUUID().toString();
        var context = new TraceContext(traceId, MDC.get(MDC_KEY));
        MDC.put(MDC_KEY, traceId);
        return context;
    }

    public static void propagateTo(HttpRequest.Builder request) {
        String traceId = MDC.get(MDC_KEY);
        if (traceId != null) {
            request.setHeader(HEADER, traceId);
        }
    }

    /** Снимок MDC создаётся в потоке, который передаёт задачу исполнителю. */
    public static <T> Supplier<T> capture(Supplier<T> task) {
        Map<String, String> captured = MDC.getCopyOfContextMap();
        return () -> {
            Map<String, String> previous = MDC.getCopyOfContextMap();
            install(captured);
            try {
                return task.get();
            } finally {
                install(previous);
            }
        };
    }

    private static void install(Map<String, String> context) {
        if (context == null) {
            MDC.clear();
        } else {
            MDC.setContextMap(context);
        }
    }
}

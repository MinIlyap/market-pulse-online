package academy.marketpulse.tracing;

import org.slf4j.MDC;

import java.util.Map;
import java.util.function.Supplier;

public final class TraceContext {
    public static final String HEADER = "X-Trace-Id";
    public static final String MDC_KEY = "trace_id";

    private TraceContext() {
    }

    /**
     * Снимок делаем в потоке, который передаёт задачу исполнителю.
     */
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

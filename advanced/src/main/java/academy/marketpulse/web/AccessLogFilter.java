package academy.marketpulse.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class AccessLogFilter extends HttpFilter {
    private static final Logger LOG = LoggerFactory.getLogger(AccessLogFilter.class);

    @Override
    protected void doFilter(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        long start = System.nanoTime();
        try {
            chain.doFilter(request, response);
        } catch (IOException | ServletException | RuntimeException e) {
            LOG.error("{} {} failed after {} ms", request.getMethod(), request.getRequestURI(), elapsed(start), e);
            throw e;
        }
        LOG.info("{} {} status={} dispatchMs={} async={}", request.getMethod(), request.getRequestURI(),
                response.getStatus(), elapsed(start), request.isAsyncStarted());
    }

    private static long elapsed(long start) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
    }
}

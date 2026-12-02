package academy.marketpulse.filter;

import academy.marketpulse.tracing.TraceContext;
import com.google.inject.Inject;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.NoArgsConstructor;

import java.io.IOException;

@NoArgsConstructor(onConstructor_ = @Inject)
public final class TraceFilter extends HttpFilter {
    @Override
    protected void doFilter(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        try (var trace = TraceContext.open(request)) {
            trace.writeTo(response);
            chain.doFilter(request, response);
        }
    }
}

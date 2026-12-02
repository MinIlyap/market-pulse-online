package academy.marketpulse.utils;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.inject.Inject;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class JsonResponseWriter {
    private final ObjectMapper mapper;

    public void write(HttpServletResponse response, int status, Object body) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(mapper.writeValueAsString(body));
    }

    public void error(HttpServletResponse response, int status, String message) throws IOException {
        write(response, status, Map.of("error", message));
    }

    public void methodNotAllowed(HttpServletResponse response, String allowedMethods) throws IOException {
        response.setHeader("Allow", allowedMethods);
        error(response, HttpServletResponse.SC_METHOD_NOT_ALLOWED, "Допустимые методы: " + allowedMethods);
    }
}

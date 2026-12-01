package academy.marketpulse.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.inject.Inject;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.stream.Collectors;

public final class JsonResponses {
    private final ObjectMapper mapper;
    private final Validator validator;

    @Inject
    public JsonResponses(ObjectMapper mapper, Validator validator) {
        this.mapper = mapper;
        this.validator = validator;
    }

    public boolean valid(Object input, HttpServletResponse response) throws IOException {
        if (input == null) {
            error(response, HttpServletResponse.SC_BAD_REQUEST, "Передайте данные запроса в JSON-объекте");
            return false;
        }
        var violations = validator.validate(input);
        if (violations.isEmpty()) {
            return true;
        }
        String error = violations.stream().map(ConstraintViolation::getMessage)
                .sorted().collect(Collectors.joining(". "));
        error(response, HttpServletResponse.SC_BAD_REQUEST, error);
        return false;
    }

    public void error(HttpServletResponse response, int status, String message) throws IOException {
        write(response, status, Map.of("error", message));
    }

    public void write(HttpServletResponse response, int status, Object body) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(mapper.writeValueAsString(body));
    }
}

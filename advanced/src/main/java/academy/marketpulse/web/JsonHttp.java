package academy.marketpulse.web;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

public final class JsonHttp {
    private static final String JSON = "application/json";

    private final ObjectMapper mapper;
    private final Validator validator;

    @Inject
    public JsonHttp(ObjectMapper mapper, Validator validator) {
        this.mapper = mapper;
        this.validator = validator;
    }

    /**
     * Возвращает пустой результат, если клиенту уже отправлена ошибка.
     */
    public <T> Optional<T> readValidatedBody(HttpServletRequest request, HttpServletResponse response,
                                             Class<T> type) throws IOException {
        String contentType = request.getContentType();
        if (contentType == null || !JSON.equalsIgnoreCase(contentType.split(";", 2)[0].strip())) {
            error(response, HttpServletResponse.SC_UNSUPPORTED_MEDIA_TYPE, "Отправьте запрос в формате application/json");
            return Optional.empty();
        }
        T input;
        try {
            input = mapper.readValue(request.getInputStream(), type);
        } catch (JsonProcessingException e) {
            error(response, HttpServletResponse.SC_BAD_REQUEST, "Тело запроса должно быть корректным JSON-объектом");
            return Optional.empty();
        }
        return validate(input, response) ? Optional.of(input) : Optional.empty();
    }

    public boolean validate(Object input, HttpServletResponse response) throws IOException {
        if (input == null) {
            error(response, HttpServletResponse.SC_BAD_REQUEST, "Передайте данные запроса в JSON-объекте");
            return false;
        }
        var violations = validator.validate(input);
        if (violations.isEmpty()) {
            return true;
        }
        String message = violations.stream().map(ConstraintViolation::getMessage)
                .sorted().collect(Collectors.joining(". "));
        error(response, HttpServletResponse.SC_BAD_REQUEST, message);
        return false;
    }

    public void write(HttpServletResponse response, int status, Object body) throws IOException {
        response.setStatus(status);
        response.setContentType(JSON);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(mapper.writeValueAsString(body));
    }

    public void error(HttpServletResponse response, int status, String message) throws IOException {
        write(response, status, Map.of("error", message));
    }

    public void methodNotAllowed(HttpServletResponse response, String allowedMethod) throws IOException {
        response.setHeader("Allow", allowedMethod);
        error(response, HttpServletResponse.SC_METHOD_NOT_ALLOWED, "Допустимый метод: " + allowedMethod);
    }
}

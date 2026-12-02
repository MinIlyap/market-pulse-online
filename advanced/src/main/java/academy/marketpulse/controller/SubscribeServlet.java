package academy.marketpulse.controller;

import academy.marketpulse.constants.RequestConstants;
import academy.marketpulse.dto.subscription.SubscriptionInput;
import academy.marketpulse.service.SubscriptionService;
import academy.marketpulse.utils.JsonResponseWriter;
import academy.marketpulse.validation.RequestValidator;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.inject.Inject;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

import java.io.IOException;
import java.util.Map;

@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class SubscribeServlet extends HttpServlet {
    private static final String ALLOWED_METHODS = "POST, OPTIONS";

    private final ObjectMapper mapper;
    private final RequestValidator validator;
    private final SubscriptionService service;
    private final JsonResponseWriter responses;

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!isJson(request.getContentType())) {
            responses.error(response, HttpServletResponse.SC_UNSUPPORTED_MEDIA_TYPE,
                    "Отправьте запрос в формате application/json");
            return;
        }

        SubscriptionInput input;
        try {
            input = mapper.readValue(request.getInputStream(), SubscriptionInput.class);
        } catch (JsonProcessingException malformed) {
            responses.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Тело запроса должно быть корректным JSON-объектом");
            return;
        }
        var error = validator.findError(input);
        if (error.isPresent()) {
            responses.error(response, HttpServletResponse.SC_BAD_REQUEST, error.get());
            return;
        }

        String ticker = input.getTicker();
        String userId = (String) request.getAttribute(RequestConstants.USER_ID);
        boolean created = service.subscribe(userId, ticker);
        int status = created ? HttpServletResponse.SC_CREATED : HttpServletResponse.SC_OK;
        responses.write(response, status, Map.of("ticker", ticker, "created", created));
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        responses.methodNotAllowed(response, ALLOWED_METHODS);
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Allow", ALLOWED_METHODS);
    }

    private static boolean isJson(String contentType) {
        return contentType != null && "application/json".equalsIgnoreCase(contentType.split(";", 2)[0].strip());
    }
}

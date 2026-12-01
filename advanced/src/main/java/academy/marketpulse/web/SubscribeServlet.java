package academy.marketpulse.web;

import academy.marketpulse.service.SubscriptionService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.inject.Inject;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;

public final class SubscribeServlet extends HttpServlet {
    private final SubscriptionService service;
    private final JsonResponses json;
    private final ObjectMapper mapper;

    @Inject
    public SubscribeServlet(SubscriptionService service, JsonResponses json, ObjectMapper mapper) {
        this.service = service;
        this.json = json;
        this.mapper = mapper;
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String contentType = request.getContentType();
        if (contentType == null || !contentType.split(";", 2)[0].strip().equalsIgnoreCase("application/json")) {
            json.error(response, HttpServletResponse.SC_UNSUPPORTED_MEDIA_TYPE, "Отправьте запрос в формате application/json");
            return;
        }

        SubscriptionInput input;
        try {
            input = mapper.readValue(request.getInputStream(), SubscriptionInput.class);
        } catch (JsonProcessingException e) {
            json.error(response, HttpServletResponse.SC_BAD_REQUEST, "Ожидается JSON-объект с полем ticker");
            return;
        }
        if (!json.valid(input, response)) {
            return;
        }

        String userId = (String) request.getAttribute(BasicAuthFilter.USER_ID);
        boolean created = service.subscribe(userId, input.ticker());
        int status = created ? HttpServletResponse.SC_CREATED : HttpServletResponse.SC_OK;
        json.write(response, status, Map.of("ticker", input.ticker(), "created", created));
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setHeader("Allow", "POST");
        json.error(response, HttpServletResponse.SC_METHOD_NOT_ALLOWED, "Допустимый метод: POST");
    }
}

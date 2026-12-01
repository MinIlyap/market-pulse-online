package academy.marketpulse.web;

import academy.marketpulse.service.SubscriptionService;
import com.google.inject.Inject;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;

public final class SubscribeServlet extends HttpServlet {
    private final SubscriptionService service;
    private final JsonResponses json;

    @Inject
    public SubscribeServlet(SubscriptionService service, JsonResponses json) {
        this.service = service;
        this.json = json;
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        var input = new SubscriptionInput(request.getParameter("ticker"));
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

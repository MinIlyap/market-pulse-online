package academy.marketpulse.web;

import academy.marketpulse.service.SubscriptionService;
import academy.marketpulse.web.filter.BasicAuthFilter;
import academy.marketpulse.web.input.SubscriptionInput;
import com.google.inject.Inject;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.Map;

public final class SubscribeServlet extends HttpServlet {
    private final SubscriptionService service;
    private final JsonHttp json;

    @Inject
    public SubscribeServlet(SubscriptionService service, JsonHttp json) {
        this.service = service;
        this.json = json;
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        var input = json.readValidatedBody(request, response, SubscriptionInput.class);
        if (input.isEmpty()) {
            return;
        }

        String ticker = input.orElseThrow().ticker();
        String userId = (String) request.getAttribute(BasicAuthFilter.USER_ID);
        boolean created = service.subscribe(userId, ticker);
        int status = created ? HttpServletResponse.SC_CREATED : HttpServletResponse.SC_OK;
        json.write(response, status, Map.of("ticker", ticker, "created", created));
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        json.methodNotAllowed(response, "POST");
    }
}

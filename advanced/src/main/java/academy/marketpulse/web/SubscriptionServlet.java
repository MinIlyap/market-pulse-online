package academy.marketpulse.web;

import academy.marketpulse.service.SubscriptionService;
import com.google.inject.Inject;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

public final class SubscriptionServlet extends HttpServlet {
    private final SubscriptionService service;
    private final JsonResponses json;

    @Inject
    public SubscriptionServlet(SubscriptionService service, JsonResponses json) {
        this.service = service;
        this.json = json;
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!"/subscribe".equals(request.getServletPath())) {
            methodNotAllowed(response, "GET");
            return;
        }
        // Практика: сохранить подписку авторизованного пользователя.
        json.error(response, HttpServletResponse.SC_NOT_IMPLEMENTED, "На занятии реализуем POST /subscribe");
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!"/subscriptions".equals(request.getServletPath())) {
            methodNotAllowed(response, "POST");
            return;
        }
        // Практика: вернуть страницу карточек избранного.
        json.error(response, HttpServletResponse.SC_NOT_IMPLEMENTED, "На занятии реализуем GET /subscriptions");
    }

    private void methodNotAllowed(HttpServletResponse response, String allow) throws IOException {
        response.setHeader("Allow", allow);
        json.error(response, HttpServletResponse.SC_METHOD_NOT_ALLOWED, "Допустимый метод: " + allow);
    }
}

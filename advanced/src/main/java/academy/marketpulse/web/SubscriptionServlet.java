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
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            loadPage(request, response);
        } catch (UnsupportedOperationException unfinished) {
            json.error(response, HttpServletResponse.SC_NOT_IMPLEMENTED, unfinished.getMessage());
        }
    }

    private void loadPage(HttpServletRequest request, HttpServletResponse response) throws IOException {
        // TODO: разобрать ticker, page, size через PageInput.from и проверить DTO через json.valid.
        // Взять userId из запроса, вызвать startAsync() и запустить service.cardsAsync(...).
        // Вернуть управление Tomcat. При завершении вычисления записать JSON или ошибку и вызвать complete().
        throw new UnsupportedOperationException("На занятии реализуем GET /subscriptions");
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setHeader("Allow", "GET");
        json.error(response, HttpServletResponse.SC_METHOD_NOT_ALLOWED, "Допустимый метод: GET");
    }
}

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
        // TODO: прочитать ticker, page и size через PageInput.from и проверить параметры через json.valid.
        // BasicAuthFilter уже положил пользователя в атрибут запроса BasicAuthFilter.USER_ID.
        // Вызвать service.cards для выбранной страницы и записать полученный список в JSON со статусом 200.
        throw new UnsupportedOperationException("На занятии реализуем GET /subscriptions");
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setHeader("Allow", "GET");
        json.error(response, HttpServletResponse.SC_METHOD_NOT_ALLOWED, "Допустимый метод: GET");
    }
}

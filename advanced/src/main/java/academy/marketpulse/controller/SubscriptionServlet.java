package academy.marketpulse.controller;

import academy.marketpulse.dto.subscription.PageInput;
import academy.marketpulse.service.SubscriptionService;
import academy.marketpulse.utils.JsonResponseWriter;
import academy.marketpulse.validation.RequestValidator;
import com.google.inject.Inject;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

import java.io.IOException;

@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class SubscriptionServlet extends HttpServlet {
    private static final String ALLOWED_METHODS = "GET, HEAD, OPTIONS";

    private final SubscriptionService service;
    private final RequestValidator validator;
    private final JsonResponseWriter responses;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        // TODO: заменить учебный блок try/catch обработчиком страницы.
        // Прочитать параметры через readPageParameters и вернуть 400 при ошибке разбора или валидации.
        // Взять пользователя из атрибута RequestConstants.USER_ID и передать его вместе с параметрами в service.cards.
        // Вернуть выбранную страницу в JSON со статусом 200.
        try {
            unfinishedExercise();
        } catch (UnsupportedOperationException unfinished) {
            responses.error(response, HttpServletResponse.SC_NOT_IMPLEMENTED, unfinished.getMessage());
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        responses.methodNotAllowed(response, ALLOWED_METHODS);
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Allow", ALLOWED_METHODS);
    }

    private static void unfinishedExercise() {
        throw new UnsupportedOperationException("На занятии реализуем GET /subscriptions");
    }

    private static PageInput readPageParameters(HttpServletRequest request) {
        return new PageInput(request.getParameter("ticker"),
                integerParameter(request, "page", 0), integerParameter(request, "size", 10));
    }

    private static int integerParameter(HttpServletRequest request, String name, int defaultValue) {
        String value = request.getParameter(name);
        return value == null ? defaultValue : Integer.parseInt(value);
    }
}

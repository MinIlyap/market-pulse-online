package academy.marketpulse.controller;

import academy.marketpulse.constants.RequestConstants;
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
        PageInput page;
        try {
            page = PageInput.fromRequest(request);
        } catch (IllegalArgumentException ex) {
            responses.error(response, HttpServletResponse.SC_BAD_REQUEST, ex.getMessage());
            return;
        }

        var error = validator.validate(page);
        if (error.isPresent()) {
            responses.error(response, HttpServletResponse.SC_BAD_REQUEST, error.get());
            return;
        }

        String userId = (String) request.getAttribute(RequestConstants.USER_ID);
        var cards = service.getSubscriptions(userId, page.getTicker(), page.getOffset(), page.getSize());
        responses.write(response, HttpServletResponse.SC_OK, cards);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        responses.methodNotAllowed(response, ALLOWED_METHODS);
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Allow", ALLOWED_METHODS);
    }
}

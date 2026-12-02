package academy.marketpulse.filter;

import academy.marketpulse.config.AppConfig;
import academy.marketpulse.config.UserAccount;
import academy.marketpulse.utils.JsonResponseWriter;
import com.google.inject.Inject;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Collections;
import java.util.Set;

import static academy.marketpulse.constants.RequestConstants.USER_ID;

@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class BasicAuthFilter extends HttpFilter {
    private static final String BASIC_PREFIX = "Basic ";

    private final AppConfig config;
    private final JsonResponseWriter responses;

    @Override
    protected void doFilter(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        UserAccount user = authenticate(request.getHeader("Authorization"));
        if (user == null) {
            response.setHeader("WWW-Authenticate", "Basic realm=\"Market Pulse\", charset=\"UTF-8\"");
            responses.error(response, HttpServletResponse.SC_UNAUTHORIZED, "Введите логин и пароль");
            return;
        }

        Set<String> allowedRoles = config.getAllowedRolesByUri().getOrDefault(request.getServletPath(), Set.of());
        if (Collections.disjoint(user.getRoles(), allowedRoles)) {
            responses.error(response, HttpServletResponse.SC_FORBIDDEN, "У пользователя нет доступа к этому ресурсу");
            return;
        }

        request.setAttribute(USER_ID, user.getUsername());
        chain.doFilter(request, response);
    }

    private UserAccount authenticate(String header) {
        if (header == null || !header.regionMatches(true, 0, BASIC_PREFIX, 0, BASIC_PREFIX.length())) {
            return null;
        }
        String credentials;
        try {
            byte[] decoded = Base64.getDecoder().decode(header.substring(BASIC_PREFIX.length()).strip());
            credentials = new String(decoded, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException invalidBase64) {
            return null;
        }
        int separator = credentials.indexOf(':');
        if (separator <= 0) {
            return null;
        }
        UserAccount user = config.getUsers().get(credentials.substring(0, separator));
        if (user == null) {
            return null;
        }
        byte[] expected = user.getPassword().getBytes(StandardCharsets.UTF_8);
        byte[] actual = credentials.substring(separator + 1).getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, actual) ? user : null;
    }
}

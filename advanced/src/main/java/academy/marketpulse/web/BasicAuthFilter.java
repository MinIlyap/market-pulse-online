package academy.marketpulse.web;

import academy.marketpulse.config.AppSettings;
import com.google.inject.Inject;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

public final class BasicAuthFilter extends HttpFilter {
    public static final String USER_ID = "userId";
    private final String username;
    private final byte[] expected;
    private final JsonResponses json;

    @Inject
    public BasicAuthFilter(AppSettings settings, JsonResponses json) {
        this.username = settings.username();
        this.expected = (username + ":" + settings.password()).getBytes(StandardCharsets.UTF_8);
        this.json = json;
    }

    @Override
    protected void doFilter(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (!matches(request.getHeader("Authorization"))) {
            response.setHeader("WWW-Authenticate", "Basic realm=\"Market Pulse\", charset=\"UTF-8\"");
            json.error(response, HttpServletResponse.SC_UNAUTHORIZED, "Введите логин и пароль");
            return;
        }
        request.setAttribute(USER_ID, username);
        chain.doFilter(request, response);
    }

    private boolean matches(String header) {
        if (header == null || !header.regionMatches(true, 0, "Basic ", 0, 6)) {
            return false;
        }
        try {
            byte[] actual = Base64.getDecoder().decode(header.substring(6).strip());
            return MessageDigest.isEqual(expected, actual);
        } catch (IllegalArgumentException invalidBase64) {
            return false;
        }
    }
}

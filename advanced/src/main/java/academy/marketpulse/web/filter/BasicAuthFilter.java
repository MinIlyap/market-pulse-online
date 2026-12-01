package academy.marketpulse.web.filter;

import academy.marketpulse.config.AppSettings;
import academy.marketpulse.web.JsonHttp;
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
    private static final String BASIC_PREFIX = "Basic ";

    private final String username;
    private final byte[] expectedCredentials;
    private final JsonHttp json;

    @Inject
    public BasicAuthFilter(AppSettings settings, JsonHttp json) {
        this.username = settings.username();
        this.expectedCredentials = (username + ":" + settings.password()).getBytes(StandardCharsets.UTF_8);
        this.json = json;
    }

    @Override
    protected void doFilter(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (!hasValidCredentials(request.getHeader("Authorization"))) {
            response.setHeader("WWW-Authenticate", "Basic realm=\"Market Pulse\", charset=\"UTF-8\"");
            json.error(response, HttpServletResponse.SC_UNAUTHORIZED, "Введите логин и пароль");
            return;
        }
        request.setAttribute(USER_ID, username);
        chain.doFilter(request, response);
    }

    private boolean hasValidCredentials(String header) {
        if (header == null || !header.regionMatches(true, 0, BASIC_PREFIX, 0, BASIC_PREFIX.length())) {
            return false;
        }
        try {
            byte[] actual = Base64.getDecoder().decode(header.substring(BASIC_PREFIX.length()).strip());
            return MessageDigest.isEqual(expectedCredentials, actual);
        } catch (IllegalArgumentException invalidBase64) {
            return false;
        }
    }
}

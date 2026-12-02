package academy.marketpulse.config;

import lombok.Data;
import lombok.ToString;

import java.net.URI;
import java.util.Map;
import java.util.Set;

@Data
@ToString(onlyExplicitlyIncluded = true)
public final class AppConfig {
    private final Map<String, UserAccount> users;
    private final Map<String, Set<String>> allowedRolesByUri;
    private final URI quotesUrl;
    @ToString.Include
    private final String repository;
    private final String jdbcUrl;
    private final String dbUser;
    private final String dbPassword;
    @ToString.Include
    private final int poolSize;

    @Data
    public static final class UserAccount {
        private final String username;
        @ToString.Exclude
        private final String password;
        private final Set<String> roles;
    }
}

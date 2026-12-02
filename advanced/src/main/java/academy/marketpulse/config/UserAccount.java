package academy.marketpulse.config;

import lombok.Data;
import lombok.ToString;

import java.util.Set;

@Data
public final class UserAccount {
    private final String username;
    @ToString.Exclude
    private final String password;
    private final Set<String> roles;
}

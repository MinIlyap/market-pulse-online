package academy.marketpulse.config;

import lombok.experimental.UtilityClass;
import org.apache.commons.configuration2.CompositeConfiguration;
import org.apache.commons.configuration2.Configuration;
import org.apache.commons.configuration2.builder.fluent.Configurations;
import org.apache.commons.configuration2.ex.ConfigurationException;

import java.io.File;
import java.net.URI;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@UtilityClass
public class AppConfigLoader {
    public static AppConfig load() {
        var configurations = new Configurations();
        var values = new CompositeConfiguration();
        var file = System.getProperty("marketpulse.config", System.getenv("MARKETPULSE_CONFIG"));
        try {
            if (file != null && !file.isBlank()) {
                values.addConfiguration(configurations.properties(new File(file)));
            }
            values.addConfiguration(configurations.properties(
                    AppConfig.class.getResource("/marketpulse.properties")));
            return new AppConfig(readUsers(values), readAllowedRoles(values.subset("auth.routes")),
                    URI.create(values.getString("quotes.url")), values.getString("repository"),
                    values.getString("db.url"), values.getString("db.user"),
                    values.getString("db.password"), values.getInt("db.poolSize"));
        } catch (ConfigurationException error) {
            throw new IllegalStateException("Не удалось прочитать настройки Market Pulse", error);
        }
    }

    private static Map<String, AppConfig.UserAccount> readUsers(Configuration values) {
        if (values.containsKey("auth.username") || values.containsKey("auth.password")) {
            throw new IllegalArgumentException("Задайте список auth.users и пароль и роли для каждого пользователя");
        }
        var users = new HashMap<String, AppConfig.UserAccount>();
        for (String username : readList(values, "auth.users")) {
            String prefix = "auth.user." + username;
            String password = values.getString(prefix + ".password");
            if (password == null || password.isBlank()) {
                throw new IllegalArgumentException("Отсутствует пароль для пользователя " + username);
            }
            users.put(username, new AppConfig.UserAccount(username, password, readList(values, prefix + ".roles")));
        }
        return Map.copyOf(users);
    }

    private static Map<String, Set<String>> readAllowedRoles(Configuration routes) {
        var allowedRoles = new HashMap<String, Set<String>>();
        routes.getKeys().forEachRemaining(uri -> allowedRoles.put(uri, readList(routes, uri)));
        return Map.copyOf(allowedRoles);
    }

    private static Set<String> readList(Configuration values, String key) {
        return Arrays.stream(values.getString(key, "").split(","))
                .map(String::strip)
                .filter(value -> !value.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }
}

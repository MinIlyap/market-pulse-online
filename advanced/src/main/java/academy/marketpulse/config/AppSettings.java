package academy.marketpulse.config;

import org.apache.commons.configuration2.CompositeConfiguration;
import org.apache.commons.configuration2.builder.fluent.Configurations;
import org.apache.commons.configuration2.ex.ConfigurationException;

import java.io.File;
import java.net.URI;

public record AppSettings(String username, String password, URI quotesUrl, String repository,
                          String jdbcUrl, String dbUser, String dbPassword, int poolSize) {
    public static AppSettings load() {
        var configurations = new Configurations();
        var values = new CompositeConfiguration();
        var file = System.getProperty("marketpulse.config", System.getenv("MARKETPULSE_CONFIG"));
        try {
            if (file != null && !file.isBlank()) {
                values.addConfiguration(configurations.properties(new File(file)));
            }
            values.addConfiguration(configurations.properties(
                    AppSettings.class.getResource("/marketpulse.properties")));
            return new AppSettings(values.getString("auth.username"), values.getString("auth.password"),
                    URI.create(values.getString("quotes.url")), values.getString("repository"),
                    values.getString("db.url"), values.getString("db.user"),
                    values.getString("db.password"), values.getInt("db.poolSize"));
        } catch (ConfigurationException error) {
            throw new IllegalStateException("Не удалось прочитать настройки Market Pulse", error);
        }
    }
}

package academy.marketpulse.config;

import org.apache.commons.configuration2.CompositeConfiguration;
import org.apache.commons.configuration2.builder.fluent.Configurations;
import org.apache.commons.configuration2.ex.ConfigurationException;

import java.io.File;
import java.net.URI;

public final class AppConfigLoader {
    private AppConfigLoader() {
    }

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
            return new AppConfig(values.getString("auth.username"), values.getString("auth.password"),
                    URI.create(values.getString("quotes.url")), values.getString("repository"),
                    values.getString("db.url"), values.getString("db.user"),
                    values.getString("db.password"), values.getInt("db.poolSize"));
        } catch (ConfigurationException error) {
            throw new IllegalStateException("Не удалось прочитать настройки Market Pulse", error);
        }
    }
}

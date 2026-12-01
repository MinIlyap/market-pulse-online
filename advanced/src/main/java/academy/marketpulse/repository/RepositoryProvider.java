package academy.marketpulse.repository;

import academy.marketpulse.config.AppConfig;

public interface RepositoryProvider {
    String name();

    Storage open(AppConfig appConfig);
}

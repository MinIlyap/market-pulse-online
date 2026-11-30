package academy.marketpulse.storage;

import academy.marketpulse.config.AppSettings;

public interface RepositoryProvider {
    String name();

    Storage open(AppSettings settings);
}

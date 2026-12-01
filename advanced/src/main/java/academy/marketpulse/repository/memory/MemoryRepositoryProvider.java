package academy.marketpulse.repository.memory;

import academy.marketpulse.config.AppConfig;
import academy.marketpulse.repository.RepositoryProvider;
import academy.marketpulse.repository.Storage;

public final class MemoryRepositoryProvider implements RepositoryProvider {
    @Override
    public String name() {
        return "memory";
    }

    @Override
    public Storage open(AppConfig appConfig) {
        var repository = new InMemorySubscriptionRepository();
        return () -> repository;
    }
}

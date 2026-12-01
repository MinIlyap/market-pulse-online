package academy.marketpulse.storage.memory;

import academy.marketpulse.config.AppSettings;
import academy.marketpulse.storage.RepositoryProvider;
import academy.marketpulse.storage.Storage;

public final class MemoryRepositoryProvider implements RepositoryProvider {
    @Override
    public String name() {
        return "memory";
    }

    @Override
    public Storage open(AppSettings settings) {
        var repository = new InMemorySubscriptionRepository();
        return () -> repository;
    }
}

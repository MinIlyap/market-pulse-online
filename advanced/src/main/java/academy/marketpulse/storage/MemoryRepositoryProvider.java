package academy.marketpulse.storage;

import academy.marketpulse.config.AppSettings;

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

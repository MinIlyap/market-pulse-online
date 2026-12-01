package academy.marketpulse.repository;

/**
 * Bootstrap держит хранилище до остановки приложения, затем возвращает его ресурсы.
 */
public interface Storage extends AutoCloseable {
    SubscriptionRepository getRepository();

    @Override
    default void close() {
        // У хранилища в памяти нет внешних ресурсов.
    }
}

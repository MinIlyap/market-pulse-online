package academy.marketpulse.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class InMemorySubscriptionRepositoryTest {
    private final SubscriptionRepository repository = new InMemorySubscriptionRepository();

    @Test
    void concurrentRequestsCreateOneSubscription() {
        long created = IntStream.range(0, 100).parallel()
                .filter(i -> repository.subscribe("alice", "SBER"))
                .count();
        assertEquals(1L, created);
        assertEquals(List.of("SBER"), repository.find("alice", "", 0, 10));
    }

    @Test
    void selectsOneUsersSortedPrefixBeforeApplyingOffsetAndLimit() {
        for (String ticker : List.of("YDEX", "SBERP", "SELG", "SBER", "AFLT")) {
            repository.subscribe("alice", ticker);
        }
        repository.subscribe("bob", "SBERX");
        assertEquals(List.of("SBERP", "SELG"), repository.find("alice", "S", 1, 2));
        assertEquals(List.of("SBERX"), repository.find("bob", "", 0, 10));
        assertTrue(repository.find("alice", "%", 0, 10).isEmpty());
        assertTrue(repository.find("alice", "_", 0, 10).isEmpty());
        assertTrue(repository.find("alice", "", 12, 4).isEmpty());
    }
}

package academy.backend.market_pulse.practice.incidents.subscription;

final class QuoteSubscription {
    @FunctionalInterface
    interface Feed {
        void listen() throws InterruptedException;
    }

    private final Thread reader;
    private boolean closed;

    private QuoteSubscription(Feed feed) {
        reader = Thread.ofPlatform().name("quote-feed").unstarted(() -> readUpdates(feed));
    }

    static QuoteSubscription start(Feed feed) {
        var subscription = new QuoteSubscription(feed);
        subscription.reader.start();
        return subscription;
    }

    void close() throws InterruptedException {
        reader.interrupt();
        reader.join();
    }

    synchronized boolean isClosed() {
        return closed;
    }

    private void readUpdates(Feed feed) {
        try {
            feed.listen();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } finally {
            markClosed();
        }
    }

    private synchronized void markClosed() {
        closed = true;
    }
}

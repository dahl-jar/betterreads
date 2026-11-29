package com.betterreads.features.coverimages;

import static com.betterreads.features.coverimages.CoverImageFixtures.APPLE_COVER;
import static com.betterreads.features.coverimages.CoverImageFixtures.ISBN;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.Test;

// PMD.DoNotUseThreads: concurrent requests need real threads
@SuppressWarnings("PMD.DoNotUseThreads")
class CoverMirrorWaitTest extends CoverMirrorGateFixture {

    private static final Duration PROMPT = Duration.ofSeconds(2);

    @Test
    void shouldTurnAwayWaitersOverTheLimit() throws InterruptedException {
        final CoverMirrorGate gate = gate(LIMIT, MAX_WAIT, 1);
        hold(APPLE_COVER, OBJECT_KEY);
        final List<Thread> threads = new CopyOnWriteArrayList<>();
        final Optional<String> turnedAway;
        final Duration waited;
        try (ExecutorService pool = Executors.newFixedThreadPool(2, track(threads))) {
            assertThat(lead(pool, gate)).isTrue();
            pool.execute(() -> gate.mirror(ISBN, APPLE_COVER));
            awaitParked(threads, 2);
            final long before = System.nanoTime();

            turnedAway = gate.mirror(ISBN, APPLE_COVER);

            waited = Duration.ofNanos(System.nanoTime() - before);
            release().countDown();
        }

        assertThat(turnedAway).isEmpty();
        assertThat(waited).isLessThan(PROMPT);
    }
}

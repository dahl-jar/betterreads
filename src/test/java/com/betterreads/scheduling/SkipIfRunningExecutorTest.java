package com.betterreads.scheduling;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SkipIfRunningExecutorTest {

    private static final int AFTER_FAILURE_RUNS = 3;

    private static final int AFTER_REJECTION_RUNS = 4;

    private final Executor sameThread = Runnable::run;

    @Test
    @DisplayName("should skip a job submitted while one is running")
    void shouldSkipJobWhenOneIsRunning() {
        final SkipIfRunningExecutor executor = new SkipIfRunningExecutor(sameThread);
        final AtomicBoolean innerStarted = new AtomicBoolean();
        final Runnable resubmitting = () -> innerStarted.set(executor.tryRun(() -> { }));

        final boolean outerStarted = executor.tryRun(resubmitting);

        assertThat(outerStarted).isTrue();
        assertThat(innerStarted).isFalse();
    }

    @Test
    @DisplayName("should run the next job when the previous one completed, threw or was rejected")
    void shouldRunNextJobWhenPreviousEnded() {
        final AtomicBoolean rejectNext = new AtomicBoolean();
        final Executor delegate = task -> {
            if (rejectNext.getAndSet(false)) {
                throw new RejectedExecutionException("queue full");
            }
            task.run();
        };
        final SkipIfRunningExecutor executor = new SkipIfRunningExecutor(delegate);
        final AtomicInteger runs = new AtomicInteger();
        final Runnable failing = () -> {
            throw new IllegalStateException("job failed");
        };

        executor.tryRun(runs::incrementAndGet);
        assertThat(executor.tryRun(runs::incrementAndGet)).isTrue();
        assertThat(runs).hasValue(2);

        assertThatThrownBy(() -> executor.tryRun(failing)).isInstanceOf(IllegalStateException.class);
        assertThat(executor.tryRun(runs::incrementAndGet)).isTrue();
        assertThat(runs).hasValue(AFTER_FAILURE_RUNS);

        rejectNext.set(true);
        assertThatThrownBy(() -> executor.tryRun(runs::incrementAndGet))
            .isInstanceOf(RejectedExecutionException.class);
        assertThat(executor.tryRun(runs::incrementAndGet)).isTrue();
        assertThat(runs).hasValue(AFTER_REJECTION_RUNS);
    }
}

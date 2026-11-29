package com.betterreads.sse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.betterreads.sse.RecordingSseStreams.RecordingEmitter;
import com.betterreads.testsupport.ConcurrentCalls;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

class SseStreamsTest {

    private static final String KEY = "book-one";

    private static final String OTHER_KEY = "book-two";

    private static final int STREAM_CAP = 500;

    private static final String EVENT = "book-updated";

    private static final String DATA = "Dune";

    private static final String OTHER_DATA = "Hyperion";

    private static final String KEEPALIVE = "keepalive";

    private static final String FAILED_TO_SEND = "Failed to send";

    private static final IllegalStateException UNWRITABLE =
        new IllegalStateException(FAILED_TO_SEND, new IllegalArgumentException("no converter"));

    private static final int WORKERS = 4;

    private static final int CYCLES = 5_000;

    private final RecordingSseStreams streams = new RecordingSseStreams();

    @ParameterizedTest
    @MethodSource("disconnects")
    void shouldDropKeyAndFreeSlotWhenStreamEnds(final Consumer<RecordingEmitter> disconnect) {
        IntStream.range(1, STREAM_CAP).forEach(ignored -> streams.register(OTHER_KEY));
        streams.register(KEY);
        final RecordingEmitter emitter = streams.lastEmitter();
        assertThat(streams.atCapacity()).isTrue();

        disconnect.accept(emitter);

        assertThat(streams.openKeys()).doesNotContain(KEY);
        assertThat(streams.atCapacity()).isFalse();
    }

    static Stream<Named<Consumer<RecordingEmitter>>> disconnects() {
        return Stream.of(
            Named.of("client closes", RecordingEmitter::finish),
            Named.of("timeout", RecordingEmitter::expire),
            Named.of("network error", RecordingEmitter::fail));
    }

    @Test
    void shouldFreeSlotsWhenStreamsOpenAndCloseInParallel()
            throws InterruptedException, ExecutionException, TimeoutException {
        ConcurrentCalls.run(WORKERS, () -> {
            openAndClose();
            return true;
        });

        IntStream.range(1, STREAM_CAP).forEach(ignored -> streams.register(KEY));

        assertThat(streams.atCapacity()).isFalse();
    }

    @Test
    void shouldKeepSlotCountWhenTakenStreamEnds() {
        streams.register(KEY);
        final RecordingEmitter taken = streams.lastEmitter();
        streams.take(KEY);
        taken.finish();

        IntStream.range(0, STREAM_CAP).forEach(ignored -> streams.register(KEY));

        assertThat(streams.atCapacity()).isTrue();
    }

    @Test
    void shouldCloseWithErrorWhenCompleteFails() {
        final SseEmitter emitter = mock(SseEmitter.class);
        doThrow(new IllegalStateException("async request already completed")).when(emitter).complete();

        streams.sendAndComplete(emitter, EVENT, DATA);

        verify(emitter).completeWithError(any(IllegalStateException.class));
    }

    private void openAndClose() {
        IntStream.range(0, CYCLES).forEach(ignored -> {
            final RecordingEmitter emitter = (RecordingEmitter) streams.register(KEY);
            emitter.finish();
        });
    }

    @Nested
    class WhenSendFails {

        @Test
        void shouldSendEventToOpenStreamsWhenOneStreamIsClosed() {
            streams.register(KEY);
            final RecordingEmitter first = streams.lastEmitter();
            registerClosed();
            streams.register(KEY);
            final RecordingEmitter third = streams.lastEmitter();

            streams.send(KEY, EVENT, DATA);

            assertThat(first.sent()).last().asString().contains(DATA);
            assertThat(third.sent()).last().asString().contains(DATA);

            streams.send(KEY, EVENT, OTHER_DATA);

            assertThat(first.sent()).last().asString().contains(OTHER_DATA);
            assertThat(third.sent()).last().asString().contains(OTHER_DATA);

            streams.heartbeat();

            assertThat(first.sent()).last().asString().contains(KEEPALIVE);
            assertThat(third.sent()).last().asString().contains(KEEPALIVE);
        }

        @ParameterizedTest
        @MethodSource("failedSends")
        void shouldFreeStreamWhenSendFailsWithoutCallback(final Consumer<SseStreams> failedSend) {
            IntStream.range(1, STREAM_CAP).forEach(ignored -> streams.register(OTHER_KEY));
            streams.register(KEY);
            final RecordingEmitter failing = streams.lastEmitter();
            failing.failSends();

            failedSend.accept(streams);

            assertThat(streams.openKeys()).containsExactly(OTHER_KEY);
            assertThat(streams.atCapacity()).isFalse();
        }

        static Stream<Named<Consumer<SseStreams>>> failedSends() {
            return Stream.of(
                Named.of("event", target -> target.send(KEY, EVENT, DATA)),
                Named.of("heartbeat", SseStreams::heartbeat));
        }

        @ParameterizedTest
        @MethodSource("failures")
        void shouldCloseWithErrorOnlyWhenStreamIsStillOpen(
                final Exception failure, final @Nullable Throwable expectedClose) {
            streams.register(KEY);
            final RecordingEmitter emitter = streams.lastEmitter();
            emitter.failSendsWith(failure);

            streams.heartbeat();

            assertThat(emitter.closedWith()).isSameAs(expectedClose);
        }

        static Stream<Arguments> failures() {
            return Stream.of(
                Arguments.of(Named.of("closed client", RecordingSseStreams.CLOSED_CLIENT), null),
                Arguments.of(Named.of("large event to closed client",
                    new IllegalStateException(FAILED_TO_SEND, RecordingSseStreams.CLOSED_CLIENT)), null),
                Arguments.of(Named.of("already completed",
                    new IllegalStateException("ResponseBodyEmitter has already completed")), null),
                Arguments.of(Named.of("event cannot be written", UNWRITABLE), UNWRITABLE));
        }

        private RecordingEmitter registerClosed() {
            streams.register(KEY);
            final RecordingEmitter closed = streams.lastEmitter();
            closed.closeClient();
            return closed;
        }
    }
}

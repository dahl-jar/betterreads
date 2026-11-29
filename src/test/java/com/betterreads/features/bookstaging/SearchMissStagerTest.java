package com.betterreads.features.bookstaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.betterreads.bookdiscovery.BookDiscovery;
import java.net.ConnectException;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mockito;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.core.codec.DecodingException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.WebClientResponseException;

class SearchMissStagerTest {

    private static final Duration DEDUP_WINDOW = Duration.ofMinutes(10);

    private static final Executor SAME_THREAD = Runnable::run;

    private static final int DISTINCT_QUERIES = 3;

    private static final String DUNE = "dune";

    private static final String FOUNDATION = "foundation";

    private final BookDiscovery bookDiscovery = Mockito.mock(BookDiscovery.class);

    private final SearchMissStager stager = new SearchMissStager(bookDiscovery, SAME_THREAD, DEDUP_WINDOW);

    @Test
    @DisplayName("should drop a repeat query, also one differing by case and space, and stage distinct queries")
    void shouldDropQueryWhenRepeated() {
        stager.stage(DUNE);
        stager.stage(DUNE);
        stager.stage("Mistborn");
        stager.stage("  mistborn ");
        stager.stage(FOUNDATION);

        verify(bookDiscovery, times(1)).searchAndStage(DUNE);
        verify(bookDiscovery, times(DISTINCT_QUERIES)).searchAndStage(Mockito.anyString());
        verify(bookDiscovery, times(1)).searchAndStage(FOUNDATION);
    }

    @Test
    @DisplayName("should drop a repeat while the run is in flight")
    void shouldDropRepeatWhileRunIsInFlight() {
        final List<Runnable> queued = new ArrayList<>();
        final SearchMissStager queuedStager = new SearchMissStager(bookDiscovery, queued::add, DEDUP_WINDOW);

        queuedStager.stage(DUNE);
        queuedStager.stage(DUNE);

        assertThat(queued).hasSize(1);
    }

    @Test
    @DisplayName("should retry a query whose first submission the executor rejected")
    void shouldRetryQueryWhenExecutorRejectedFirst() {
        final AtomicInteger submissions = new AtomicInteger();
        final AtomicBoolean reject = new AtomicBoolean(true);
        final Executor flaky = task -> {
            submissions.incrementAndGet();
            if (reject.get()) {
                throw new RejectedExecutionException("pool full");
            }
            task.run();
        };
        final SearchMissStager flakyStager = new SearchMissStager(bookDiscovery, flaky, DEDUP_WINDOW);

        flakyStager.stage(DUNE);
        reject.set(false);
        flakyStager.stage(DUNE);

        assertThat(submissions.get()).isEqualTo(2);
        verify(bookDiscovery, times(1)).searchAndStage(DUNE);
    }

    @Nested
    @ExtendWith(OutputCaptureExtension.class)
    @DisplayName("after a staging run ends")
    class RunEnd {

        private static final String SOURCE_URL = "https://source.example/search";

        private static final String BAD_BODY = "bad body";

        static Stream<RuntimeException> failures() {
            return Stream.of(
                StubSourceClients.serviceUnavailable(),
                StubSourceClients.rateLimited(),
                new QueryTimeoutException("database timed out"),
                new DecodingException(BAD_BODY),
                new RejectedExecutionException("source pool full"),
                requestTo(URI.create(SOURCE_URL)));
        }

        private static WebClientResponseException responseFrom(final HttpStatus status, final URI uri) {
            return WebClientResponseException.create(
                status.value(), status.getReasonPhrase(), HttpHeaders.EMPTY, new byte[0], null,
                new MockClientHttpRequest(HttpMethod.GET, uri));
        }

        private static WebClientRequestException requestTo(final URI uri) {
            return new WebClientRequestException(
                new ConnectException("Connection refused"), HttpMethod.GET, uri, HttpHeaders.EMPTY);
        }

        @ParameterizedTest
        @MethodSource("failures")
        @DisplayName("should stage again when the run fails")
        void shouldStageAgainWhenRunFails(final RuntimeException failure) {
            doThrow(failure).when(bookDiscovery).searchAndStage(DUNE);

            stager.stage(DUNE);
            stager.stage(DUNE);

            verify(bookDiscovery, times(2)).searchAndStage(DUNE);
        }

        static Stream<RuntimeException> failuresFromForgedHost() {
            final URI forgedUri = Mockito.mock(URI.class);
            Mockito.when(forgedUri.getHost()).thenReturn("source.example\nforged");
            return Stream.of(responseFrom(HttpStatus.SERVICE_UNAVAILABLE, forgedUri), requestTo(forgedUri));
        }

        @ParameterizedTest
        @MethodSource("failuresFromForgedHost")
        @DisplayName("should strip line breaks from the logged host")
        void shouldStripLineBreaksFromLoggedHost(final RuntimeException failure, final CapturedOutput output) {
            doThrow(failure).when(bookDiscovery).searchAndStage(DUNE);

            stager.stage(DUNE);

            assertThat(output.getOut()).contains(" from source.exampleforged");
        }
    }
}

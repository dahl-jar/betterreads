package com.betterreads.features.metadatacheck;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.LongStream;

import com.betterreads.book.Book;
import com.betterreads.book.BookRepository;
import com.betterreads.book.ResolvedCredit;
import com.betterreads.booksource.CreditRole;
import com.betterreads.book.BookUpsertService;
import com.betterreads.book.VerifiedMetadata;
import com.betterreads.booksource.SeriesEntry;
import com.betterreads.testsupport.Books;
import com.betterreads.clients.websearch.CheckOutcome;
import com.betterreads.clients.websearch.CheckedBook;
import com.betterreads.clients.websearch.MetadataCheckClient;
import com.betterreads.clients.websearch.MetadataCheckRequest;
import com.betterreads.clients.websearch.MetadataJson;
import com.betterreads.clients.websearch.SeriesBook;
import com.betterreads.clients.websearch.SourceGroup;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

class MetadataCheckServiceTest {

    private static final long BOOK_ID = MetadataJson.BOOK_ID;

    private static final long OTHER_ID = MetadataJson.OTHER_ID;

    private static final int APPLIED_RUNS = 4;

    private static final int YEAR = MetadataJson.YEAR;

    private static final int VERSION = MetadataCheckSamples.CHECK_VERSION;

    private static final String TITLE = MetadataJson.TITLE;

    private static final String AUTHOR = "book author";

    private static final String CO_AUTHOR = "other author";

    private static final String SERIES = MetadataJson.SERIES;

    private static final String ISBN = MetadataJson.ISBN;

    private static final String LAST_KING = "The Last King of Osten Ard";

    private static final String GONE = "gone";

    private static final SeriesEntry UNIVERSE = MetadataJson.UNIVERSE_ENTRY;

    private static final String GOLDEN_SON = MetadataJson.GOLDEN_SON;

    private static final int MAX_ATTEMPTS = MetadataCheckSamples.MAX_ATTEMPTS;

    private static final CheckOutcome FAILED = new CheckOutcome.BatchFailed("exit 1");

    private static final CheckOutcome HALTED = new CheckOutcome.RunHalted("You have hit your session limit");

    private static final VerifiedMetadata CORRECTED =
        new VerifiedMetadata(TITLE, List.of(AUTHOR), YEAR, SERIES, 1.0, null, ISBN, null);

    private final MetadataCheckRepository books = mock(MetadataCheckRepository.class);

    private final BookRepository catalog = mock(BookRepository.class);

    private final MetadataCheckClient client = mock(MetadataCheckClient.class);

    private final BookUpsertService upsert = mock(BookUpsertService.class);

    private final MetadataCheckService service =
        new MetadataCheckService(books, catalog, client, upsert, MetadataCheckSamples.properties(true));

    private void givenBooks(final List<Book> found) {
        final List<Long> ids = Books.idsOf(found);
        when(books.findIdsDueForCheck(any(OffsetDateTime.class), any(Pageable.class))).thenReturn(ids);
        when(catalog.findWithSubjectsByBookIdIn(ids)).thenReturn(found);
    }

    private static List<Book> booksNumbered(final int count) {
        return LongStream.rangeClosed(1, count).mapToObj(MetadataCheckServiceTest::book).toList();
    }

    @Nested
    class Batching {

        @Test
        void shouldSendTenBooksPerCall() {
            givenBooks(booksNumbered(2 * MetadataCheckSamples.BATCH_SIZE));
            givenAnswers(Map.of());
            final ArgumentCaptor<List<MetadataCheckRequest>> batches = ArgumentCaptor.captor();

            service.checkDueBooks();

            verify(client, times(2)).check(batches.capture(), any());
            final List<List<MetadataCheckRequest>> sent = batches.getAllValues();
            assertThat(sent).extracting(List::size)
                .containsExactly(MetadataCheckSamples.BATCH_SIZE, MetadataCheckSamples.BATCH_SIZE);
            verify(books).findIdsDueForCheck(any(OffsetDateTime.class),
                eq(PageRequest.ofSize(MetadataCheckSamples.MAX_BOOKS)));

            clearInvocations(client);
            givenBooks(List.of(MetadataCheckSamples.withGenre(book(BOOK_ID), "Comics"),
                MetadataCheckSamples.withGenre(book(OTHER_ID), "Fantasy")));
            givenAnswers(Map.of());

            assertThat(checkedGroups()).containsExactly(SourceGroup.COMIC, SourceGroup.SFF);
        }

        @Test
        void shouldStopTheRunOnAUsageLimit() {
            givenBooks(booksNumbered(2 * MetadataCheckSamples.BATCH_SIZE));
            when(client.check(any(), any())).thenReturn(HALTED);

            service.checkDueBooks();

            verify(client, times(1)).check(any(), any());
            verify(upsert).deferMetadataCheck(eq(BOOK_ID), any(), eq(MAX_ATTEMPTS));
            verify(upsert, never()).deferMetadataCheck(eq(MetadataCheckSamples.BATCH_SIZE + 1L), any(), anyInt());
        }
    }

    @Nested
    class Applying {

        @Test
        void shouldSendBookDetails() {
            final Book book = book(BOOK_ID);
            book.replaceCredits(List.of(
                new ResolvedCredit(Books.author(AUTHOR), CreditRole.AUTHOR),
                new ResolvedCredit(Books.author(CO_AUTHOR), CreditRole.AUTHOR)));
            book.setFirstPublishYear(YEAR);
            book.setIsbn(ISBN);
            book.applySeries(List.of(new SeriesEntry(SERIES, 1), UNIVERSE), true);
            givenBooks(List.of(book));
            when(books.findSeriesBooks(SERIES, BOOK_ID)).thenReturn(List.of(new SeriesBook(GOLDEN_SON, 2.0)));

            final List<MetadataCheckRequest> requests = checkedBatch();

            assertThat(requests).containsExactly(new MetadataCheckRequest(
                BOOK_ID, TITLE, List.of(AUTHOR, CO_AUTHOR), YEAR, SERIES, 1.0, ISBN, UNIVERSE,
                List.of(new SeriesBook(GOLDEN_SON, 2.0)), null));
        }

        @Test
        void shouldApplyCorrections() {
            checkConfirmedBook();
            final VerifiedMetadata withEvidence = MetadataCheckSamples.yearWithEvidence();
            checkWithAnswer(withEvidence);
            final VerifiedMetadata cleared = MetadataCheckSamples.clearsOnly();
            checkWithAnswer(cleared);
            when(books.findSeriesNames()).thenReturn(List.of(LAST_KING));
            checkWithAnswer(
                new VerifiedMetadata(null, null, null, "last king of osten ard", 1.0, null, null, null));
            final ArgumentCaptor<VerifiedMetadata> applied = ArgumentCaptor.captor();

            verify(upsert, times(APPLIED_RUNS)).applyVerified(eq(BOOK_ID), applied.capture(), eq(VERSION));

            assertThat(applied.getAllValues()).containsExactly(CORRECTED, withEvidence, cleared,
                new VerifiedMetadata(null, null, null, LAST_KING, 1.0, null, null, null));
            verify(upsert, never()).deferMetadataCheck(anyLong(), any(), anyInt());
        }

        @Test
        void shouldContinueAfterFailedBook() {
            givenBooks(List.of(book(BOOK_ID), book(OTHER_ID)));
            givenAnswers(Map.of(BOOK_ID, MetadataCheckSamples.confirmed(CORRECTED),
                OTHER_ID, MetadataCheckSamples.confirmed(CORRECTED)));
            when(upsert.applyVerified(BOOK_ID, CORRECTED, VERSION)).thenThrow(new IllegalArgumentException(GONE));

            service.checkDueBooks();

            verify(upsert).applyVerified(OTHER_ID, CORRECTED, VERSION);
        }

        private void checkWithAnswer(final VerifiedMetadata found) {
            givenAnswers(Map.of(BOOK_ID, MetadataCheckSamples.confirmed(found)));
            service.checkDueBooks();
        }
    }

    @Nested
    class Deferring {

        @Test
        void shouldContinueAfterAFailedDeferral() {
            givenBooks(List.of(book(BOOK_ID), book(OTHER_ID)));
            givenAnswers(Map.of(BOOK_ID, MetadataCheckSamples.unconfirmed(),
                OTHER_ID, MetadataCheckSamples.unconfirmed()));
            when(upsert.deferMetadataCheck(eq(BOOK_ID), any(), anyInt()))
                .thenThrow(new IllegalArgumentException(GONE));

            service.checkDueBooks();

            verify(upsert).deferMetadataCheck(eq(OTHER_ID), any(), eq(MAX_ATTEMPTS));
        }

        @Test
        void shouldDeferABookWithNothingVerified() {
            givenBooks(List.of(book(BOOK_ID)));
            givenAnswers(Map.of(BOOK_ID, MetadataCheckSamples.unconfirmed()));

            service.checkDueBooks();

            verify(upsert, never()).applyVerified(anyLong(), any(), anyInt());
            assertThat(deferredUntil())
                .isCloseTo(MetadataCheckSamples.after(MetadataCheckSamples.RETRY_AFTER_UNCONFIRMED),
                    MetadataCheckSamples.A_MINUTE);

            clearInvocations(upsert);
            when(client.check(any(), any())).thenReturn(FAILED);

            service.checkDueBooks();

            assertThat(deferredUntil())
                .isCloseTo(MetadataCheckSamples.after(MetadataCheckSamples.RETRY_AFTER_FAILURE),
                    MetadataCheckSamples.A_MINUTE);
        }

        private OffsetDateTime deferredUntil() {
            final ArgumentCaptor<OffsetDateTime> retryAt = ArgumentCaptor.captor();
            verify(upsert).deferMetadataCheck(eq(BOOK_ID), retryAt.capture(), eq(MAX_ATTEMPTS));
            return retryAt.getValue();
        }
    }

    @Nested
    @ExtendWith(OutputCaptureExtension.class)
    class Logging {

        @Test
        void shouldLogEachBatch(final CapturedOutput output) {
            checkConfirmedBook();

            assertThat(output.getOut())
                .contains("catalog.metadata-check batch books=1 turns=3 costUsd=0.25 durationMs=35210 deniedCalls=0");
        }

        @Test
        void shouldLogARunSummary(final CapturedOutput output) {
            givenBooks(booksNumbered(MetadataCheckSamples.BATCH_SIZE + 1));
            givenAnswers(Map.of(BOOK_ID, MetadataCheckSamples.confirmed(CORRECTED),
                OTHER_ID, MetadataCheckSamples.unconfirmed()));
            when(upsert.deferMetadataCheck(anyLong(), any(), anyInt())).thenReturn(true);

            service.checkDueBooks();

            assertThat(output.getOut())
                .contains("catalog.metadata-check done books=11 verified=1 deferred=10 gaveUp=0 turns=6 costUsd=0.50");
        }
    }

    private void givenAnswers(final Map<Long, CheckedBook> answers) {
        when(client.check(any(), any())).thenReturn(MetadataCheckSamples.outcome(answers));
    }

    private List<SourceGroup> checkedGroups() {
        final ArgumentCaptor<SourceGroup> groups = ArgumentCaptor.captor();
        service.checkDueBooks();
        verify(client, times(2)).check(any(), groups.capture());
        return groups.getAllValues();
    }

    private List<MetadataCheckRequest> checkedBatch() {
        givenAnswers(Map.of());
        final ArgumentCaptor<List<MetadataCheckRequest>> batch = ArgumentCaptor.captor();
        service.checkDueBooks();
        verify(client).check(batch.capture(), any());
        return batch.getValue();
    }

    private static Book book(final long bookId) {
        final Book book = Books.withId(bookId);
        book.setDedupKey("book-" + bookId);
        book.setTitle(TITLE);
        return book;
    }

    private void checkConfirmedBook() {
        givenBooks(List.of(book(BOOK_ID)));
        givenAnswers(Map.of(BOOK_ID, MetadataCheckSamples.confirmed(CORRECTED)));
        service.checkDueBooks();
    }
}

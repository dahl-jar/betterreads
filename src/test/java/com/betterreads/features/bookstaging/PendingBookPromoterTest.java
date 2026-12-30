package com.betterreads.features.bookstaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import com.betterreads.book.BookUpsertService;
import com.betterreads.bookmerge.SourceMerger;
import com.betterreads.booksource.BookFieldSource;
import com.betterreads.booksource.MergedBook;
import com.betterreads.booksource.SourceBook;
import com.betterreads.pendingbook.PendingBook;
import com.betterreads.pendingbook.PendingBookMapper;
import com.betterreads.pendingbook.PendingBookRepository;
import com.betterreads.pendingbook.PendingBookStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

class PendingBookPromoterTest {

    private static final String DEDUP_KEY = DuneBooks.ISBN;

    private static final String TITLE = DuneBooks.TITLE;

    private static final String PUBLISHER = "Chilton Books";

    private final PendingBookRepository pendingBooks = mock(PendingBookRepository.class);

    private final PendingBookPromoter promoter = new PendingBookPromoter(
        pendingBooks, mock(BookUpsertService.class), new RequiredFieldsCheck(),
        new PendingBookMapper(), mock(ApplicationEventPublisher.class));

    @Test
    @DisplayName("should record the missing fields of an incomplete book")
    void shouldRecordAttemptWhenBookIncomplete() {
        final PendingBook row = pendingRow(0);
        final MergedBook collected = collectedDune();

        promoter.promote(DEDUP_KEY, collected);

        assertStillPending(row, 1);
        assertThat(row).satisfies(attempted -> {
            assertThat(attempted.getPublisher()).isEqualTo(PUBLISHER);
            assertThat(attempted).extracting("missingFields")
                .isEqualTo("author\ncover\ndescription\nyear");
        });
    }

    @Test
    @DisplayName("should retire an incomplete book at the last attempt")
    void shouldRetireAtTheLastAttempt() {
        final MergedBook collected = collectedDune();
        final PendingBook lastAttempt = pendingRow(PendingBookPromoter.MAX_ATTEMPTS - 1);

        promoter.promote(DEDUP_KEY, collected);

        assertThat(lastAttempt.getStatus()).isEqualTo(PendingBookStatus.INCOMPLETE_FINAL);
    }

    @Test
    @DisplayName("should record the attempt when a promotion fails")
    void shouldRecordAttemptWhenPromotionFails() {
        final PendingBook row = pendingRow(PendingBookPromoter.MAX_ATTEMPTS - 2);

        promoter.recordFailedAttempt(DEDUP_KEY);

        assertStillPending(row, PendingBookPromoter.MAX_ATTEMPTS - 1);
    }

    private static void assertStillPending(final PendingBook row, final int expectedAttempts) {
        assertThat(row).satisfies(attempted -> {
            assertThat(attempted.getAttemptCount()).isEqualTo(expectedAttempts);
            assertThat(attempted).extracting("lastAttemptAt").isNotNull();
            assertThat(attempted.getStatus()).isEqualTo(PendingBookStatus.PENDING);
        });
    }

    private PendingBook pendingRow(final int attemptCount) {
        final PendingBook row = DuneBooks.pendingRow(DEDUP_KEY, TITLE);
        row.setStatus(PendingBookStatus.PENDING);
        row.setAttemptCount(attemptCount);
        when(pendingBooks.findByDedupKey(DEDUP_KEY)).thenReturn(Optional.of(row));
        return row;
    }

    private static MergedBook collectedDune() {
        final SourceBook collected = SourceBook.builder(BookFieldSource.GOOGLE_BOOKS)
            .isbn13(DEDUP_KEY)
            .title(TITLE)
            .publisher(PUBLISHER)
            .build();
        return new SourceMerger().merge(null, List.of(collected));
    }
}

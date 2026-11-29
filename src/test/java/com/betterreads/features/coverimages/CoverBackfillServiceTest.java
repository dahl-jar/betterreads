package com.betterreads.features.coverimages;

import static com.betterreads.features.coverimages.CoverImageFixtures.COVER_URL;
import static com.betterreads.features.coverimages.CoverImageFixtures.KEY;
import static com.betterreads.features.coverimages.CoverImageFixtures.book;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;

class CoverBackfillServiceTest {

    private static final String OBJECT_KEY = "covers/OL1W";

    private static final long BOOK_ID = 3L;

    private static final long OTHER_ID = 8L;

    private final BookCoverRepository books = mock(BookCoverRepository.class);

    private final CoverMirrorService coverMirror = mock(CoverMirrorService.class);

    private final CoverBackfillService service = new CoverBackfillService(books, coverMirror);

    @Test
    @DisplayName("should record the key of a mirrored cover and stamp an unmirrorable cover as checked")
    void shouldStampCoverCheckedWhenUnmirrorable() {
        when(books.findCoverSweepCandidates(any(OffsetDateTime.class), any(Pageable.class)))
            .thenReturn(List.of(book(BOOK_ID), book(OTHER_ID)));
        when(coverMirror.mirror(KEY, COVER_URL))
            .thenReturn(Optional.of(OBJECT_KEY))
            .thenReturn(Optional.empty());

        service.backfillSlice();

        verify(books).markCoverMirrored(eq(BOOK_ID), eq(OBJECT_KEY), any(OffsetDateTime.class));
        verify(books).markCoverChecked(eq(OTHER_ID), any(OffsetDateTime.class));
    }
}

package com.betterreads.features.coverimages;

import static com.betterreads.features.coverimages.CoverImageFixtures.COVER_URL;
import static com.betterreads.features.coverimages.CoverImageFixtures.KEY;
import static com.betterreads.features.coverimages.CoverImageFixtures.TITLE;
import static com.betterreads.features.coverimages.CoverImageFixtures.book;
import static com.betterreads.features.coverimages.CoverImageFixtures.BOOK_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.stream.Stream;

import com.betterreads.booksource.BookFieldSource;
import com.betterreads.booksource.SourceBook;
import com.betterreads.book.Book;
import com.betterreads.images.Image;
import com.betterreads.images.ImageStore;
import com.betterreads.pendingbook.PendingBook;
import com.betterreads.pendingbook.PendingBookRepository;
import com.betterreads.pendingbook.PendingBookStatus;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class CoverImageServiceTest {

    private static final String OBJECT_KEY = CoverMirrorService.objectKey(KEY, COVER_URL);

    private static final String JPEG_TYPE = "image/jpeg";

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8};

    private final BookCoverRepository books = mock(BookCoverRepository.class);

    private final PendingBookRepository pendingBooks = mock(PendingBookRepository.class);

    private final ImageStore imageStore = mock(ImageStore.class);

    private final CoverMirrorGate mirrorGate = mock(CoverMirrorGate.class);

    private final CoverBlockRepository blocks = mock(CoverBlockRepository.class);

    private final CoverImageService service =
        new CoverImageService(books, pendingBooks, blocks, imageStore, mirrorGate);

    static Stream<Arguments> missingCovers() {
        return Stream.of(
            arguments("promoted book", book(BOOK_ID), null),
            arguments("staging seed of a book not yet promoted", null, seed()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("missingCovers")
    @DisplayName("should mirror an un-stored cover from the promoted book or the staging seed, then serve it")
    void shouldMirrorCoverWhenNotStored(final String row, final @Nullable Book book, final @Nullable PendingBook seed) {
        when(books.findByDedupKey(KEY)).thenReturn(Optional.ofNullable(book));
        when(pendingBooks.findByDedupKey(KEY)).thenReturn(Optional.ofNullable(seed));
        stubMirrorOnMiss();

        final Optional<Image> cover = service.loadCover(KEY);

        assertThat(cover).as(row).isPresent();
        verify(mirrorGate).mirror(KEY, COVER_URL);
    }

    @Test
    void shouldNotServeTheStagingCoverOfABookWhoseCoverWasCleared() {
        final Book cleared = book(BOOK_ID);
        cleared.applyFrom(SourceBook.builder(BookFieldSource.OPEN_LIBRARY)
            .openLibraryWorkKey(KEY).title(TITLE).build());
        when(books.findByDedupKey(KEY)).thenReturn(Optional.of(cleared));
        when(pendingBooks.findByDedupKey(KEY)).thenReturn(Optional.of(seed()));
        stubMirrorOnMiss();

        final Optional<Image> cover = service.loadCover(KEY);

        assertThat(cover).isEmpty();
    }

    @Test
    void shouldNotServeABlockedCover() {
        when(books.findByDedupKey(KEY)).thenReturn(Optional.of(book(BOOK_ID)));
        when(blocks.isBlocked(COVER_URL)).thenReturn(true);
        stubMirrorOnMiss();

        final Optional<Image> cover = service.loadCover(KEY);

        assertThat(cover).isEmpty();
    }

    private static PendingBook seed() {
        final PendingBook seed = new PendingBook();
        seed.setDedupKey(KEY);
        seed.setCoverUrl(COVER_URL);
        seed.setStatus(PendingBookStatus.PENDING);
        return seed;
    }

    private void stubMirrorOnMiss() {
        when(imageStore.get(OBJECT_KEY))
            .thenReturn(Optional.empty())
            .thenReturn(Optional.of(new Image(JPEG, JPEG_TYPE)));
        when(mirrorGate.mirror(KEY, COVER_URL)).thenReturn(Optional.of(OBJECT_KEY));
    }
}

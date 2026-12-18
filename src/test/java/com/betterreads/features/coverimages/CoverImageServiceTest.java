package com.betterreads.features.coverimages;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.stream.Stream;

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

    private static final long BOOK_ID = 1L;

    private static final String KEY = "OL1W";

    private static final String COVER_URL = "https://covers.example.org/1.jpg";

    private static final String OBJECT_KEY = CoverImageService.objectKey(KEY, COVER_URL);

    private static final String JPEG_TYPE = "image/jpeg";

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8};

    private final BookCoverRepository books = mock(BookCoverRepository.class);

    private final PendingBookRepository pendingBooks = mock(PendingBookRepository.class);

    private final ImageStore imageStore = mock(ImageStore.class);

    private final CoverBlockRepository blocks = mock(CoverBlockRepository.class);

    private final CoverImageService service =
        new CoverImageService(books, pendingBooks, blocks, imageStore);

    static Stream<Arguments> storedCovers() {
        return Stream.of(
            arguments("promoted book", book(BOOK_ID), null),
            arguments("staging seed of a book not yet promoted", null, seed()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("storedCovers")
    @DisplayName("should serve a stored cover from the promoted book or the staging seed")
    void shouldServeStoredCover(final String row, final @Nullable Book book, final @Nullable PendingBook seed) {
        when(books.findByDedupKey(KEY)).thenReturn(Optional.ofNullable(book));
        when(pendingBooks.findByDedupKey(KEY)).thenReturn(Optional.ofNullable(seed));
        when(imageStore.get(OBJECT_KEY)).thenReturn(Optional.of(new Image(JPEG, JPEG_TYPE)));

        final Optional<Image> cover = service.loadCover(KEY);

        assertThat(cover).as(row).isPresent();
    }

    @Test
    void shouldReturnEmptyWhenCoverIsNotStored() {
        when(books.findByDedupKey(KEY)).thenReturn(Optional.of(book(BOOK_ID)));
        when(imageStore.get(OBJECT_KEY)).thenReturn(Optional.empty());

        final Optional<Image> cover = service.loadCover(KEY);

        assertThat(cover).isEmpty();
    }

    @Test
    void shouldNotServeTheStagingCoverOfABookWhoseCoverWasCleared() {
        final Book cleared = book(BOOK_ID);
        cleared.setCoverUrl(null);
        when(books.findByDedupKey(KEY)).thenReturn(Optional.of(cleared));
        when(pendingBooks.findByDedupKey(KEY)).thenReturn(Optional.of(seed()));
        when(imageStore.get(OBJECT_KEY)).thenReturn(Optional.of(new Image(JPEG, JPEG_TYPE)));

        final Optional<Image> cover = service.loadCover(KEY);

        assertThat(cover).isEmpty();
    }

    @Test
    void shouldNotServeABlockedCover() {
        when(books.findByDedupKey(KEY)).thenReturn(Optional.of(book(BOOK_ID)));
        when(blocks.isBlocked(COVER_URL)).thenReturn(true);
        when(imageStore.get(OBJECT_KEY)).thenReturn(Optional.of(new Image(JPEG, JPEG_TYPE)));

        final Optional<Image> cover = service.loadCover(KEY);

        assertThat(cover).isEmpty();
    }

    private static Book book(final long bookId) {
        final Book book = new Book();
        book.setBookId(bookId);
        book.setDedupKey(KEY);
        book.setCoverUrl(COVER_URL);
        return book;
    }

    private static PendingBook seed() {
        final PendingBook seed = new PendingBook();
        seed.setDedupKey(KEY);
        seed.setCoverUrl(COVER_URL);
        seed.setStatus(PendingBookStatus.PENDING);
        return seed;
    }
}

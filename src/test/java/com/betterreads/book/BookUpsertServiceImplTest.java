package com.betterreads.book;

import static com.betterreads.book.BookSeriesSamples.COSMERE;
import static com.betterreads.book.BookSeriesSamples.STORMLIGHT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import jakarta.persistence.EntityManager;

import com.betterreads.booksource.BookFieldSource;
import com.betterreads.booksource.MergedBook;
import com.betterreads.booksource.SeriesEntry;
import com.betterreads.booksource.SourceBook;
import com.betterreads.testsupport.Books;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mockito;
import org.springframework.context.ApplicationEventPublisher;

class BookUpsertServiceImplTest {

    private static final long BOOK_ID = 7L;

    private static final String WORK_KEY = "OL1W";

    private static final String TITLE = "Edgedancer";

    private final BookRepository books = Mockito.mock(BookRepository.class);

    private final BookUpsertServiceImpl service = new BookUpsertServiceImpl(
        books,
        Mockito.mock(AuthorResolver.class),
        Mockito.mock(SeriesChangeRecorder.class),
        Mockito.mock(MetadataChangeRecorder.class),
        Mockito.mock(EntityManager.class),
        Mockito.mock(ApplicationEventPublisher.class));

    @BeforeEach
    void setUp() {
        when(books.save(any(Book.class))).thenAnswer(call -> call.getArgument(0));
    }

    @ParameterizedTest(name = "Stored {0}, incoming {1} resolved from {2} leaves the series {3}")
    @CsvSource({
        "hc-1, hc-2, HARDCOVER, The Stormlight Archive",
        "hc-1, hc-1, OPEN_LIBRARY, The Stormlight Archive",
        "hc-1, hc-1, HARDCOVER, The Cosmere",
        ", hc-1, HARDCOVER, The Cosmere"})
    void shouldUseTheSeriesFromTheMatchingHardcoverBook(
        final @Nullable String storedId,
        final String incomingId,
        final BookFieldSource resolved,
        final String expectedSeries) {
        final Book stored = stored(storedId);
        final MergedBook merged = new MergedBook(source(BookFieldSource.HARDCOVER, incomingId),
            Map.of(), Set.of(), Set.of(resolved));

        service.upsertFromSource(merged);

        assertThat(stored.getSeries()).extracting(SeriesEntry::name).containsExactly(expectedSeries);
    }

    private Book stored(final @Nullable String hardcoverId) {
        final Book book = Books.withId(BOOK_ID);
        book.applyFrom(source(BookFieldSource.OPEN_LIBRARY, hardcoverId));
        book.applySeries(List.of(STORMLIGHT), true);
        when(books.findByOpenLibraryWorkKey(WORK_KEY)).thenReturn(Optional.of(book));
        return book;
    }

    private static SourceBook source(final BookFieldSource origin, final @Nullable String hardcoverId) {
        return SourceBook.builder(origin)
            .openLibraryWorkKey(WORK_KEY)
            .hardcoverId(hardcoverId)
            .title(TITLE)
            .series(List.of(COSMERE))
            .build();
    }
}

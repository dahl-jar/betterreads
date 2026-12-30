package com.betterreads.features.descriptionbackfill;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import com.betterreads.book.Book;
import com.betterreads.book.BookRepository;
import com.betterreads.book.ResolvedCredit;
import com.betterreads.booksource.CreditRole;
import com.betterreads.book.BookDetailCache;
import com.betterreads.bookdescription.DescriptionSelector;
import com.betterreads.booksource.BookFieldSource;
import com.betterreads.booksource.DescriptionLookup;
import com.betterreads.booksource.SourceBook;
import com.betterreads.testsupport.Books;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

class DescriptionBackfillServiceTest {

    private static final String WEAK = "A short stub description that barely clears the bar, no more.";

    private static final String STRONG =
        "A full encyclopedic description of the book, its setting, and the arc of its protagonist "
        + "across the novel, well above the quality bar the merge applies.";

    private static final long BOOK_ID = 7L;

    private static final long OTHER_BOOK_ID = 99L;

    private static final long DELETED_BOOK_ID = 4L;

    private static final String DEDUP_KEY = "OL1W";

    private static final String WORK_KEY = "OL77W";

    private static final String HARDCOVER_ID = "42";

    private static final String QID = "Q190192";

    private static final String ISBN = "9780000000001";

    private static final String TITLE = "A Book";

    private static final String AUTHOR = "Author";

    private static final int SLICE_SIZE = 50;

    private final BookDescriptionRepository books = mock(BookDescriptionRepository.class);

    private final BookRepository catalog = mock(BookRepository.class);

    private final DescriptionSelector selector = mock(DescriptionSelector.class);

    private final CacheManager cacheManager = mock(CacheManager.class);

    private final Cache bookDetails = mock(Cache.class);

    private final DescriptionBackfillService service =
        new DescriptionBackfillService(books, catalog, selector, cacheManager);

    @Test
    @DisplayName("should write a stronger description")
    void shouldWriteDescriptionWhenStronger() {
        stubThinSlice(List.of(bookWithSourceIds(BOOK_ID)));
        stubImprovement();

        service.backfillSlice();

        verify(books).updateDescription(eq(BOOK_ID), eq(STRONG), any(OffsetDateTime.class));
        verify(bookDetails).evict(DEDUP_KEY);
        verify(selector).bestDescription(new DescriptionLookup(QID, ISBN, TITLE, AUTHOR, WORK_KEY, HARDCOVER_ID), WEAK);
    }

    @Test
    @DisplayName("should stamp a book with no better description")
    void shouldStampABookWithNoBetterDescription() {
        stubThinSlice(List.of(bookWithId(BOOK_ID)));
        when(selector.bestDescription(any(DescriptionLookup.class), any())).thenReturn(Optional.empty());

        service.backfillSlice();

        verify(books).markDescriptionChecked(eq(BOOK_ID), any(OffsetDateTime.class));
        verify(books, never()).updateDescription(eq(BOOK_ID), any(), any());
    }

    @Test
    @DisplayName("should continue after a failed lookup")
    void shouldContinueAfterAFailedLookup() {
        stubThinSlice(List.of(bookWithId(BOOK_ID), bookWithId(OTHER_BOOK_ID)));
        when(selector.bestDescription(any(DescriptionLookup.class), any()))
            .thenThrow(new DataAccessResourceFailureException("boom")).thenReturn(Optional.of(STRONG));

        service.backfillSlice();

        verify(books).updateDescription(eq(OTHER_BOOK_ID), eq(STRONG), any(OffsetDateTime.class));
    }

    @Test
    @DisplayName("should walk every page in the full sweep until an empty page ends it")
    void shouldWalkAllPagesWhenFullSweep() {
        final Book first = bookWithId(1L);
        final Book second = bookWithId(2L);
        stubKeyedPage(0, List.of(DELETED_BOOK_ID), List.of());
        stubKeyedPage(1, List.of(1L), List.of(first));
        stubKeyedPage(2, List.of(2L), List.of(second));
        stubImprovement();

        service.fullSweep();

        verify(books).updateDescription(eq(1L), eq(STRONG), any(OffsetDateTime.class));
        verify(books).updateDescription(eq(2L), eq(STRONG), any(OffsetDateTime.class));
    }

    private void stubThinSlice(final List<Book> slice) {
        final List<Long> ids = Books.idsOf(slice);
        when(books.findIdsWithThinDescription(anyInt(), any(Pageable.class))).thenReturn(ids);
        when(catalog.findByBookIdIn(ids)).thenReturn(slice);
    }

    private void stubKeyedPage(final int page, final List<Long> ids, final List<Book> rows) {
        when(books.findIdsKeyed(PageRequest.of(page, SLICE_SIZE))).thenReturn(ids);
        when(catalog.findByBookIdIn(ids)).thenReturn(rows);
    }

    private void stubImprovement() {
        when(selector.bestDescription(any(DescriptionLookup.class), any())).thenReturn(Optional.of(STRONG));
        when(cacheManager.getCache(BookDetailCache.NAME)).thenReturn(bookDetails);
    }

    private static Book bookWithSourceIds(final long bookId) {
        final Book book = bookWithId(bookId);
        final SourceBook.Builder source = SourceBook.builder(BookFieldSource.WIKIDATA);
        source.title(TITLE);
        source.description(WEAK);
        source.isbn13(ISBN);
        source.wikidataQid(QID);
        source.openLibraryWorkKey(WORK_KEY);
        source.hardcoverId(HARDCOVER_ID);
        book.applyFrom(source.build());
        book.replaceCredits(List.of(new ResolvedCredit(Books.author(AUTHOR), CreditRole.AUTHOR)));
        return book;
    }

    private static Book bookWithId(final long bookId) {
        final Book book = Books.withId(bookId);
        final SourceBook source = SourceBook.builder(BookFieldSource.WIKIDATA)
            .googleBooksVolumeId(DEDUP_KEY).title(TITLE).description(WEAK).build();
        book.applyFrom(source);
        book.applyFrom(source.toBuilder().isbn13(ISBN).build());
        return book;
    }
}

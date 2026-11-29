package com.betterreads.features.bookstaging;

import com.betterreads.booksource.BookFieldSource;
import com.betterreads.booksource.SourceAuthor;
import com.betterreads.booksource.SourceBook;
import com.betterreads.booksource.SourceBooks;
import com.betterreads.pendingbook.PendingBook;
import com.betterreads.testsupport.Books;

import java.util.List;

final class DuneBooks {

    static final String ISBN = Books.DUNE_ISBN;

    static final String TITLE = Books.DUNE_TITLE;

    static final String AUTHOR = Books.DUNE_AUTHOR;

    static final String GENRE = "science fiction";

    static final String SEQUEL_ISBN = "9780441172696";

    static final String SEQUEL_TITLE = "Dune Messiah";

    private DuneBooks() {
    }

    static PendingBook pendingRow(final String dedupKey, final String title) {
        final PendingBook row = new PendingBook();
        row.setDedupKey(dedupKey);
        row.setIsbn13(dedupKey);
        row.setTitle(title);
        return row;
    }

    static SourceBook openLibraryDune() {
        return SourceBook.builder(BookFieldSource.OPEN_LIBRARY)
            .isbn13(ISBN)
            .title(TITLE)
            .authors(SourceAuthor.ofNames(List.of(AUTHOR)))
            .build();
    }

    static SourceBook completeDune() {
        return duneBy(AUTHOR);
    }

    static SourceBook duneBy(final String... authorNames) {
        return SourceBooks.dune().toBuilder()
            .authors(SourceAuthor.ofNames(List.of(authorNames)))
            .rawSubjects(List.of(GENRE))
            .build();
    }
}

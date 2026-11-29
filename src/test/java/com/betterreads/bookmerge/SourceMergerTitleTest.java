package com.betterreads.bookmerge;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.Stream;

import com.betterreads.booksource.BookFieldSource;
import com.betterreads.booksource.CreditRole;
import com.betterreads.booksource.MergedBook;
import com.betterreads.booksource.SourceAuthor;
import com.betterreads.booksource.SourceBook;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class SourceMergerTitleTest {

    private static final String ALL_CAPS_KING = "RETURN OF THE KING";

    private static final String CLEAN_KING = "Return of the King";

    private static final String EDITION_TAG = " (Deluxe Edition)";

    private static final String AUTHOR_NAME = "Author Name";

    private static final String HOBBIT = "The Hobbit";

    private static final String AUTHOR_BYLINE = "The Hobbit by Author Name";

    private static final String FRENCH_ALL_CAPS = "LES MISÉRABLES";

    private static final String LANGUAGE_ENGLISH = "en";

    private static final List<SourceAuthor> AUTHOR_CREDIT = List.of(SourceAuthor.ofName(AUTHOR_NAME));

    private final SourceMerger merger = new SourceMerger();

    private static SourceBook.Builder titled(final BookFieldSource source, final String title) {
        return SourceBook.builder(source).title(title);
    }

    private static SourceBook.Builder google(final String title) {
        return titled(BookFieldSource.GOOGLE_BOOKS, title);
    }

    private static SourceBook openLibrary(final String title) {
        return titled(BookFieldSource.OPEN_LIBRARY, title).build();
    }

    static Stream<Arguments> titleChoices() {
        final List<SourceAuthor> illustrator = List.of(SourceAuthor.withRole(AUTHOR_NAME, CreditRole.ILLUSTRATOR));
        final SourceBook hardcoverHobbit = titled(BookFieldSource.HARDCOVER, HOBBIT).authors(AUTHOR_CREDIT).build();
        return Stream.of(
            Arguments.of("all-caps top source",
                List.of(google(ALL_CAPS_KING).build(), openLibrary(CLEAN_KING)), CLEAN_KING),
            Arguments.of("every source all-caps",
                List.of(google(ALL_CAPS_KING).language(LANGUAGE_ENGLISH).build(), openLibrary(ALL_CAPS_KING)),
                CLEAN_KING),
            Arguments.of("all-caps French title",
                List.of(google(FRENCH_ALL_CAPS).language("fr").build()), FRENCH_ALL_CAPS),
            Arguments.of("case fixed after the edition tag is removed",
                List.of(google(ALL_CAPS_KING + EDITION_TAG).language(LANGUAGE_ENGLISH).build()), CLEAN_KING),
            Arguments.of("all-caps title behind an edition tag",
                List.of(google(ALL_CAPS_KING + EDITION_TAG).build(), openLibrary(CLEAN_KING)), CLEAN_KING),
            Arguments.of("own author byline",
                List.of(google(AUTHOR_BYLINE).authors(AUTHOR_CREDIT).build(), openLibrary(HOBBIT)), HOBBIT),
            Arguments.of("byline matched against the credits of another source",
                List.of(google(AUTHOR_BYLINE).build(), hardcoverHobbit), HOBBIT),
            Arguments.of("illustrator credit is no byline",
                List.of(google(AUTHOR_BYLINE).authors(illustrator).build(), openLibrary(HOBBIT)), AUTHOR_BYLINE),
            Arguments.of("own author byline with no other title",
                List.of(google(AUTHOR_BYLINE).authors(AUTHOR_CREDIT).build()), AUTHOR_BYLINE),
            Arguments.of("byline behind an edition tag",
                List.of(google(AUTHOR_BYLINE + EDITION_TAG).authors(AUTHOR_CREDIT).build(), openLibrary(HOBBIT)),
                HOBBIT));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("titleChoices")
    void shouldPreferCleanTitleOverAllCapsTopSource(
        final String name, final List<SourceBook> sources, final String expected) {
        final MergedBook merged = merger.merge(null, sources);

        assertThat(merged.book().title()).isEqualTo(expected);
    }
}

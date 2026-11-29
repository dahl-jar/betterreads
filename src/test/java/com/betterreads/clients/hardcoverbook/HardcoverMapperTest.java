package com.betterreads.clients.hardcoverbook;

import com.betterreads.booksource.CreditRole;
import com.betterreads.booksource.SourceAuthor;
import com.betterreads.booksource.SourceBook;
import com.betterreads.clients.hardcover.BookSearchJson;
import com.betterreads.clients.hardcover.HardcoverBookNode;
import com.betterreads.clients.hardcover.HardcoverBookNodeMapper;
import com.betterreads.clients.hardcover.HardcoverCategories;
import com.betterreads.clients.hardcover.HardcoverCredits;
import com.betterreads.clients.hardcover.SearchHitFields;
import static com.betterreads.clients.hardcover.BookByIdJson.bookById;
import static com.betterreads.clients.hardcover.BookSearchJson.bookSearch;
import static com.betterreads.clients.hardcover.SearchHitFields.compilation;
import static com.betterreads.clients.hardcover.SearchHitFields.featuredSeries;
import static com.betterreads.clients.hardcover.SearchHitFields.noGenres;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class HardcoverMapperTest {

    private static final String SNYDER = "Scott Snyder";

    private static final String BOOK_EDITOR = "Book Editor";

    private static final String CAPULLO = "Greg Capullo";

    private static final String SIMONETTI = "Marc Simonetti";

    private static final String ROTHFUSS = "Patrick Rothfuss";

    private static final String COMPANIONS = "The Dark Tower Companions";

    private final HardcoverMapper mapper = new HardcoverMapper();

    private SourceBook map(final HardcoverDocument document) {
        return Objects.requireNonNull(mapper.toSourceBook(document));
    }

    private SourceBook map(final HardcoverBookNode node) {
        return HardcoverBookNodeMapper.toSourceBookWithSeries(node).orElseThrow();
    }

    @Nested
    @DisplayName("series position")
    class SeriesPosition {

        @ParameterizedTest(name = "position {0} is kept as {1}")
        @CsvSource({
            "2.0, 2.0", "2.5, 2.5", "0.5, 0.5", "1.756, 1.76", "9999.99, 9999.99", "0.0, ", "0.004, ", "10000, "
        })
        void shouldKeepAPositionBetweenZeroAndTenThousand(final double position, final Double kept) {
            final HardcoverDocument document = bookSearch().with(featuredSeries(COMPANIONS, position)).document();

            final SourceBook book = map(document);

            assertThat(book.seriesPosition()).isEqualTo(kept);
        }
    }

    @Nested
    @DisplayName("book from a search document")
    class FromSearchDocument {

        @Test
        void shouldCarryTheDocumentFieldsOntoTheBook() {
            final HardcoverDocument document =
                bookSearch().with(featuredSeries(BookSearchJson.LORD_OF_THE_RINGS)).document();

            final SourceBook book = map(document);

            assertThat(book)
                .extracting(SourceBook::hardcoverId, SourceBook::isbn13, SourceBook::publicationYear,
                    SourceBook::description, SourceBook::pageCount, SourceBook::averageRating,
                    SourceBook::ratingCount, SourceBook::coverUrl)
                .containsExactly(BookSearchJson.HOBBIT_ID, BookSearchJson.HOBBIT_ISBN, BookSearchJson.HOBBIT_YEAR,
                    BookSearchJson.HOBBIT_DESCRIPTION, BookSearchJson.HOBBIT_PAGES, BookSearchJson.HOBBIT_RATING,
                    BookSearchJson.HOBBIT_RATING_COUNT, BookSearchJson.HOBBIT_COVER);
            assertThat(book.rawSubjects()).contains("fantasy", "fiction");
            assertThat(book.seriesName()).isEqualTo(BookSearchJson.LORD_OF_THE_RINGS);
            assertThat(book.seriesPosition()).isEqualTo(1);

            final String isbn13 = "9780792748663";
            final String badCheckDigit = "9780792748662";
            final HardcoverDocument mixedIsbns =
                bookSearch().withIsbns("0792748662", badCheckDigit, isbn13, "8385432167").document();

            assertThat(map(mixedIsbns).isbn13()).isEqualTo(isbn13);
        }

        @Test
        void shouldLeaveSubjectsUnsetWhenTheDocumentHasNoGenres() {
            final HardcoverDocument document = bookSearch().with(noGenres()).document();

            final SourceBook book = map(document);

            assertThat(book.rawSubjects()).isNull();
        }
    }

    @Nested
    @DisplayName("compilation from a search document")
    class CompilationFromSearchDocument {

        @ParameterizedTest(name = "category {0}")
        @NullSource
        @ValueSource(ints = HardcoverCategories.PROSE)
        void shouldDropTheSeriesOfAProseCompilation(final @Nullable Integer category) {
            final HardcoverDocument document = compiled(category);

            final SourceBook book = map(document);

            assertThat(book)
                .extracting(SourceBook::seriesName, SourceBook::seriesPosition, SourceBook::series)
                .containsExactly(null, null, List.of());

            assertThat(map(compiled(HardcoverCategories.PROSE)).proseCompilation()).isTrue();

            final SourceBook graphicNovel = map(compiled(HardcoverCategories.GRAPHIC_NOVEL));

            assertThat(graphicNovel.seriesName()).isEqualTo(BookSearchJson.LORD_OF_THE_RINGS);
            assertThat(graphicNovel.proseCompilation()).isFalse();

            final HardcoverDocument unflagged = bookSearch().with(featuredSeries(BookSearchJson.LORD_OF_THE_RINGS))
                .with(SearchHitFields.noCompilationFlag()).document();

            assertThat(map(unflagged).seriesName()).isEqualTo(BookSearchJson.LORD_OF_THE_RINGS);
        }

        private HardcoverDocument compiled(final @Nullable Integer category) {
            return bookSearch().with(featuredSeries(BookSearchJson.LORD_OF_THE_RINGS))
                .with(compilation(category)).document();
        }
    }

    @Nested
    @DisplayName("authors from a search document")
    class AuthorsFromSearchDocument {

        @Test
        void shouldKeepEditorAlongsideAuthorInOrder() {
            final HardcoverDocument document = bookSearch().withoutCredits()
                .withCredit("Editor", BOOK_EDITOR).withCredit(HardcoverCredits.AUTHOR, SNYDER).document();

            final SourceBook book = map(document);

            assertThat(book.authorNames()).containsExactly(BOOK_EDITOR, SNYDER);

            final HardcoverDocument illustrated =
                bookSearch().withoutCredits().withCredit(HardcoverCredits.ILLUSTRATOR, CAPULLO).document();

            assertThat(map(illustrated).authors())
                .containsExactly(SourceAuthor.withRole(CAPULLO, CreditRole.ILLUSTRATOR));

            final HardcoverDocument reordered = bookSearch().withoutCredits()
                .withCredit("Cover Artist", SIMONETTI).withCredit(HardcoverCredits.AUTHOR, ROTHFUSS).document();

            assertThat(map(reordered).authors())
                .extracting(SourceAuthor::name)
                .containsExactly(SIMONETTI, ROTHFUSS);

            assertThat(map(bookSearch().withoutCredits().document()).authorNames())
                .containsExactly(BookSearchJson.TOLKIEN, BookSearchJson.ALAN_LEE);

            final String uncredited = "Uncredited";
            final HardcoverBookNode node = bookById().withCredit(null, uncredited).node();

            assertThat(map(node).authorNames()).containsExactly(SNYDER, uncredited);
        }
    }
}

package com.betterreads.clients.loc;

import com.betterreads.booksource.BookFieldSource;
import com.betterreads.booksource.CreditRole;
import com.betterreads.booksource.SourceAuthor;
import com.betterreads.booksource.SourceBook;
import static com.betterreads.clients.loc.LocRecords.sruResponse;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LocMapperTest {

    private static final int MARC_YEAR = 2019;

    private static final String AUTHOR_ROLE = "author";

    private static final String LETTERER = "letterer";

    private static final String ILLUSTRATOR_ROLE = "illustrator";

    private static final String IMPRINT = "Bantam spectra";

    private final LocMapper mapper = new LocMapper();

    private SourceBook map(final LocRecords record) {
        return mapper.toSourceBook(record.xml()).orElseThrow();
    }

    @Nested
    @DisplayName("toSourceBook")
    class ToSourceBook {

        @Test
        void shouldReadTheLccn() {
            final SourceBook book = map(sruResponse());

            assertThat(book)
                .extracting(SourceBook::source, SourceBook::locLccn, SourceBook::publicationYear,
                    SourceBook::language, SourceBook::seriesName, SourceBook::seriesPosition, SourceBook::title)
                .containsExactly(BookFieldSource.LOC, LocRecords.DUNE_LCCN, MARC_YEAR, "eng", "Dune chronicles",
                    1.0, "Dune");
            assertThat(book.description()).startsWith("Follows the adventures of Paul Atreides");
            assertThat(book.rawSubjects()).containsExactlyInAnyOrder("science fiction", "fiction");
            assertThat(map(sruResponse().withNonSort("The ").withTitle("eye of the world")).title())
                .isEqualTo("The eye of the world");
            assertThat(map(sruResponse().withNonSort("L'").withTitle("étranger")).title())
                .isEqualTo("L'étranger");
        }

        @ParameterizedTest(name = "{1}")
        @CsvSource(delimiter = '|', value = {
            "059309932X   | 9780593099322         | 9780593099322",
            "0312850093 : | 9780312850098 (v. 1)  | 9780312850098"
        })
        void shouldPickTheIsbn13AmongTheIsbns(final String isbn10, final String isbn13, final String expected) {
            final SourceBook book = map(sruResponse().withIsbns(isbn10, isbn13));

            assertThat(book.isbn13()).isEqualTo(expected);
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource(delimiter = '|', value = {
            "xxxix, 272 pages, 36 pages of plates : illustrations ; 23 cm. | 272",
            "xiv, 670 p., [3] p. of plates : maps ; 24 cm.                 | 670",
            "1 v. (unpaged) : col. ill. ; 26 cm.                           |",
            "v. 1-3 : 658 pages                                            |"
        })
        void shouldReadTheLeadingPageCount(final String extent, final Integer pageCount) {
            final SourceBook book = map(sruResponse().withExtent(extent));

            assertThat(book.pageCount()).isEqualTo(pageCount);
        }

        @Test
        void shouldPreferTheNumberedSeriesOverAnImprint() {
            final String series = "Song of ice and fire";

            final SourceBook book = map(sruResponse().withoutSeries()
                .withSeries(IMPRINT, null).withSeries(series, "bk. 2"));

            assertThat(book.seriesName()).isEqualTo(series);
            assertThat(book.seriesPosition()).isEqualTo(2);
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource(delimiter = '|', value = {
            "Herbert, Frank,                        | Frank Herbert",
            "Tolkien, J. R. R. (John Ronald Reuel), | J. R. R. Tolkien",
            "Jordan, Robert.                        | Robert Jordan",
            "Martin, George R. R.                   | George R. R. Martin",
            "Homer                                  | Homer"
        })
        void shouldShowThePrimaryAuthorWithTheGivenNameFirst(final String namePart, final String author) {
            final SourceBook book = map(sruResponse().withPrimaryNamePart(namePart));

            assertThat(book.authorNames()).containsExactly(author);
        }

        @Test
        void shouldListCoAuthorsAfterThePrimaryAuthor() {
            final String author = AUTHOR_ROLE;

            final SourceBook book = map(sruResponse().withoutNames()
                .withContributor("Jenkins, Christine,", author)
                .withPrimaryContributor("Cart, Michael,", author)
                .withContributor("Editor, Book,", "editor"));

            assertThat(book.authors())
                .extracting(SourceAuthor::name)
                .containsExactly("Michael Cart", "Christine Jenkins", "Book Editor");

            final SourceBook comic = map(sruResponse().withoutNames()
                .withContributor("Staples, Fiona,", "artist")
                .withContributor("Fonografiks,", LETTERER)
                .withPrimaryContributor("Vaughan, Brian K.,", AUTHOR_ROLE));

            assertThat(comic.authors()).containsExactly(
                SourceAuthor.withRole("Brian K. Vaughan", CreditRole.AUTHOR),
                SourceAuthor.withRole("Fiona Staples", CreditRole.ILLUSTRATOR),
                SourceAuthor.withRole("Fonografiks", CreditRole.ILLUSTRATOR));

            final SourceBook severalRoles = map(sruResponse().withoutNames()
                .withContributorRoles("Smith, Jeff,", List.of(ILLUSTRATOR_ROLE, AUTHOR_ROLE)));

            assertThat(severalRoles.authors()).containsExactly(SourceAuthor.withRole("Jeff Smith", CreditRole.AUTHOR));

            final SourceBook screenplay = map(sruResponse().withoutNames()
                .withPrimaryContributor("David, Peter (Peter Allen),", "screenwriter")
                .withContributor("Lee, Jae,", ILLUSTRATOR_ROLE)
                .withContributor("Eliopoulos, Chris,", LETTERER)
                .withContributor("King, Stephen,", null));

            assertThat(screenplay.authorNames()).containsExactly("Peter David");
        }

        @Test
        void shouldNotTakeTheSeriesTitleWhenTheRecordHasNone() {
            final SourceBook book = map(sruResponse().withoutTitle());

            assertThat(book.title()).isNull();
        }
    }
}

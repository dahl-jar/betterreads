package com.betterreads.clients.hardcoverbook;

import com.betterreads.booksource.BookFieldSource;
import com.betterreads.booksource.SeriesEntry;
import com.betterreads.booksource.SourceBook;
import com.betterreads.clients.hardcover.BookByIdJson;
import com.betterreads.clients.hardcover.BookSearchJson;
import com.betterreads.clients.hardcover.SearchHitFields;
import com.betterreads.clients.hardcover.HardcoverProperties;
import com.betterreads.clients.hardcover.HardcoverWebClientConfig;
import com.betterreads.clients.hardcover.HardcoverWireMock;
import static com.betterreads.clients.hardcover.BookByIdJson.bookById;
import static com.betterreads.clients.hardcover.BookSearchJson.HOBBIT_RATING_COUNT;
import static com.betterreads.clients.hardcover.BookSearchJson.STUB_TITLE;
import static com.betterreads.clients.hardcover.BookSearchJson.TOLKIEN;
import static com.betterreads.clients.hardcover.BookSearchJson.bookSearch;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(
    classes = {
        HardcoverWebClientConfig.class,
        HardcoverClientImpl.class,
        HardcoverMapper.class
    },
    properties = "spring.main.web-application-type=none"
)
@EnableConfigurationProperties(HardcoverProperties.class)
class HardcoverClientWireMockTest extends HardcoverWireMock {

    private static final String ABSOLUTE_BATMAN_ID = "2235304";

    private static final String ABSOLUTE_BATMAN_ISBN = "9781799507505";

    private static final String COLLECTED_SERIES = "Absolute Batman (2024)";

    private static final String SEARCH_OPERATION = "Search";

    private static final String BY_ID_OPERATION = "BookById";

    @Autowired
    private HardcoverClientImpl client;

    @Nested
    @DisplayName("hit selection")
    class HitSelection {

        @Test
        @DisplayName("should pick the highest-read hit over the one-rating stub at rank 0")
        void shouldPickHighestReadHitWhenRankZeroHasOneRating() {
            stubGraphQl(bookSearch());

            final Optional<SourceBook> result = client.fetchByTitleAuthor(STUB_TITLE, TOLKIEN);

            assertThat(result)
                .get()
                .satisfies(book -> {
                    assertThat(book.source()).isEqualTo(BookFieldSource.HARDCOVER);
                    assertThat(book.ratingCount())
                        .as("should skip the one-rating stub at rank 0")
                        .isEqualTo(HOBBIT_RATING_COUNT);
                });

            stubGraphQl(bookSearch().with(SearchHitFields.readCount(0)));

            assertThat(client.fetchByIsbn(ABSOLUTE_BATMAN_ISBN)).get()
                .extracting(SourceBook::ratingCount).isEqualTo(1);

            stubGraphQl(bookSearch().with(SearchHitFields.noReadCount()));

            assertThat(client.fetchByIsbn(ABSOLUTE_BATMAN_ISBN)).get()
                .extracting(SourceBook::ratingCount).isEqualTo(HOBBIT_RATING_COUNT);
        }

        @Test
        @DisplayName("should reject a picked hit whose title does not match the query as drift")
        void shouldRejectHitWhenTitleDriftsFromQuery() {
            stubGraphQl(bookSearch().withTitle("A Completely Different Book"));

            final Optional<SourceBook> book = client.fetchByTitleAuthor(STUB_TITLE, TOLKIEN);

            assertThat(book)
                .as("should reject a hit whose title drifted from the query")
                .isEmpty();

            stubGraphQl(bookSearch().withAuthors("Some Other Author"));

            assertThat(client.fetchByTitleAuthor(STUB_TITLE, TOLKIEN))
                .as("should reject a shared title under another author")
                .isEmpty();

            stubGraphQl(bookSearch().with(SearchHitFields.noAuthorNames()));

            assertThat(client.fetchByTitleAuthor(STUB_TITLE, TOLKIEN)).isEmpty();
        }
    }

    @Nested
    class SeriesFromOtherMemberships {

        @Test
        void shouldTakeTheCollectedSeriesWhenTheFeaturedOneIsAnIssueRun() {
            stub(issueRunSearch(), bookById());

            final Optional<SourceBook> book = client.fetchByIsbn(ABSOLUTE_BATMAN_ISBN);

            assertThat(book).get().satisfies(value -> {
                assertThat(value.seriesName()).isEqualTo(COLLECTED_SERIES);
                assertThat(value.seriesPosition()).isEqualTo(2);
                assertThat(value.series()).containsExactly(new SeriesEntry(COLLECTED_SERIES, 2));
            });

            stub(issueRunSearch(), bookById().withOnlyFeaturedSeries());

            assertThat(client.fetchByIsbn(ABSOLUTE_BATMAN_ISBN)).get().satisfies(value -> {
                assertThat(value.seriesName()).isNull();
                assertThat(value.series()).isEmpty();
            });
        }

        private void stub(final BookSearchJson search, final BookByIdJson byId) {
            stubGraphQl(SEARCH_OPERATION, search);
            stubGraphQl(BY_ID_OPERATION, byId);
        }

        private static BookSearchJson issueRunSearch() {
            return bookSearch().withId(ABSOLUTE_BATMAN_ID).withTitle("Absolute Batman, Vol. 2: Abomination")
                .with(SearchHitFields.featuredSeries("Absolute Batman (2024) (Single Issues)"));
        }
    }

    @Nested
    @DisplayName("fetch by id")
    class FetchById {

        @Test
        @DisplayName("should resolve the book record with its description and featured series from a Hardcover id")
        void shouldReturnBookWhenLookedUpById() {
            stubGraphQl("featured_book_series {", bookById());

            final Optional<SourceBook> result = client.fetchByHardcoverId(ABSOLUTE_BATMAN_ID);

            assertThat(result)
                .get()
                .satisfies(book -> {
                    assertThat(book.hardcoverId()).isEqualTo(ABSOLUTE_BATMAN_ID);
                    assertThat(book.description())
                        .isEqualTo("Batman faces the Abomination in the ruins of Gotham.");
                    assertThat(book.seriesName()).isEqualTo(COLLECTED_SERIES);
                });
        }
    }
}

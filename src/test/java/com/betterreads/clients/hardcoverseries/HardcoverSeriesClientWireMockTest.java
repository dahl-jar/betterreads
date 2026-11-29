package com.betterreads.clients.hardcoverseries;

import com.betterreads.booksource.SourceSeries;
import com.betterreads.clients.hardcover.HardcoverProperties;
import com.betterreads.clients.hardcover.HardcoverWebClientConfig;
import com.betterreads.clients.hardcover.HardcoverWireMock;
import com.betterreads.clients.hardcover.SeriesBookJson;
import com.betterreads.clients.hardcover.SeriesBooksJson;
import com.betterreads.clients.hardcover.SeriesSearchJson;
import static com.betterreads.clients.hardcover.SeriesBooksJson.seriesBooks;
import static com.betterreads.clients.hardcover.SeriesSearchJson.seriesSearch;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(
    classes = {
        HardcoverWebClientConfig.class,
        HardcoverSeriesClientImpl.class,
        HardcoverSeriesMapper.class
    },
    properties = "spring.main.web-application-type=none"
)
@EnableConfigurationProperties(HardcoverProperties.class)
class HardcoverSeriesClientWireMockTest extends HardcoverWireMock {

    private static final int DEFAULT_DECODE_BUFFER_BYTES = 256 * 1024;

    private static final int LARGE_SERIES_VOLUME_COUNT = 400;

    private static final int VOLUME_PADDING_WORDS = 80;

    private static final String SEARCH_MARKER = "query_type: \\\"Series\\\"";

    private static final String BOOKS_MARKER = "book_series";

    private static final String QUERY = "the wheel of time";

    private static final double FIRST_POSITION = 1;

    private static final double SECOND_POSITION = 2;

    private static final double THIRD_POSITION = 3;

    private static final double PREQUEL_POSITION = 0;

    private static final double NEGATIVE_POSITION = -1;

    private static final String NEGATIVE_TITLE = "The World of Robert Jordan's The Wheel of Time";

    private static final String NOVELLA_PLOT = "The age of legends before the breaking.";

    private static final String GREAT_HUNT = "The Great Hunt";

    private static final String GREAT_HUNT_PLOT = "Rand rides after the Horn of Valere.";

    private static final long GREAT_HUNT_ID = 41L;

    private static final int GREAT_HUNT_READERS = 7_000;

    private static final int COPY_READERS = 99_000;

    private static final int ISSUE_READERS = 900;

    private static final String SERIES_NAME = "The Wheel of Time";

    private static final String PARODY_NAME = "Wheel of Time Parody";

    private static final String GRAPHIC_NOVEL_QUERY = "the sandman";

    private static final String PARODY_QUERY = "wheel of time";

    private static final String UNRELATED_NAME = "Truth Matters";

    @Autowired
    private HardcoverSeriesClientImpl client;

    private void stubSearchAndBooks() {
        stub(seriesSearch(), seriesBooks());
    }

    private static SeriesSearchJson unrelatedSearch() {
        return seriesSearch().withSeries(UNRELATED_NAME, "Phil Johnson");
    }

    private void stub(final SeriesSearchJson search, final SeriesBooksJson books) {
        stubGraphQl(SEARCH_MARKER, search);
        stubGraphQl(BOOKS_MARKER, books);
    }

    private static List<Tuple> volumes(final Optional<SourceSeries> series) {
        return series.orElseThrow().volumes().stream()
            .map(volume -> tuple(volume.position(), volume.book().title()))
            .toList();
    }

    private static List<String> titles(final Optional<SourceSeries> series) {
        return series.orElseThrow().volumes().stream().map(volume -> volume.book().title()).toList();
    }

    @Nested
    @DisplayName("candidate selection")
    class CandidateSelection {

        @Test
        @DisplayName("should pick the series with the most readers over search rank 0")
        void shouldPickSeriesWithMostReadersWhenRankZeroDiffers() {
            stubSearchAndBooks();

            final Optional<SourceSeries> series = client.fetchSeries(QUERY);

            assertThat(series).get().satisfies(value -> {
                assertThat(value.name()).isEqualTo(SERIES_NAME);
                assertThat(value.author()).isEqualTo("Robert Jordan");
            });

            stub(seriesSearch().withPrimaryBooksCount(1), seriesBooks());

            assertThat(client.fetchSeries(PARODY_QUERY)).get().extracting(SourceSeries::name).isEqualTo(PARODY_NAME);

            stub(seriesSearch().withoutPrimaryBooksCount(), seriesBooks());

            assertThat(client.fetchSeries(QUERY)).get().extracting(SourceSeries::name).isEqualTo(SERIES_NAME);

            stub(unrelatedSearch(), seriesBooks());

            assertThat(client.fetchSeries(QUERY)).isEmpty();
            assertThat(client.fetchSeries(PARODY_NAME)).get().extracting(SourceSeries::name).isEqualTo(PARODY_NAME);

            stubSearchAndBooks();

            assertThat(client.fetchSeries("the wheel of time robert jordan"))
                .get().extracting(SourceSeries::name).isEqualTo(SERIES_NAME);
        }
    }

    @Nested
    @DisplayName("volume collapse")
    class VolumeCollapse {

        @ParameterizedTest
        @CsvSource({"0.5, Origins", "1.5, The Strike at Shayol Ghul"})
        void shouldKeepAFractionalVolume(final double position, final String novella) {
            stub(seriesSearch(), seriesBooks().withoutVolumes()
                .withVolume(THIRD_POSITION, GREAT_HUNT, GREAT_HUNT_PLOT)
                .withVolume(position, novella, NOVELLA_PLOT));

            final Optional<SourceSeries> series = client.fetchSeries(QUERY);

            assertThat(volumes(series))
                .containsExactly(tuple(position, novella), tuple(THIRD_POSITION, GREAT_HUNT));

            stub(seriesSearch(), seriesBooks().withoutVolumes()
                .withVolume(THIRD_POSITION, GREAT_HUNT, GREAT_HUNT_PLOT)
                .withVolume(NEGATIVE_POSITION, NEGATIVE_TITLE, NOVELLA_PLOT));

            assertThat(titles(client.fetchSeries(QUERY))).containsExactly(GREAT_HUNT);
        }

        @Test
        void shouldKeepTheEnglishSingleBookAtEachPosition() {
            stubGraphQl(SEARCH_MARKER, seriesSearch());
            stubGraphQl("isbn_13", seriesBooks());

            final Optional<SourceSeries> series = client.fetchSeries(QUERY);

            assertThat(volumes(series))
                .contains(
                    tuple(FIRST_POSITION, "The Eye of the World"),
                    tuple(SECOND_POSITION, GREAT_HUNT),
                    tuple(PREQUEL_POSITION, "New Spring"));
            assertThat(titles(series)).doesNotContain("A Crown of Swords");
        }

        @Test
        void shouldSkipANonCanonicalCopyAtAPosition() {
            stub(seriesSearch(), seriesBooks().withoutVolumes()
                .with(SeriesBookJson.book(SECOND_POSITION, GREAT_HUNT).id(GREAT_HUNT_ID).readers(GREAT_HUNT_READERS))
                .with(SeriesBookJson.book(SECOND_POSITION, "The Great Hunt: Collector's Copy")
                    .readers(COPY_READERS).copyOf(GREAT_HUNT_ID)));

            final Optional<SourceSeries> series = client.fetchSeries(QUERY);

            assertThat(titles(series))
                .containsExactly(GREAT_HUNT);

            final String sandman = "The Sandman";
            final String collected = "The Sandman, Vol. 1: Preludes & Nocturnes";
            stub(seriesSearch().withSeries(sandman, "Neil Gaiman"),
                seriesBooks().withName(sandman).withBookCount(1).withoutVolumes()
                    .with(SeriesBookJson.book(1, "The Sandman #1: Sleep of the Just").comic().readers(ISSUE_READERS))
                    .with(SeriesBookJson.book(1, collected).comic().compilation()));

            assertThat(titles(client.fetchSeries(GRAPHIC_NOVEL_QUERY))).containsExactly(collected);
        }
    }

    @Nested
    @DisplayName("large responses")
    class LargeResponses {

        @Test
        void shouldResolveASeriesBodyPastTheDefaultDecodeBuffer() {
            final SeriesBooksJson largeSeries = seriesBooks().withBookCount(LARGE_SERIES_VOLUME_COUNT).withoutVolumes();
            final String padding = "padding ".repeat(VOLUME_PADDING_WORDS);
            IntStream.rangeClosed(1, LARGE_SERIES_VOLUME_COUNT)
                .forEach(position -> largeSeries.withVolume(position, "Volume " + position, padding));
            assertThat(largeSeries.toString().length())
                .as("should build a body past the 256 KB default buffer")
                .isGreaterThan(DEFAULT_DECODE_BUFFER_BYTES);
            stub(seriesSearch(), largeSeries);

            final Optional<SourceSeries> series = client.fetchSeries(QUERY);

            assertThat(series).get().extracting(SourceSeries::name).isEqualTo(SERIES_NAME);
        }
    }
}

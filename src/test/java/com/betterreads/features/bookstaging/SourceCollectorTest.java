package com.betterreads.features.bookstaging;

import com.betterreads.bookdescription.DescriptionSelector;
import com.betterreads.bookmerge.SourceMerger;
import com.betterreads.booksource.BookFieldSource;
import com.betterreads.booksource.BookSourceClient;
import com.betterreads.booksource.MergedBook;
import com.betterreads.booksource.SourceAuthor;
import com.betterreads.booksource.SourceBook;

import static com.betterreads.features.bookstaging.DuneBooks.AUTHOR;
import static com.betterreads.features.bookstaging.DuneBooks.ISBN;
import static com.betterreads.features.bookstaging.DuneBooks.SEQUEL_TITLE;
import static com.betterreads.features.bookstaging.DuneBooks.TITLE;
import static com.betterreads.features.bookstaging.StubSourceClients.emptyFor;
import static com.betterreads.features.bookstaging.StubSourceClients.malformedByIsbn;
import static com.betterreads.features.bookstaging.StubSourceClients.recordingIsbnCalls;
import static com.betterreads.features.bookstaging.StubSourceClients.stubByIsbn;
import static com.betterreads.features.bookstaging.StubSourceClients.stubByTitleAuthor;
import static com.betterreads.features.bookstaging.StubSourceClients.unavailableByIsbn;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiFunction;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

// PMD.TooManyMethods: one test per collect route plus the shared collector builders.
@SuppressWarnings("PMD.TooManyMethods")
@ExtendWith(OutputCaptureExtension.class)
class SourceCollectorTest {

    private static final String DROPPED_HIT = "catalog.collect dropped ISBN hit with another title";

    private static final double HARDCOVER_RATING = 4.32;

    private static final double WRONG_RATING = 3.1;

    private static final String DELUXE_TITLE = "Dune: Deluxe Edition";

    private static final String HUGO = "Hugo Award";

    private static final Executor SAME_THREAD = Runnable::run;

    private static final long SLOW_SOURCE_MILLIS = 200;

    private static final Duration SHORT_WAVE_TIMEOUT = Duration.ofMillis(50);

    private static final String OL_WORK_KEY = "OL1W";

    private static final String STORED_TITLE = "Hollow Crown: The Life and Times of a King";

    private static final String HIT_TITLE = "Hollow Crown: Book One of the Wars";

    private static final String FIRST_TITLE = "Hollow Crown";

    private static final String RECORD_ID = "1041";

    private static final String OTHER_RECORD_ID = "1042";

    private static final SourceBook ISBN_SEED = SourceBook.builder(BookFieldSource.OPEN_LIBRARY)
        .isbn13(ISBN)
        .title(TITLE)
        .build();

    private static final SourceBook WORK_KEY_SEED = SourceBook.builder(BookFieldSource.OPEN_LIBRARY)
        .openLibraryWorkKey(OL_WORK_KEY)
        .title(TITLE)
        .authors(SourceAuthor.ofNames(List.of(AUTHOR)))
        .build();

    private static final SourceBook HARDCOVER_RATING_HIT = hardcoverHit(TITLE, HARDCOVER_RATING);

    @Test
    @DisplayName("should fetch every source by ISBN and merge them with the seed")
    void shouldFetchAllSourcesWhenSeedHasIsbn() {
        final SourceCollector collector =
            collectorWith(SAME_THREAD, stubByIsbn(BookFieldSource.HARDCOVER, ISBN, HARDCOVER_RATING_HIT));

        final MergedBook merged = collector.collectFor(DuneBooks.openLibraryDune());

        assertThat(merged.book().averageRating())
            .as("Hardcover's rating, fetched by the seed's ISBN, must reach the merged book")
            .isEqualTo(HARDCOVER_RATING);

        final Executor delayed = CompletableFuture.delayedExecutor(SLOW_SOURCE_MILLIS, TimeUnit.MILLISECONDS);
        final SourceCollector slowCollector =
            collectorWith(delayed, stubByIsbn(BookFieldSource.HARDCOVER, ISBN, HARDCOVER_RATING_HIT));

        assertThat(slowCollector.collectFor(ISBN_SEED).book().averageRating())
            .as("a source answering on another thread is waited for before the merge")
            .isEqualTo(HARDCOVER_RATING);
    }

    @Test
    @DisplayName("should fall back to title and author when the seed has no ISBN, the ISBN misses or drifts")
    void shouldFallBackToTitleAuthorWhenNoIsbn() {
        assertThat(awardsFromWikidataTitleAuthorHit(WORK_KEY_SEED))
            .as("with no ISBN, the collector fetches by title and author")
            .containsExactly(HUGO);

        final SourceBook isbnSeed = SourceBook.builder(BookFieldSource.GOOGLE_BOOKS)
            .googleBooksVolumeId("gb1")
            .isbn13(ISBN)
            .title(TITLE)
            .authors(SourceAuthor.ofNames(List.of(AUTHOR)))
            .build();
        assertThat(awardsFromWikidataTitleAuthorHit(isbnSeed))
            .as("Wikidata has no ISBN match, so its title and author match supplies the awards")
            .containsExactly(HUGO);

        final BookSourceClient titleLookup =
            stubByTitleAuthor(BookFieldSource.HARDCOVER, TITLE, AUTHOR, HARDCOVER_RATING_HIT);
        final SourceCollector anotherTitleCollector = collectorWith(SAME_THREAD,
            StubSourceClients.withIsbnHit(titleLookup, ISBN, hardcoverHit(SEQUEL_TITLE, WRONG_RATING)));
        assertThat(anotherTitleCollector.collectFor(DuneBooks.openLibraryDune()).book().averageRating())
            .as("an ISBN hit with another title is dropped and the title lookup supplies the rating")
            .isEqualTo(HARDCOVER_RATING);

        final SourceBook blankTitleSeed = SourceBook.builder(BookFieldSource.OPEN_LIBRARY)
            .isbn13(ISBN)
            .title(" ")
            .authors(SourceAuthor.ofNames(List.of(AUTHOR)))
            .build();
        final SourceCollector blankTitleCollector = collectorWith(SAME_THREAD,
            stubByIsbn(BookFieldSource.GOOGLE_BOOKS, ISBN, SourceBook.builder(BookFieldSource.GOOGLE_BOOKS)
                .isbn13(ISBN)
                .title(TITLE)
                .build()),
            stubByTitleAuthor(BookFieldSource.HARDCOVER, " ", AUTHOR, HARDCOVER_RATING_HIT));
        assertThat(blankTitleCollector.collectFor(blankTitleSeed).resolvedSources())
            .as("a blank seed title runs no title lookup")
            .doesNotContain(BookFieldSource.HARDCOVER);
    }

    static Stream<Arguments> failingGoogleBooks() {
        return Stream.of(
            arguments("503", unavailableByIsbn(BookFieldSource.GOOGLE_BOOKS)),
            arguments("malformed response", malformedByIsbn(BookFieldSource.GOOGLE_BOOKS)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("failingGoogleBooks")
    @DisplayName("should leave a failing source unresolved and still merge the other sources into the book")
    void shouldMergeOtherSourcesWhenOneFails(final String failure, final BookSourceClient failing) {
        final SourceCollector collector = collectorWith(SAME_THREAD,
            failing,
            stubByIsbn(BookFieldSource.HARDCOVER, ISBN, HARDCOVER_RATING_HIT));

        final MergedBook merged = collector.collectFor(ISBN_SEED);

        assertThat(merged.book().averageRating())
            .as("a %s from one source must not stop the others from filling the book", failure)
            .isEqualTo(HARDCOVER_RATING);
        assertThat(merged.resolvedSources())
            .as("Google failed, so it did not resolve. Hardcover and the seed did")
            .contains(BookFieldSource.HARDCOVER, BookFieldSource.OPEN_LIBRARY)
            .doesNotContain(BookFieldSource.GOOGLE_BOOKS);
    }

    @Test
    @DisplayName("a source still running at the wave timeout is left unresolved, and the others still merge")
    void shouldDropSourceStillRunningAtWaveTimeout() {
        final AtomicBoolean firstTask = new AtomicBoolean(true);
        final Executor dropsFirstTask = task -> {
            if (!firstTask.getAndSet(false)) {
                task.run();
            }
        };
        final SourceCollector collector = new SourceCollector(
            new SourceMerger(),
            List.of(
                stubByIsbn(BookFieldSource.GOOGLE_BOOKS, ISBN, null),
                stubByIsbn(BookFieldSource.HARDCOVER, ISBN, HARDCOVER_RATING_HIT)),
            new DescriptionSelector(List.of()), dropsFirstTask, SHORT_WAVE_TIMEOUT);

        final MergedBook merged = collector.collectFor(ISBN_SEED);

        assertThat(merged.book().averageRating()).isEqualTo(HARDCOVER_RATING);
        assertThat(merged.resolvedSources()).doesNotContain(BookFieldSource.GOOGLE_BOOKS);
    }

    @Test
    @DisplayName("each other source is fetched once per collect, and the seed's own source never")
    void shouldFetchEachOtherSourceOnce() {
        final SourceBook seed = SourceBook.builder(BookFieldSource.HARDCOVER)
            .isbn13(ISBN)
            .title(TITLE)
            .build();
        final List<BookFieldSource> calls = new ArrayList<>();
        final SourceCollector collector = collectorWith(SAME_THREAD,
            recordingIsbnCalls(BookFieldSource.GOOGLE_BOOKS, calls),
            recordingIsbnCalls(BookFieldSource.HARDCOVER, calls),
            recordingIsbnCalls(BookFieldSource.WIKIDATA, calls));

        collector.collectFor(seed);

        assertThat(calls).containsExactlyInAnyOrder(BookFieldSource.GOOGLE_BOOKS, BookFieldSource.WIKIDATA);
    }

    @Test
    void shouldNotCountACleanHardcoverMissAsResolved() {
        final SourceCollector collector = collectorWith(SAME_THREAD,
            emptyFor(BookFieldSource.HARDCOVER));

        final MergedBook merged = collector.collectFor(ISBN_SEED);

        assertThat(merged.resolvedSources()).doesNotContain(BookFieldSource.HARDCOVER);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("isbnHitCases")
    @DisplayName("an ISBN hit is kept only when it is the same book, else the source stays unresolved")
    void shouldLeaveSourceUnresolvedWhenDroppedHitHasNoFallback(
        final String row, final SourceBook seed, final @Nullable String firstTitle, final SourceBook hit,
        final boolean kept) {
        final BookFieldSource source = hit.source();
        final SourceCollector collector = collectorWith(SAME_THREAD, stubByIsbn(source, ISBN, hit));

        final MergedBook merged = collector.collectFor(seed, firstTitle);

        if (kept) {
            assertThat(merged.resolvedSources()).as(row).contains(source);
            assertThat(merged.book().averageRating()).as(row).isEqualTo(hit.averageRating());
        } else {
            assertThat(merged.resolvedSources()).as(row).doesNotContain(source);
            assertThat(merged.book().averageRating()).as(row).isNull();
        }
    }

    static Stream<Arguments> isbnHitCases() {
        final SourceBook noTitleHit = SourceBook.builder(BookFieldSource.HARDCOVER)
            .isbn13(ISBN)
            .averageRating(HARDCOVER_RATING)
            .build();
        final SourceBook noTitleSeed = SourceBook.builder(BookFieldSource.OPEN_LIBRARY).isbn13(ISBN).build();
        final SourceBook emptyTitleSeed =
            SourceBook.builder(BookFieldSource.OPEN_LIBRARY).isbn13(ISBN).title("").build();
        final SourceBook otherRecordHit = SourceBook.builder(BookFieldSource.HARDCOVER)
            .isbn13(ISBN)
            .hardcoverId(RECORD_ID)
            .title(SEQUEL_TITLE)
            .build();
        return Stream.concat(Stream.of(
            arguments("hit with another title is dropped", ISBN_SEED, null,
                hardcoverHit(SEQUEL_TITLE, WRONG_RATING), false),
            arguments("hit with a matching title is kept", ISBN_SEED, null,
                hardcoverHit(DELUXE_TITLE, HARDCOVER_RATING), true),
            arguments("hit with no title is kept", ISBN_SEED, null, noTitleHit, true),
            arguments("hit with a blank title is kept", ISBN_SEED, null, hardcoverHit(" ", HARDCOVER_RATING), true),
            arguments("hit is kept when the seed title is null", noTitleSeed, null,
                hardcoverHit(SEQUEL_TITLE, HARDCOVER_RATING), true),
            arguments("hit is kept when the seed title is empty", emptyTitleSeed, null,
                hardcoverHit(SEQUEL_TITLE, HARDCOVER_RATING), true),
            arguments("retry hit matching the first title is kept", stagedSeed().build(), FIRST_TITLE,
                hardcoverHit(HIT_TITLE, HARDCOVER_RATING), true),
            arguments("retry hit not matching the first title is dropped", stagedSeed().build(), FIRST_TITLE,
                hardcoverHit(SEQUEL_TITLE, WRONG_RATING), false),
            arguments("retry hit with another subtitle is dropped when the first title is null",
                stagedSeed().build(), null, hardcoverHit(HIT_TITLE, WRONG_RATING), false),
            arguments("hit of another record id is dropped", stagedSeed().hardcoverId(OTHER_RECORD_ID).build(),
                null, otherRecordHit, false),
            arguments("hit is dropped when the seed has no record id", stagedSeed().build(), null,
                otherRecordHit, false)), sameRecords());
    }

    static Stream<Arguments> sameRecords() {
        return Stream.of(
            sameRecord(BookFieldSource.HARDCOVER, SourceBook.Builder::hardcoverId),
            sameRecord(BookFieldSource.GOOGLE_BOOKS, SourceBook.Builder::googleBooksVolumeId),
            sameRecord(BookFieldSource.OPEN_LIBRARY, SourceBook.Builder::openLibraryWorkKey),
            sameRecord(BookFieldSource.LOC, SourceBook.Builder::locLccn),
            sameRecord(BookFieldSource.WIKIDATA, SourceBook.Builder::wikidataQid));
    }

    @Test
    void shouldWarnWhenIsbnHitIsDropped(final CapturedOutput output) {
        final String brokenIsbn = ISBN + "\n";
        final SourceBook seed = SourceBook.builder(BookFieldSource.OPEN_LIBRARY)
            .isbn13(brokenIsbn)
            .title("Du\"\nne")
            .build();
        final SourceCollector collector = collectorWith(SAME_THREAD, stubByIsbn(
            BookFieldSource.HARDCOVER, brokenIsbn, hardcoverHit("Dune\\\"\nMessiah", WRONG_RATING)));

        collector.collectFor(seed);

        assertThat(droppedHitLine(output))
            .contains(" WARN ", DROPPED_HIT + " source=HARDCOVER isbn=" + ISBN
                + " seedTitle=\"Du\\\"ne\" hitTitle=\"Dune\\\\\\\"Messiah\"");
    }

    private static String droppedHitLine(final CapturedOutput output) {
        final List<String> lines = output.getOut().lines().filter(line -> line.contains(DROPPED_HIT)).toList();
        assertThat(lines).hasSize(1);
        return lines.getFirst();
    }

    private static Arguments sameRecord(
        final BookFieldSource source, final BiFunction<SourceBook.Builder, String, SourceBook.Builder> withId) {
        final SourceBook seed = withId.apply(stagedSeed(), RECORD_ID).build();
        final SourceBook.Builder hit = SourceBook.builder(source).isbn13(ISBN).title(HIT_TITLE);
        return arguments("hit of the same " + source + " record is kept", seed, null,
            withId.apply(hit, RECORD_ID).build(), true);
    }

    private static SourceBook.Builder stagedSeed() {
        return SourceBook.builder(BookFieldSource.STAGED).isbn13(ISBN).title(STORED_TITLE);
    }

    private static SourceBook hardcoverHit(final String title, final double rating) {
        return SourceBook.builder(BookFieldSource.HARDCOVER)
            .isbn13(ISBN)
            .title(title)
            .averageRating(rating)
            .build();
    }

    private static @Nullable List<String> awardsFromWikidataTitleAuthorHit(final SourceBook seed) {
        final SourceBook wikidataHit = SourceBook.builder(BookFieldSource.WIKIDATA)
            .title(TITLE)
            .awards(List.of(HUGO))
            .build();
        final SourceCollector collector =
            collectorWith(SAME_THREAD, stubByTitleAuthor(BookFieldSource.WIKIDATA, TITLE, AUTHOR, wikidataHit));
        final MergedBook merged = collector.collectFor(seed);
        return merged.book().awards();
    }

    private static SourceCollector collectorWith(final Executor executor, final BookSourceClient... clients) {
        return new SourceCollector(new SourceMerger(), List.of(clients), new DescriptionSelector(List.of()), executor);
    }
}

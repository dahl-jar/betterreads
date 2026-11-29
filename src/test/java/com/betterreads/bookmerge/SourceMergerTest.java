package com.betterreads.bookmerge;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

import com.betterreads.booksource.BookFieldSource;
import com.betterreads.booksource.CreditRole;
import com.betterreads.booksource.MergedBook;
import com.betterreads.booksource.SeriesEntry;
import com.betterreads.booksource.SourceAuthor;
import com.betterreads.booksource.SourceBook;
import com.betterreads.testsupport.Books;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class SourceMergerTest {

    private static final int ORIGINAL_YEAR = 1965;

    private static final int REPRINT_YEAR = 2016;

    private static final String TITLE = Books.DUNE_TITLE;

    private static final String SERIES = "Dune Saga";

    private static final String SIMONETTI = "Marc Simonetti";

    private static final String MARTIN = "George R.R. Martin";

    private static final String DOZOIS = "Gardner Dozois";

    private static final double HARDCOVER_VOLUME = 1;

    private static final double WIKIDATA_VOLUME = 3;

    private static final String UMBRELLA_SERIES = "Dune Universe";

    private static final int UMBRELLA_VOLUME = 7;

    private static final String SCIENCE_FICTION = "science fiction";

    private static final String FANTASY = "fantasy";

    private static final String FICTION = "fiction";

    private static final String HUGO = "Hugo Award";

    private static final String NEBULA = "Nebula Award";

    private static final String GOOGLE_ID = "gb-1";

    private static final String ISBN = Books.DUNE_ISBN;

    private static final String WIKIDATA_QID = Books.DUNE_QID;

    private static final String AUTHOR = Books.DUNE_AUTHOR;

    private static final String STALE_AUTHOR = "Stale Author";

    private static final String COMICS = "comics";

    private final SourceMerger merger = new SourceMerger();

    private static SourceBook.Builder titled(final BookFieldSource source) {
        return SourceBook.builder(source).title(TITLE);
    }

    private static SourceBook stagedDune() {
        return titled(BookFieldSource.STAGED)
            .authors(SourceAuthor.ofNames(List.of(AUTHOR, STALE_AUTHOR)))
            .rawSubjects(List.of(COMICS))
            .seriesName(SERIES)
            .seriesPosition(WIKIDATA_VOLUME)
            .build();
    }

    private static SourceBook wikidataVolume() {
        return titled(BookFieldSource.WIKIDATA).seriesName(SERIES).seriesPosition(WIKIDATA_VOLUME).build();
    }

    @Nested
    @DisplayName("single-winner fields")
    class SingleWinner {

        private static SourceBook withAuthors(final BookFieldSource source, final List<SourceAuthor> authors) {
            return titled(source).authors(authors).build();
        }

        static Stream<Arguments> authorChoices() {
            final String author = "Patrick Rothfuss";
            final String leGuin = "Ursula K. Le Guin";
            final String cart = "Michael Cart";
            final List<SourceAuthor> illustrated = List.of(
                SourceAuthor.ofName(MARTIN), SourceAuthor.withRole(SIMONETTI, CreditRole.ILLUSTRATOR));
            final SourceBook staged = stagedDune();
            return Stream.of(
                Arguments.of("Hardcover over OpenLibrary", null,
                    List.of(withAuthors(BookFieldSource.OPEN_LIBRARY, SourceAuthor.ofNames(List.of(author, SIMONETTI))),
                        withAuthors(BookFieldSource.HARDCOVER, SourceAuthor.ofNames(List.of(author)))),
                    List.of(author)),
                Arguments.of("source with a primary credit", null,
                    List.of(withAuthors(BookFieldSource.HARDCOVER,
                            List.of(SourceAuthor.withRole("Illustrator", CreditRole.ILLUSTRATOR))),
                        withAuthors(BookFieldSource.GOOGLE_BOOKS, SourceAuthor.ofNames(List.of(leGuin)))),
                    List.of(leGuin)),
                Arguments.of("LoC co-authors after the chosen authors", null,
                    List.of(withAuthors(BookFieldSource.HARDCOVER, SourceAuthor.ofNames(List.of(MARTIN))),
                        withAuthors(BookFieldSource.LOC,
                            SourceAuthor.ofNames(List.of("George R. R. Martin", DOZOIS)))),
                    List.of(MARTIN, DOZOIS)),
                Arguments.of("LoC authors without the chosen authors", null,
                    List.of(withAuthors(BookFieldSource.HARDCOVER, SourceAuthor.ofNames(List.of(cart))),
                        withAuthors(BookFieldSource.LOC, SourceAuthor.ofNames(List.of("Christine Jenkins")))),
                    List.of(cart)),
                Arguments.of("LoC co-authors when the chosen have an illustrator", null,
                    List.of(withAuthors(BookFieldSource.HARDCOVER, illustrated),
                        withAuthors(BookFieldSource.LOC, SourceAuthor.ofNames(List.of(MARTIN, DOZOIS)))),
                    List.of(MARTIN, SIMONETTI, DOZOIS)),
                Arguments.of("live authors over staged ones", staged,
                    List.of(staged,
                        withAuthors(BookFieldSource.OPEN_LIBRARY, SourceAuthor.ofNames(List.of(AUTHOR)))),
                    List.of(AUTHOR)));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("authorChoices")
        void shouldPreferHardcoverAuthorsOverOpenLibrary(
            final String name, final @Nullable SourceBook seed, final List<SourceBook> sources,
            final List<String> expected) {
            final MergedBook merged = merger.merge(seed, sources);

            final List<SourceAuthor> credits = Objects.requireNonNull(merged.book().authors());
            assertThat(credits).extracting(SourceAuthor::name).containsExactlyElementsOf(expected);
        }

        static Stream<Arguments> languageChoices() {
            return Stream.of(
                Arguments.of("9781439153956", null, "en"),
                Arguments.of(ISBN, "spa", "es"));
        }

        @ParameterizedTest(name = "ISBN {0} with source language {1} gives {2}")
        @MethodSource("languageChoices")
        void shouldPreferSourceLanguageOverIsbn(
            final String isbn, final @Nullable String language, final String expected) {
            final SourceBook openLibrary = titled(BookFieldSource.OPEN_LIBRARY)
                .isbn13(isbn)
                .language(language)
                .build();

            final MergedBook merged = merger.merge(null, List.of(openLibrary));

            assertThat(merged.book().language()).isEqualTo(expected);
        }

        static Stream<Arguments> spacedTitles() {
            return Stream.of(
                Arguments.of("catalog title with a spaced semicolon",
                    List.of(SourceBook.builder(BookFieldSource.OPEN_LIBRARY)
                        .title("Fathomless riches ; or how I went from pop to pulpit")
                        .isbn13("9781780226194")
                        .build()),
                    "Fathomless Riches: Or How I Went From Pop to Pulpit"),
                Arguments.of("blank title of the first source",
                    List.of(SourceBook.builder(BookFieldSource.GOOGLE_BOOKS).title(" ").build(),
                        titled(BookFieldSource.OPEN_LIBRARY).build()),
                    TITLE),
                Arguments.of("capitalized spelling of a spaced title",
                    List.of(
                        SourceBook.builder(BookFieldSource.GOOGLE_BOOKS).title("Batman: the long Halloween").build(),
                        SourceBook.builder(BookFieldSource.LOC).title("Batman : The Long Halloween").build()),
                    "Batman: The Long Halloween"));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("spacedTitles")
        void shouldTitleCaseASpacedCatalogTitle(
            final String name, final List<SourceBook> sources, final String expected) {
            final MergedBook merged = merger.merge(null, sources);

            assertThat(merged.book().title()).isEqualTo(expected);
        }

        @Test
        @DisplayName("should use the discovery seed's year when another source resolved a later edition")
        void shouldUseSeedYearWhenLaterEditionResolved() {
            final SourceBook hardcoverSeed = titled(BookFieldSource.HARDCOVER)
                .publicationYear(ORIGINAL_YEAR)
                .build();
            final SourceBook openLibrary = titled(BookFieldSource.OPEN_LIBRARY)
                .publicationYear(REPRINT_YEAR)
                .build();

            final MergedBook merged = merger.merge(hardcoverSeed, List.of(hardcoverSeed, openLibrary));

            assertThat(merged.book().publicationYear())
                .as("should keep the seed's year over a drifted reprint year")
                .isEqualTo(ORIGINAL_YEAR);

            final SourceBook seedWithoutYear = titled(BookFieldSource.HARDCOVER).build();
            final SourceBook originalYear = titled(BookFieldSource.OPEN_LIBRARY)
                .publicationYear(ORIGINAL_YEAR)
                .build();

            final MergedBook fallback = merger.merge(seedWithoutYear, List.of(seedWithoutYear, originalYear));

            assertThat(fallback.book().publicationYear())
                .as("should fall back to OpenLibrary's year when the seed has none")
                .isEqualTo(ORIGINAL_YEAR);
        }

        static Stream<Arguments> seriesChoices() {
            final List<SeriesEntry> memberships = List.of(
                new SeriesEntry(SERIES, HARDCOVER_VOLUME), new SeriesEntry(UMBRELLA_SERIES, UMBRELLA_VOLUME));
            final String beginnings = "The Dark Tower: Beginnings";
            final SourceBook hardcoverMemberships = titled(BookFieldSource.HARDCOVER)
                .seriesName(SERIES)
                .seriesPosition(HARDCOVER_VOLUME)
                .series(memberships)
                .build();
            final SourceBook hardcoverSingleIssues = SourceBook.builder(BookFieldSource.HARDCOVER)
                .title("Absolute Batman Vol. 2: Abomination")
                .seriesName("Absolute Batman (2024) (Single Issues)")
                .seriesPosition(HARDCOVER_VOLUME)
                .build();
            final SourceBook hardcoverTreachery = SourceBook.builder(BookFieldSource.HARDCOVER)
                .title("Treachery (Deluxe Edition)")
                .seriesName("The Dark Tower: Treachery")
                .seriesPosition(HARDCOVER_VOLUME)
                .build();
            final SourceBook wikidataTreachery = SourceBook.builder(BookFieldSource.WIKIDATA)
                .title("Treachery")
                .seriesName(beginnings)
                .seriesPosition(WIKIDATA_VOLUME)
                .build();
            return Stream.of(
                Arguments.of("prose compilation",
                    List.of(titled(BookFieldSource.HARDCOVER).proseCompilation(true).build(), wikidataVolume()),
                    null, null, List.of()),
                Arguments.of("every series from Hardcover",
                    List.of(wikidataVolume(), hardcoverMemberships), SERIES, HARDCOVER_VOLUME, memberships),
                Arguments.of("Wikidata volume when Hardcover has no series",
                    List.of(titled(BookFieldSource.HARDCOVER).build(), wikidataVolume()),
                    SERIES, WIKIDATA_VOLUME, List.of(new SeriesEntry(SERIES, WIKIDATA_VOLUME))),
                Arguments.of("Wikidata volume when Hardcover series is named after the book",
                    List.of(titled(BookFieldSource.HARDCOVER).seriesName(TITLE).build(), wikidataVolume()),
                    SERIES, WIKIDATA_VOLUME, List.of(new SeriesEntry(SERIES, WIKIDATA_VOLUME))),
                Arguments.of("single issues series",
                    List.of(hardcoverSingleIssues), null, null, List.of()),
                Arguments.of("series named after the book itself",
                    List.of(hardcoverTreachery, wikidataTreachery),
                    beginnings, WIKIDATA_VOLUME, List.of(new SeriesEntry(beginnings, WIKIDATA_VOLUME))));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("seriesChoices")
        void shouldTakeNoSeriesForAProseCompilation(
            final String name, final List<SourceBook> sources, final @Nullable String expectedName,
            final @Nullable Double expectedPosition, final List<SeriesEntry> expectedSeries) {
            final MergedBook merged = merger.merge(null, sources);

            assertThat(merged.book())
                .extracting(SourceBook::seriesName, SourceBook::seriesPosition, SourceBook::series)
                .containsExactly(expectedName, expectedPosition, expectedSeries);
        }
    }

    @Nested
    @DisplayName("description quality")
    class Description {

        private static final String BOLD = "***";

        private static final String REAL_PROSE =
            "A desert planet holds the universe's only source of the spice melange, and the boy "
            + "Paul Atreides must master it to survive the war over Arrakis.";

        @Test
        void shouldPreferOpenLibraryProseOverAWeakerGoogleDescription() {
            final String googleDescription = "A short but passable blurb about a desert planet and its spice.";
            final SourceBook google = titled(BookFieldSource.GOOGLE_BOOKS).description(googleDescription).build();
            final SourceBook openLibrary = titled(BookFieldSource.OPEN_LIBRARY).description(REAL_PROSE).build();

            final MergedBook merged = merger.merge(null, List.of(google, openLibrary));

            assertThat(merged.book().description()).isEqualTo(REAL_PROSE);

            final SourceBook stub = titled(BookFieldSource.OPEN_LIBRARY).description("A short blurb.").build();
            assertThat(merger.merge(null, List.of(stub)).book().description())
                .as("no usable description leaves the field empty")
                .isNull();

            final SourceBook marked = titled(BookFieldSource.OPEN_LIBRARY)
                .description(BOLD + REAL_PROSE + BOLD)
                .build();
            assertThat(merger.merge(null, List.of(marked)).book().description())
                .as("the stored description is stripped of Markdown markup")
                .isEqualTo(REAL_PROSE);
        }
    }

    @Nested
    @DisplayName("subject union")
    class Subjects {

        @Test
        @DisplayName("should combine and deduplicate subjects from every source")
        void shouldCombineSubjectsWhenSourcesDiffer() {
            final SourceBook openLibrary = titled(BookFieldSource.OPEN_LIBRARY)
                .rawSubjects(List.of(SCIENCE_FICTION, FICTION))
                .build();
            final SourceBook wikidata = titled(BookFieldSource.WIKIDATA)
                .rawSubjects(List.of(SCIENCE_FICTION, FANTASY))
                .build();

            final MergedBook merged = merger.merge(null, List.of(openLibrary, wikidata));

            assertThat(merged.book().rawSubjects())
                .as("should combine genres from all sources and list a shared one once")
                .containsExactlyInAnyOrder(SCIENCE_FICTION, FICTION, FANTASY);

            final SourceBook staged = stagedDune();
            final SourceBook live = titled(BookFieldSource.OPEN_LIBRARY)
                .rawSubjects(List.of(SCIENCE_FICTION))
                .build();

            final MergedBook withStaged = merger.merge(staged, List.of(staged, live));

            assertThat(withStaged.book().rawSubjects())
                .as("should leave out staged subjects when a live source has subjects")
                .containsExactly(SCIENCE_FICTION);
        }
    }

    @Nested
    @DisplayName("staged seed fallback")
    class StagedSeed {

        @Test
        @DisplayName("should keep everything but the series when only the staged seed resolves")
        void shouldKeepAllButSeriesWhenOnlySeedResolves() {
            final SourceBook staged = stagedDune();

            final MergedBook merged = merger.merge(staged, List.of(staged));

            assertThat(merged.book()).satisfies(book -> {
                assertThat(book.title()).isEqualTo(TITLE);
                assertThat(book.authors())
                    .extracting(SourceAuthor::name)
                    .containsExactly(AUTHOR, STALE_AUTHOR);
                assertThat(book.rawSubjects()).containsExactly(COMICS);
                assertThat(book.seriesName())
                    .as("should drop the staged series when no live source confirms it")
                    .isNull();
            });
        }
    }

    @Nested
    @DisplayName("identity")
    class Provenance {

        @Test
        @DisplayName("should carry every source identifier onto the merged book")
        void shouldCarryIdentifiersWhenMerging() {
            final SourceBook google = titled(BookFieldSource.GOOGLE_BOOKS)
                .googleBooksVolumeId(GOOGLE_ID)
                .isbn13(ISBN)
                .build();
            final SourceBook wikidata = titled(BookFieldSource.WIKIDATA)
                .wikidataQid(WIKIDATA_QID)
                .awards(List.of(HUGO, NEBULA))
                .build();

            final MergedBook merged = merger.merge(null, List.of(google, wikidata));

            assertThat(merged.book().googleBooksVolumeId()).isEqualTo(GOOGLE_ID);
            assertThat(merged.book().wikidataQid()).isEqualTo(WIKIDATA_QID);
            assertThat(merged.book().isbn13()).isEqualTo(ISBN);
            assertThat(merged.book().awards()).containsExactly(HUGO, NEBULA);
        }
    }
}

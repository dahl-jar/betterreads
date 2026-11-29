package com.betterreads.bookdescription;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import com.betterreads.booksource.BookField;
import com.betterreads.booksource.BookFieldSource;
import com.betterreads.booksource.DescriptionLookup;
import com.betterreads.booksource.DescriptionSource;
import com.betterreads.booksource.MergedBook;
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
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.WebClientResponseException;

class DescriptionSelectorTest {

    private static final String WEAK =
        "A short merged blurb about a desert planet and the boy who would rule it, just over the bar.";

    private static final String STRONG =
        "On the desert planet Arrakis, the only source of the spice melange, Paul Atreides watches "
        + "his family take stewardship of the planet, is betrayed into the deep desert, and rises "
        + "among the Fremen to reclaim what was taken from his house.";

    private static final String STUB = "A tiny stub.";

    private static final String FRENCH = Books.FRENCH_BLURB;

    private static final String QID = Books.DUNE_QID;

    private static final String ISBN = Books.DUNE_ISBN;

    private static final String TITLE = Books.DUNE_TITLE;

    private static final String AUTHOR = Books.DUNE_AUTHOR;

    private static final String WORK_KEY = Books.DUNE_KEY;

    private static final String HARDCOVER_ID = "292120";

    @Nested
    @DisplayName("selection")
    class Selection {

        @ParameterizedTest(name = "{0}")
        @MethodSource("strongDescriptionCases")
        @DisplayName("should put the strongest cleaned description on the merged book")
        void shouldUseStrongestDescriptionWhenSourcesCompete(
            final String name, final @Nullable String sourceDescription, final @Nullable String mergedDescription) {
            final DescriptionSelector selector = new DescriptionSelector(List.of(source(sourceDescription)));
            final MergedBook merged = mergedWith(mergedDescription);

            final MergedBook selected = selector.withBestDescription(merged);

            assertThat(selected.book().description()).isEqualTo(STRONG);
        }

        static Stream<Arguments> strongDescriptionCases() {
            return Stream.of(
                Arguments.of("stronger source replaces the weaker merged one", STRONG, WEAK),
                Arguments.of("merged one stays when no source beats it", STUB, STRONG),
                Arguments.of("source description is cleaned of markup", "<p>" + STRONG + "</p>", WEAK),
                Arguments.of("source fills a missing description", STRONG, null));
        }
    }

    @Nested
    @DisplayName("fallback tier")
    class FallbackTier {

        @Test
        @DisplayName("should keep a usable description when a fallback source scores higher")
        void shouldKeepUsableDescriptionWhenFallbackScoresHigher() {
            final DescriptionSelector selector =
                new DescriptionSelector(List.of(fallbackSource(STRONG)));
            final MergedBook merged = mergedWith(WEAK);

            final MergedBook selected = selector.withBestDescription(merged);

            assertThat(selected.book().description()).isEqualTo(WEAK);

            assertThat(selectWithEmptySourceAndStrongFallback(null).book().description())
                .as("a fallback source fills in when nothing else is usable")
                .isEqualTo(STRONG);
            assertThat(selectWithEmptySourceAndStrongFallback(FRENCH).book().description())
                .as("a fallback source replaces a stored description that is not English")
                .isEqualTo(STRONG);
        }

        private MergedBook selectWithEmptySourceAndStrongFallback(final @Nullable String storedDescription) {
            final DescriptionSelector selector =
                new DescriptionSelector(List.of(source(null), fallbackSource(STRONG)));
            final MergedBook merged = mergedWith(storedDescription);

            return selector.withBestDescription(merged);
        }
    }

    @Nested
    @DisplayName("lookup and provenance")
    class LookupAndProvenance {

        @Test
        @DisplayName("should pass the book identifiers without refetch ids to the merge-time lookup")
        void shouldPassBookIdentifiersWhenLookingUpDescriptions() {
            final CapturingSource capturing = new CapturingSource();
            final DescriptionSelector selector = new DescriptionSelector(List.of(capturing));

            selector.withBestDescription(mergedWith(WEAK));

            final DescriptionLookup seen = capturing.seen.get();
            assertThat(seen).isNotNull();
            assertThat(seen.wikidataQid()).isEqualTo(QID);
            assertThat(seen.isbn13()).isEqualTo(ISBN);
            assertThat(seen.title()).isEqualTo(TITLE);
            assertThat(seen.author()).isEqualTo(AUTHOR);
            assertThat(seen.openLibraryWorkKey())
                .as("OpenLibrary is already in the merge, so no refetch key")
                .isNull();
            assertThat(seen.hardcoverId())
                .as("Hardcover is already in the merge, so no refetch key")
                .isNull();
        }
    }

    @Nested
    @DisplayName("self clean")
    class SelfClean {

        @Test
        @DisplayName("should rewrite a stored description as its cleaned form when it has a marketing lead")
        void shouldRewriteStoredDescriptionWhenItHasMarketingLead() {
            final DescriptionSelector selector = new DescriptionSelector(List.of(source(null)));
            final String marketingLed =
                "From #1 New York Times bestselling author Frank Herbert comes the classic. " + STRONG;

            final Optional<String> best = selector.bestDescription(lookup(), marketingLed);

            assertThat(best).contains(STRONG);
            assertThat(selector.bestDescription(lookup(), STRONG))
                .as("rewriting an unchanged text would churn every row on every sweep")
                .isEmpty();
        }

        private DescriptionLookup lookup() {
            return new DescriptionLookup(QID, ISBN, TITLE, AUTHOR, WORK_KEY, HARDCOVER_ID);
        }
    }

    @Nested
    @DisplayName("failing sources")
    class FailingSources {

        @Test
        @DisplayName("should skip a failing source and still use a working one")
        void shouldSkipSourceWhenItFails() {
            final DescriptionSelector selector =
                new DescriptionSelector(List.of(failingSource(), source(STRONG)));
            final MergedBook merged = mergedWith(WEAK);

            final MergedBook selected = selector.withBestDescription(merged);

            assertThat(selected.book().description()).isEqualTo(STRONG);
        }
    }

    private static MergedBook mergedWith(final @Nullable String description) {
        final SourceBook book = SourceBook.builder(BookFieldSource.GOOGLE_BOOKS)
            .title(TITLE)
            .description(description)
            .isbn13(ISBN)
            .wikidataQid(QID)
            .openLibraryWorkKey(WORK_KEY)
            .hardcoverId(HARDCOVER_ID)
            .authors(List.of(SourceAuthor.ofName(AUTHOR)))
            .build();
        return new MergedBook(book, Map.of(BookField.TITLE, BookFieldSource.GOOGLE_BOOKS),
            Set.of(), Set.of(BookFieldSource.GOOGLE_BOOKS));
    }

    private static DescriptionSource source(final @Nullable String description) {
        return describing(BookFieldSource.ITUNES, false, description);
    }

    private static DescriptionSource fallbackSource(final @Nullable String description) {
        return describing(BookFieldSource.WIKIPEDIA, true, description);
    }

    private static DescriptionSource describing(
        final BookFieldSource field, final boolean fallbackOnly, final @Nullable String description) {
        return new DescriptionSource() {
            @Override
            public BookFieldSource source() {
                return field;
            }

            @Override
            public boolean fallbackOnly() {
                return fallbackOnly;
            }

            @Override
            public Optional<String> fetch(final DescriptionLookup lookup) {
                return Optional.ofNullable(description);
            }
        };
    }

    private static DescriptionSource failingSource() {
        return new DescriptionSource() {
            @Override
            public BookFieldSource source() {
                return BookFieldSource.ITUNES;
            }

            @Override
            public Optional<String> fetch(final DescriptionLookup lookup) {
                throw new WebClientResponseException(
                    HttpStatus.SERVICE_UNAVAILABLE.value(), "Service Unavailable", null, null, null);
            }
        };
    }

    private static final class CapturingSource implements DescriptionSource {
        private final AtomicReference<DescriptionLookup> seen = new AtomicReference<>();

        @Override
        public BookFieldSource source() {
            return BookFieldSource.ITUNES;
        }

        @Override
        public Optional<String> fetch(final DescriptionLookup lookup) {
            seen.set(lookup);
            return Optional.empty();
        }
    }
}

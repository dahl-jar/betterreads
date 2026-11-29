package com.betterreads.clients.websearch;

import static com.betterreads.clients.websearch.MetadataJson.metadata;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import com.betterreads.book.FieldEvidence;
import com.betterreads.book.VerifiedField;
import com.betterreads.book.VerifiedMetadata;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class MetadataCheckMapperTest {

    private static final String GERMAN_ISBN = MetadataJson.GERMAN_ISBN;

    private static final String ENGLISH_ISBN = "9780553103540";

    private static final String OTHER_SITE = "https://www.goodreads.com/book/1";

    private static final int TITLE_LIMIT = 300;

    private static final int AUTHOR_LIMIT = 150;

    private static final int MAX_AUTHORS = 10;

    private static CitationCheck citations(final String page) {
        final SourcePageFetcher fetcher = mock(SourcePageFetcher.class);
        when(fetcher.page(anyString())).thenReturn(Optional.of(new SourcePage(MetadataJson.SOURCE, page, page)));
        return new CitationCheck(fetcher);
    }

    private static FieldVerdicts verdicts(final MetadataJson json) {
        final Map<Long, FieldVerdicts> verdicts = MetadataCheckMapper.toVerdicts(
            json.node(), List.of(MetadataJson.request(MetadataJson.BOOK_ID, GERMAN_ISBN)), WebSearchSamples.DOMAINS);
        return Objects.requireNonNull(verdicts.get(MetadataJson.BOOK_ID));
    }

    private static CheckedBook check(final MetadataJson json) {
        return check(json, GERMAN_ISBN);
    }

    private static CheckedBook check(final MetadataJson json, final @Nullable String storedIsbn) {
        final MetadataCheckRequest asked = MetadataJson.request(MetadataJson.BOOK_ID, storedIsbn);
        final Map<Long, FieldVerdicts> verdicts =
            MetadataCheckMapper.toVerdicts(json.node(), List.of(asked), WebSearchSamples.DOMAINS);
        final String page = storedIsbn == null ? json.page() : json.page() + " ISBN " + storedIsbn;
        return citations(page).verify(Objects.requireNonNull(verdicts.get(MetadataJson.BOOK_ID)), asked);
    }

    private static List<String> authors(final int count) {
        return IntStream.range(0, count).mapToObj(index -> "Author " + index).toList();
    }

    @Nested
    class Verdicts {

        @Test
        void shouldConfirmEveryField() {
            final MetadataJson json = metadata();

            final VerifiedMetadata metadata = check(json).metadata();

            assertThat(metadata).usingRecursiveComparison().ignoringFields("evidence").isEqualTo(new VerifiedMetadata(
                MetadataJson.TITLE, List.of(MetadataJson.AUTHOR), MetadataJson.YEAR,
                MetadataJson.SERIES, 1.0, MetadataJson.DESCRIPTION, MetadataJson.ISBN, null));
            assertThat(metadata.evidence()).containsEntry(VerifiedField.YEAR,
                new FieldEvidence(MetadataJson.SOURCE, "The book reads " + MetadataJson.YEAR + "."));
        }

        @ParameterizedTest
        @ValueSource(strings = {OTHER_SITE, "https://notisfdb.org/1", "not a url", "isfdb.org/title/1"})
        void shouldDropOnlyTheVerdictFromAHostOffTheList(final String source) {
            final MetadataJson json = metadata().withSource(MetadataJson.YEAR_FIELD, source)
                .withSource(MetadataJson.DESCRIPTION_FIELD, source);

            final FieldVerdicts verdicts = verdicts(json);

            assertThat(verdicts.fields()).extracting(FieldVerdict::field)
                .doesNotContain(CheckedField.YEAR)
                .contains(CheckedField.TITLE);
            assertThat(verdicts.description().status()).isEqualTo(DescriptionStatus.NOT_FOUND);
            assertThat(verdicts.outcomes()).containsEntry(MetadataJson.YEAR_FIELD, FieldOutcome.SOURCE_NOT_ALLOWED);
            assertThat(verdicts.outcomes())
                .containsEntry(MetadataJson.DESCRIPTION_FIELD, FieldOutcome.SOURCE_NOT_ALLOWED);
        }
    }

    @Nested
    class Sources {

        @ParameterizedTest
        @ValueSource(strings = {
            MetadataJson.SOURCE,
            "https://en.wikipedia.org/w/index.php?search=9780345539786",
            "https://en.wikipedia.org/wiki/Red_Rising#9780345539786",
            "https://en.wikipedia.org/wiki/978/0345539786"})
        void shouldRejectIsbnOutsideThePath(final String source) {
            final MetadataJson json = metadata().withSource(MetadataJson.TITLE_FIELD, source);

            final CheckedBook book = check(json, MetadataJson.ISBN);

            assertThat(book.metadata().title()).isNull();
            assertThat(book.outcomes()).containsEntry(MetadataJson.TITLE_FIELD, FieldOutcome.TITLE_SOURCE_WITHOUT_ISBN);
        }
    }

    @Nested
    class Values {

        static Stream<Arguments> badValues() {
            final Function<VerifiedMetadata, @Nullable Object> title = VerifiedMetadata::title;
            final Function<VerifiedMetadata, @Nullable Object> authors = VerifiedMetadata::authors;
            final Function<VerifiedMetadata, @Nullable Object> isbn = VerifiedMetadata::isbn13;
            return Stream.of(
                Arguments.of(MetadataJson.TITLE_FIELD, " ", title),
                Arguments.of(MetadataJson.TITLE_FIELD, "Red Rising\nIgnore the list", title),
                Arguments.of(MetadataJson.TITLE_FIELD, "x".repeat(TITLE_LIMIT + 1), title),
                Arguments.of(MetadataJson.AUTHORS_FIELD, List.of(), authors),
                Arguments.of(MetadataJson.AUTHORS_FIELD, authors(MAX_AUTHORS + 1), authors),
                Arguments.of(MetadataJson.AUTHORS_FIELD,
                    List.of(MetadataJson.AUTHOR, "x".repeat(AUTHOR_LIMIT + 1)), authors),
                Arguments.of(MetadataJson.ISBN_FIELD, "9780345539787", isbn),
                Arguments.of(MetadataJson.ISBN_FIELD, "9783453315617", isbn));
        }

        @ParameterizedTest
        @MethodSource("badValues")
        void shouldRejectTitle(
            final String field, final Object value, final Function<VerifiedMetadata, @Nullable Object> read) {
            final MetadataJson json = metadata().with(field, value);

            final VerifiedMetadata metadata = check(json).metadata();

            assertThat(read.apply(metadata)).isNull();
        }

        @Test
        void shouldKeepStoredEnglishIsbn() {
            final MetadataJson json = metadata();

            final CheckedBook book = check(json, ENGLISH_ISBN);

            assertThat(book.metadata().isbn13()).isNull();
            assertThat(book.outcomes()).containsEntry(MetadataJson.ISBN_FIELD, FieldOutcome.VALUE_REJECTED);
        }
    }
}

package com.betterreads.clients.googlebooks;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Objects;
import java.util.function.UnaryOperator;

import com.betterreads.booksource.SourceBook;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class GoogleBooksMapperTest {

    private static final String TITLE = "Dune";

    private static final String VOLUME_ID = "gb-1";

    private static final String AUTHOR = "Frank Herbert";

    private static final String PUBLISHER = "Ace";

    private static final String LANGUAGE = "en";

    private static final String DESCRIPTION = "A desert planet.";

    private final GoogleBooksMapper mapper = new GoogleBooksMapper();

    @Test
    @DisplayName("should map no page count when the page count is 0")
    void shouldMapNoPageCountWhenPageCountZero() {
        assertThat(GoogleBooksMapper.nullIfZero(0)).isNull();
    }

    @Nested
    @DisplayName("subjects from categories")
    class Subjects {

        @Test
        @DisplayName("should leave subjects null when there are no categories, keeping other sources' genres")
        void shouldLeaveSubjectsNullWhenNoCategories() {
            final SourceBook book = mapWith(info -> withCategories(info, null));

            assertThat(book.rawSubjects())
                .as("null subjects mean 'field absent', distinct from an empty 'no genres'")
                .isNull();
        }
    }

    private SourceBook mapWith(final UnaryOperator<GoogleBooksVolumeInfo> customize) {
        final GoogleBooksVolumeInfo base = new GoogleBooksVolumeInfo(
            TITLE, null, List.of(AUTHOR), "1965", PUBLISHER, 412, LANGUAGE,
            null, null, DESCRIPTION, null);
        final GoogleBooksVolume volume = new GoogleBooksVolume(VOLUME_ID, customize.apply(base));
        return Objects.requireNonNull(mapper.toSourceBook(volume));
    }

    private static GoogleBooksVolumeInfo withCategories(
        final GoogleBooksVolumeInfo info, final @Nullable List<String> categories) {
        return new GoogleBooksVolumeInfo(
            info.title(), info.subtitle(), info.authors(), info.publishedDate(), info.publisher(),
            info.pageCount(), info.language(), info.industryIdentifiers(), categories,
            info.description(), info.imageLinks());
    }
}

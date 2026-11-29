package com.betterreads.booksource;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.regex.Pattern;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CatalogGenresTest {

    @Nested
    @DisplayName("subjects map to genres, and plot elements and machine tags map to none")
    class Genres {

        private static final Pattern GENRE_SEPARATOR = Pattern.compile("\\|");

        @ParameterizedTest(name = "\"{0}\" is {1}")
        @CsvSource({
            "fantasy, fantasy",
            "fantasy fiction, fiction|fantasy",
            "science fiction, science fiction",
            "Science Fiction, science fiction",
            "fiction, fiction",
            "juvenile fiction, fiction",
            "young adult fiction, fiction|young adult",
            "classics, classics",
            "mystery, mystery",
            "romance, romance",
            "horror, horror",
            "science/fiction, science fiction",
            "young_adult, young adult",
            "Science-fiction, science fiction",
            "Graphic novels collection, graphic novel",
            "thrushes, ''",
            "arkenstone, ''",
            "the one ring, ''",
            "eagles, ''",
            "giant spiders, ''",
            "invisibility, ''",
            "battle of five armies, ''",
            "dune (imaginary place), ''",
            "fictional characters, ''",
            "nyt:trade_fiction_paperback=2011-12-31, ''",
            "series:Fantasy Classics, ''",
            ":fiction, ''",
            "=fiction, ''"
        })
        void shouldRecognizeGenresWhenSubjectHasKnownTerm(final String subject, final String genres) {
            final List<String> expected = genres.isEmpty()
                ? List.of()
                : GENRE_SEPARATOR.splitAsStream(genres).toList();

            assertThat(CatalogGenres.extractGenres(subject)).containsExactlyElementsOf(expected);
        }
    }

    @Nested
    @DisplayName("subject lists reduce to a canonical genre list")
    class ReduceToCanonical {

        @Test
        @DisplayName("should collapse variants of the same genre across subjects to one term each")
        void shouldCollapseVariantsWhenSubjectsRepeatGenre() {
            final List<String> variants = List.of(
                "Fantasy", "American fantasy fiction", "English fantasy fiction");

            final List<String> reduced = CatalogGenres.reduceToCanonical(variants);

            assertThat(reduced).containsExactly("fantasy", "fiction");
        }
    }
}

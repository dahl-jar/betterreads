package com.betterreads.text;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AuthorNamesTest {

    @Nested
    class Key {

        @ParameterizedTest
        @CsvSource({
            "J.R.R. Tolkien, jrrtolkien",
            "J. R. R. Tolkien, jrrtolkien",
            "JRR Tolkien, jrrtolkien",
            "'Tolkien, J.R.R.', jrrtolkien",
            "'Smith, Jr.', smithjr",
            "JOSÉ SARAMAGO, josesaramago",
            "Prince™, princetm",
            "Mœbius, moebius",
            "Torunn Grønbekk, torunngronbekk",
            "Yıldıray Çınar, yildiraycinar"
        })
        void shouldFoldLettersWithoutMarks(final String name, final String expected) {
            assertThat(AuthorNames.key(name)).isEqualTo(expected);
        }
    }

    @Nested
    class Split {

        @Test
        void shouldSplitSemicolonList() {
            final String couple = "Mary and Bryan Talbot";

            assertThat(AuthorNames.split("Ray Snyder; Al Rio; Neil Nelson"))
                .containsExactly("Ray Snyder", "Al Rio", "Neil Nelson");
            assertThat(AuthorNames.split("Kwitney, Alisa/ Jones, Joelle"))
                .isEqualTo(List.of("Kwitney, Alisa", "Jones, Joelle"));
            assertThat(AuthorNames.split(couple)).containsExactly(couple);
        }
    }

    @Nested
    class Display {

        @ParameterizedTest
        @CsvSource({
            "STEPHEN KING, Stephen King",
            "ed mcbain, Ed McBain",
            "PATRICK O'BRIAN, Patrick O'Brian",
            "VINCENT VAN GOGH, Vincent van Gogh",
            "DE LA CRUZ, De la Cruz",
            "JAMES MC, James Mc",
            "'Tolkien, J.R.R.', J.R.R. Tolkien",
            "bell hooks Jr, bell hooks Jr"
        })
        void shouldTitleCaseAllCaps(final String stored, final String expected) {
            assertThat(AuthorNames.display(stored)).isEqualTo(expected);
        }
    }
}

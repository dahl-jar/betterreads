package com.betterreads.bookdescription;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class DescriptionCleanerTest {

    private static final String CLEAN_PROSE =
        "Mr. Fox steals food from three brutish farmers to feed his family.";

    @ParameterizedTest(name = "{0}")
    @MethodSource("markup")
    void shouldRemoveMarkup(final String name, final String raw, final String expected) {
        final String cleaned = DescriptionCleaner.clean(raw);

        assertThat(cleaned).isEqualTo(expected);
    }

    static Stream<Arguments> markup() {
        return Stream.of(
            Arguments.of("html tag", "<p>A boy and his fox.</p>", "A boy and his fox."),
            Arguments.of("named entity", "A boy &amp; his fox.", "A boy & his fox."),
            Arguments.of("decimal entity", "The farmers&#39; traps.", "The farmers' traps."),
            Arguments.of("footnote reference", "Frodo bears the Ring[1] to Mordor.",
                "Frodo bears the Ring to Mordor."),
            Arguments.of("link definition", "Frodo reaches Mordor.\n\n  [1]: https://example.org/ring",
                "Frodo reaches Mordor."),
            Arguments.of("reference link", "Read [The Two Towers][2] next.", "Read The Two Towers next."),
            Arguments.of("list bullet", "- Darrow of Lykos", "Darrow of Lykos"),
            Arguments.of("thematic break", "Darrow.\n----\nSevro.", "Darrow.\n\nSevro."),
            Arguments.of("carriage returns", "Mustang.\r\n\r\nCassius.", "Mustang.\n\nCassius."),
            Arguments.of("blank run", "Hadrian.\n\n\n\nValka.", "Hadrian.\n\nValka."),
            Arguments.of("emphasis markers", "***Hercule Poirot*** is on board, and the killer **must** be too.",
                "Hercule Poirot is on board, and the killer must be too."),
            Arguments.of("tag between sentences",
                "<p>Moiraine arrives in the Two Rivers!</p><p>The Eye of the World begins.</p>",
                "Moiraine arrives in the Two Rivers! The Eye of the World begins."),
            Arguments.of("inline tag before punctuation", "He reads <i>Dune</i>, then sleeps.",
                "He reads Dune, then sleeps."),
            Arguments.of("numeric entity", "Hadrian&#xa0;Marlowe is lost.", "Hadrian Marlowe is lost."),
            Arguments.of("inline link", "See [The Two Towers](https://openlibrary.org/works/OL27479W) next.",
                "See The Two Towers next."),
            Arguments.of("clean prose", CLEAN_PROSE, CLEAN_PROSE));
    }
}

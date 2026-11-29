package com.betterreads.text;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

class TextMatchTest {

    private static final String DUNE = "Dune";

    private static final String DUNE_MESSIAH = "Dune Messiah";

    private static final String FULLMETAL = "Fullmetal Alchemist, Vol. 1";

    private static final String CHRONOLOGY = "The New Essential Chronology";

    private static final String SAGA = "Saga, Vol. 1";

    private static final String NEUROMANCER = "Neuromancer";

    private static final String SAGA_VOLUME = "Saga, Volume ";

    private static final String EAT_PRAY_LOVE = "Eat, Pray, Love, Vol. 1";

    private static final String NO_WORDS = "???";

    private static final List<String> NUMBER_WORDS = List.of(
        "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten", "Eleven", "Twelve");

    private static final List<String> ROMAN_NUMERALS = List.of(
        "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII");

    @ParameterizedTest(name = "{0} with {1}: {2}")
    @CsvSource({
        "dune, DUNE, true",
        "'Dune: A Novel', Dune, true",
        "Dune, Dune (novel), true",
        "Dune Messiah, Dune, false",
        "Dune, Children of Dune, false"
    })
    void shouldMatchCanonicalTitleOnlyForTheSameBook(final String seed, final String hit, final boolean expected) {
        assertThat(TextMatch.canonicalTitleMatches(seed, hit)).isEqualTo(expected);
    }

    static Stream<Arguments> sameBookTitles() {
        return Stream.concat(titleRows(), volumeNumberRows());
    }

    private static Stream<Arguments> volumeNumberRows() {
        return IntStream.rangeClosed(1, NUMBER_WORDS.size()).boxed().flatMap(number -> Stream.of(
            arguments(SAGA_VOLUME + number, SAGA_VOLUME + NUMBER_WORDS.get(number - 1)),
            arguments(SAGA_VOLUME + number, SAGA_VOLUME + ROMAN_NUMERALS.get(number - 1))));
    }

    private static Stream<Arguments> titleRows() {
        return Stream.of(
            arguments(DUNE, "Dune: Deluxe Edition"),
            arguments("The Martian", "Martian"),
            arguments("Debris and Detritus", "Debris & Detritus"),
            arguments("Cthulhu's Reign", "Cthulhus Reign"),
            arguments("Wrath of Betty", "Willful Child: Wrath of Betty"),
            arguments("Witch & Curse (Wicked)", "Wicked: Witch & Curse"),
            arguments(FULLMETAL, "Fullmetal Alchemist"),
            arguments(FULLMETAL, "Fullmetal Alchemist, Volume 1"),
            arguments(FULLMETAL, "Fullmetal Alchemist Vol. 1: The Land of Sand"),
            arguments("Eat, Pray, Love", "Eat Pray Love"),
            arguments("Thérèse Raquin", "Therese Raquin"),
            arguments("Æon Flux", "Aeon Flux"),
            arguments("Martian, The", "The Martian: A Novel"),
            arguments("Demon Knights #1", "Demon knights"),
            arguments("Fathomless Riches ; or How I Went From Pop to Pulpit", "Fathomless Riches"),
            arguments("Κρίτων / Ἀπολογία", "Κρίτων"),
            arguments("Dune [Deluxe Edition]", DUNE),
            arguments("[Deluxe Edition] Dune", DUNE),
            arguments("Wicked: The Witch", "Witch"),
            arguments("Star Wars - The New Essential Chronology", CHRONOLOGY),
            arguments("Star Wars \u2013 The New Essential Chronology", CHRONOLOGY),
            arguments("Star Wars \u2014 The New Essential Chronology", CHRONOLOGY),
            arguments("Batman--Riddler", "Riddler"),
            arguments("Dune (Deluxe", DUNE),
            arguments(EAT_PRAY_LOVE, "Eat Pray Love Volume 1"),
            arguments("An Ember in the Ashes", "Ember in the Ashes"),
            arguments("A Flame in Byzantium", "Flame in Byzantium"),
            arguments("Ember in the Ashes, An", "An Ember in the Ashes: A Novel"),
            arguments("Flame in Byzantium, A", "A Flame in Byzantium: A Novel"),
            arguments("The De\uFB01nitive Guide", "The Definitive Guide"),
            arguments(SAGA, "Saga, Vol. 01"),
            arguments(EAT_PRAY_LOVE, "Eat Pray Love Volume One"),
            arguments("Saga Vol. 01: Chapter One", "Saga, Volume 1"),
            arguments(DUNE, "Dune\u2014A Novel"),
            arguments(DUNE, "Dune\u2013A Novel"),
            arguments(DUNE, "Dune\u2122"));
    }

    @ParameterizedTest(name = "{0} with {1}")
    @MethodSource("sameBookTitles")
    void shouldMatchSameBookTitles(final String seed, final String hit) {
        assertThat(TextMatch.sameBookTitle(seed, hit)).isTrue();
        assertThat(TextMatch.sameBookTitle(hit, seed)).isTrue();
    }

    static Stream<Arguments> differentBookTitles() {
        return Stream.of(
            arguments(DUNE, "The Art of Dune"),
            arguments(DUNE, DUNE_MESSIAH),
            arguments("Star Wars: Heir to the Empire", "Star Wars: Thrawn"),
            arguments(DUNE, NEUROMANCER),
            arguments("Le Petit Prince", "The Little Prince"),
            arguments(FULLMETAL, "Fullmetal Alchemist, Vol. 2"),
            arguments("Бvol", "Vol"),
            arguments("Spider-Man", "Man"),
            arguments("Red Volcano", "Red"),
            arguments("Saga, Vol. 101", "Saga, Vol. 11"),
            arguments("Saga, Vol. 0", "Saga, Vol."),
            arguments("From the Wizarding Archive (Volume 1)", "From the Wizarding Archive (Volume 2)"),
            arguments("Diaries, 1969\u20131976", "1976"),
            arguments("Area 51\u2014The Story", "The Story"),
            arguments("Book\u20141984", "1984"),
            arguments(NEUROMANCER, NO_WORDS),
            arguments(NO_WORDS, NO_WORDS));
    }

    @ParameterizedTest(name = "{0} with {1}")
    @MethodSource("differentBookTitles")
    void shouldNotMatchDifferentBookTitles(final String seed, final String hit) {
        assertThat(TextMatch.sameBookTitle(seed, hit)).isFalse();
        assertThat(TextMatch.sameBookTitle(hit, seed)).isFalse();
    }
}

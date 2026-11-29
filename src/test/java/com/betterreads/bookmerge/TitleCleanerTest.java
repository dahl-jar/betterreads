package com.betterreads.bookmerge;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TitleCleanerTest {

    @ParameterizedTest(name = "\"{0}\" cleans to \"{1}\"")
    @CsvSource({
        "'Watchmen (2019 Edition)',                         'Watchmen'",
        "'The Eye of the World (The Wheel of Time, Book 1)', 'The Eye of the World'",
        "'Dune (Book 1)',                                    'Dune'",
        "'The Great Hunt (The Wheel of Time Book 2)',        'The Great Hunt'",
        "'Sandman (Deluxe Edition)',                         'Sandman'",
        "'The Hobbit: Illustrated Edition',                  'The Hobbit'",
        "'The Sandman: The Deluxe Edition Book Three',       'The Sandman: Book Three'",
        "'The Sandman: The Deluxe Edition, Book One',        'The Sandman: Book One'",
        "'Rhythm of War Part One',                           'Rhythm of War'",
        "'The Way of Kings, Part 1',                         'The Way of Kings'",
        "'30 Days of Night Movie Novelization',                  '30 Days of Night'",
        "'30 Days of Night: Official Novelization of The Film',  '30 Days of Night'",
        "'30 days of night : a novelization',                    '30 days of night'",
        "'Alien Official Novelization',                          'Alien'",
        "'The Wheel of Time Book 5',                                'The Wheel of Time Book 5'",
        "'The Lord of the Rings (The Fellowship of the Ring)', 'The Lord of the Rings (The Fellowship of the Ring)'",
        "'Dune: Messiah',                                           'Dune: Messiah'",
        "'The Art of Novelization',                                 'The Art of Novelization'",
        "'  Watchmen (2019 Edition)',                               'Watchmen'"
    })
    void shouldStripEditionTag(final String raw, final String expected) {
        assertThat(TitleCleaner.clean(raw)).isEqualTo(expected);
    }
}

package com.betterreads.booksource;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SingleBookFilterTest {

    @ParameterizedTest(name = "\"{0}\" is a single book: {1}")
    @CsvSource({
        "'The Wheel of Time (Boxed Set #1)', false",
        "'The Wheel of Time, Books 1-4', false",
        "'The Complete Wheel of Time Series Set', false",
        "'The Sandman Volumes 1-10 Box', false",
        "'The Eye of the World (part 1/2)', false",
        "'The Way of Kings, Part 1', false",
        "'Rhythm of War Part One', false",
        "'The Stand: Part Two', false",
        "'1984 (adaptation)', false",
        "'Pride and Prejudice [adaptation]', false",
        "'Animal Farm / Nineteen Eighty-Four', false",
        "'SparkNotes for 1984', false",
        "'Spark Notes Animal Farm', false",
        "'CliffsNotes on Huxley''s Brave New World', false",
        "'Brave New World: A Study Guide', false",
        "'Summary of Dune', false",
        "'Analysis of Fahrenheit 451', false",
        "'The Eye of the World', true",
        "'A Crown of Swords (The Wheel of Time, Book 7)', true",
        "'New Spring', true",
        "'The Great Hunt', true",
        "'Pride and Prejudice', true",
        "'Crime and Punishment', true",
        "'Sense and Sensibility', true",
        "'Brave New World Revisited', true",
        "'Notes from Underground', true"
    })
    @DisplayName("collections, splits, adaptations and study aids are rejected while single novels are kept")
    void shouldKeepOnlySingleBooks(final String title, final boolean expected) {
        assertThat(SingleBookFilter.isSingleBook(title)).isEqualTo(expected);
    }
}

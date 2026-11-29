package com.betterreads.features.coverimages;

import static com.betterreads.features.coverimages.CoverImageFixtures.gray;
import static com.betterreads.features.coverimages.CoverImageFixtures.patterned;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class CoverCheckTest {

    private static final int MIN_WIDTH = 300;

    private static final int COVER_HEIGHT = 450;

    private static final int NARROW_WIDTH = 299;

    private static final int SHORT_HEIGHT = 398;

    private static final int UNIFORM_WIDTH = 600;

    private static final int UNIFORM_HEIGHT = 900;

    private static final int FAINT_BASE = 128;

    private static final int FAINT_STEP = 2;

    private final CoverCheck check = new CoverCheck();

    static Stream<Arguments> images() {
        return Stream.of(
            arguments("a cover at the minimum width passes", patterned(MIN_WIDTH, COVER_HEIGHT), true),
            arguments("an image below the minimum width is dropped", patterned(NARROW_WIDTH, COVER_HEIGHT), false),
            arguments("an image wider than a cover is dropped", patterned(MIN_WIDTH, SHORT_HEIGHT), false),
            arguments("a nearly uniform image is dropped",
                gray(UNIFORM_WIDTH, UNIFORM_HEIGHT, (x, y) -> FAINT_BASE + (x + y) % 2 * FAINT_STEP), false));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("images")
    void shouldPassACoverAtTheMinimumWidth(final String row, final byte[] image, final boolean expected) {
        final boolean passes = check.passes(image);

        assertThat(passes).as(row).isEqualTo(expected);
    }
}

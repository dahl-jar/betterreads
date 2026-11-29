package com.betterreads.features.coverimages;

import static com.betterreads.features.coverimages.CoverImageFixtures.patterned;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CoverWrongImageTest {

    private final CoverCheck check = new CoverCheck();

    @Test
    void shouldKeepASmallCoverShapedImage() {
        final byte[] thumbnail = patterned(128, 192);

        final boolean wrong = check.isWrongImage(thumbnail);

        assertThat(wrong).isFalse();
        final byte[] photo = patterned(200, 150);
        assertThat(check.isWrongImage(photo)).isTrue();
        assertThat(check.isWrongImage(CoverImageFixtures.notImage())).isTrue();
    }
}

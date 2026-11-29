package com.betterreads.features.coverimages;

import static com.betterreads.features.coverimages.CoverImageFixtures.blank;
import static org.assertj.core.api.Assertions.assertThat;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Optional;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CoverImageProcessorTest {

    private static final int LARGE_WIDTH = 1600;

    private static final int LARGE_HEIGHT = 400;

    private static final int RESIZED_HEIGHT = 200;

    private static final int SMALL_DIMENSION = 200;

    private static final byte[] JPEG_MAGIC = {(byte) 0xFF, (byte) 0xD8};

    private final CoverImageProcessor processor = new CoverImageProcessor();

    @Test
    @DisplayName("should re-encode an oversized image as jpeg at the max dimension and keep a small image's size")
    void shouldResizeImageWhenOversized() {
        final byte[] large = blank(LARGE_WIDTH, LARGE_HEIGHT);

        final Optional<byte[]> jpeg = processor.toCleanJpeg(large);

        final byte[] bytes = jpeg.orElseThrow();
        final BufferedImage decoded = read(bytes);
        assertThat(bytes).startsWith(JPEG_MAGIC);
        assertThat(decoded.getWidth()).isEqualTo(CoverImageProcessor.MAX_DIMENSION);
        assertThat(decoded.getHeight()).isEqualTo(RESIZED_HEIGHT);

        final byte[] small = blank(SMALL_DIMENSION, SMALL_DIMENSION);

        final Optional<byte[]> smallJpeg = processor.toCleanJpeg(small);

        assertThat(smallJpeg).isPresent();
        assertThat(read(smallJpeg.orElseThrow()).getWidth()).isEqualTo(SMALL_DIMENSION);
    }

    private static BufferedImage read(final byte[] bytes) {
        try {
            return ImageIO.read(new ByteArrayInputStream(bytes));
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}

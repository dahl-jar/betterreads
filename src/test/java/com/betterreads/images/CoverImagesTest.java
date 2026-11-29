package com.betterreads.images;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CoverImagesTest {

    private static final String KEY = "OL1W";

    private static final String SOURCE_URL = "https://covers.example.org/1.jpg";

    private static final String API_BASE = "https://api.example.com";

    private static final String EXPECTED_URL =
        API_BASE + "/api/v1/images/covers/OL1W?v=42c20f168db74a551500d39f8dde133b";

    private final CoverImages coverImages = new CoverImages(new ImageProperties(API_BASE));

    @Test
    @DisplayName("should build the absolute image endpoint url with a version token when a book has a cover")
    void shouldBuildImageUrlWhenBookHasCover() {
        assertThat(coverImages.servedUrl(KEY, SOURCE_URL)).isEqualTo(EXPECTED_URL);
        assertThat(coverImages.servedUrl(KEY, "https://covers.example.org/2.jpg")).isNotEqualTo(EXPECTED_URL);
    }
}

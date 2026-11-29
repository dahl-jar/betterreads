package com.betterreads.clients.googlebooks;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GoogleBooksPropertiesTest {

    private static final String BASE_URL = "https://www.googleapis.com/books/v1";

    private static final int CONNECT_TIMEOUT = 5_000;

    private static final int READ_TIMEOUT = 10_000;

    @Test
    @DisplayName("should trim surrounding whitespace and newlines from the API key")
    void shouldTrimApiKeyWhenItHasSurroundingWhitespace() {
        final GoogleBooksProperties properties = new GoogleBooksProperties(
            BASE_URL, "AIzaSyExampleKey\n", CONNECT_TIMEOUT, READ_TIMEOUT);

        assertThat(properties.apiKey()).isEqualTo("AIzaSyExampleKey");
    }
}

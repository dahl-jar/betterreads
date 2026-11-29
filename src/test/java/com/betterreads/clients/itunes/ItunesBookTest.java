package com.betterreads.clients.itunes;

import static com.betterreads.clients.itunes.ItunesSearchJson.ARTWORK;
import static com.betterreads.clients.itunes.ItunesSearchJson.STORE;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;

import org.junit.jupiter.api.Test;

class ItunesBookTest {

    @Test
    void shouldRejectAStoreLinkFromALookAlikeHost() {
        final Optional<ItunesBook> book = ItunesBook.of(ARTWORK, "https://books.apple.com.example.test/us/book/id1");

        assertThat(book).isEmpty();
        assertThat(ItunesBook.of("https://evilmzstatic.com/3000x3000bb.jpg", STORE)).isEmpty();
        assertThat(ItunesBook.of(ARTWORK, "http://books.apple.com/us/book/id1")).isEmpty();
    }
}

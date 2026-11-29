package com.betterreads.clients.websearch;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;

import com.betterreads.clients.WireMockFixture;
import com.betterreads.clients.http.PublicUrlGuard;
import com.betterreads.clients.http.UrlGuards;
import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class SourcePageFetcherWireMockTest extends WireMockFixture {

    private static final String HOST = "localhost";

    private static final String PAGE_PATH = "/book/red-rising";

    private static final String OTHER_PATH = "/book/elsewhere";

    private static final String LOCATION = "Location";

    private static final String HTTPS = "https";

    private static final int MAX_BYTES = 4096;

    private static final int HTTP_OK = 200;

    private static final int HTTP_FOUND = 302;

    private static final String BLURB = "Darrow is a Red.";

    private static final String PARAGRAPH = "<p>" + BLURB + "</p>";

    private static final String OTHER_HOST = "http://127.0.0.1:";

    private static final List<String> ANY_SCHEME = List.of("http", HTTPS);

    private final SourcePageFetcher fetcher = build(true, ANY_SCHEME, WebSearchSamples.PAGE_TIMEOUT_MS);

    private static SourcePageFetcher build(final boolean guardAllows, final List<String> schemes, final int timeout) {
        return build(UrlGuards.allowing(guardAllows), schemes, timeout);
    }

    private static SourcePageFetcher build(final PublicUrlGuard guard, final List<String> schemes, final int timeout) {
        final WebSearchProperties properties = WebSearchSamples.pages(HOST, MAX_BYTES, schemes, timeout);
        return new SourcePageFetcher(new SourcePageWebClientConfig(properties, guard).sourcePageWebClient(),
            guard, properties);
    }

    private static ResponseDefinitionBuilder html(final String body) {
        return aResponse().withStatus(HTTP_OK).withHeader("Content-Type", "text/html; charset=utf-8").withBody(body);
    }

    private static void stubPage(final String body) {
        WIREMOCK.stubFor(get(urlPathEqualTo(PAGE_PATH)).willReturn(html(body)));
    }

    private static void stubRedirect(final String from, final String location) {
        WIREMOCK.stubFor(get(urlPathEqualTo(from)).willReturn(aResponse().withStatus(HTTP_FOUND)
            .withHeader(LOCATION, location)));
    }

    @Nested
    class Refusals {

        @Test
        void shouldRefuseAHostOffTheAllowlist() {
            stubPage(PARAGRAPH);

            stubRedirect(OTHER_PATH, OTHER_HOST + WIREMOCK.port() + PAGE_PATH);

            final Optional<String> text = fetcher.text(OTHER_HOST + WIREMOCK.port() + PAGE_PATH);
            final Optional<String> redirected = fetcher.text(baseUrl() + OTHER_PATH);

            assertThat(text).isEmpty();
            assertThat(redirected).isEmpty();
        }

        @Test
        void shouldRefuseAUrlTheGuardRejects() {
            stubPage(PARAGRAPH);
            final SourcePageFetcher guarded = build(false, ANY_SCHEME, WebSearchSamples.PAGE_TIMEOUT_MS);
            final SourcePageFetcher httpsOnly = build(true, List.of(HTTPS), WebSearchSamples.PAGE_TIMEOUT_MS);

            final Optional<String> guardedText = guarded.text(baseUrl() + PAGE_PATH);
            final Optional<String> plainHttpText = httpsOnly.text(baseUrl() + PAGE_PATH);

            assertThat(guardedText).isEmpty();
            assertThat(plainHttpText).isEmpty();
            WIREMOCK.verify(0, getRequestedFor(anyUrl()));
        }

        @Test
        void shouldRefuseAHostThatResolvesPrivateAtConnect() {
            stubPage(PARAGRAPH);
            final SourcePageFetcher rebound =
                build(UrlGuards.checkingOnlyAtConnect(), ANY_SCHEME, WebSearchSamples.PAGE_TIMEOUT_MS);

            final Optional<String> text = rebound.text(baseUrl() + PAGE_PATH);

            assertThat(text).isEmpty();
            WIREMOCK.verify(0, getRequestedFor(anyUrl()));
        }
    }

    @Nested
    class Responses {

        @Test
        void shouldReturnTheHeadingAndTheFinalUrl() {
            stubRedirect(PAGE_PATH, OTHER_PATH);
            WIREMOCK.stubFor(get(urlPathEqualTo(OTHER_PATH)).willReturn(html(
                "<html><head><title>Red Rising | Publisher</title></head><body><h1>Red Rising</h1>"
                    + "<p>Darrow is a <b>Red</b>.</p></body></html>")));

            final Optional<SourcePage> page = fetcher.page(baseUrl() + PAGE_PATH);

            assertThat(page).get().extracting(SourcePage::url).isEqualTo(baseUrl() + OTHER_PATH);
            assertThat(page).get().extracting(SourcePage::heading).isEqualTo("Red Rising | Publisher Red Rising");
            assertThat(page).get().extracting(SourcePage::text).asString().contains(BLURB);
        }
    }
}

package com.betterreads.clients.wikipedia;

import com.betterreads.booksource.DescriptionLookup;
import com.betterreads.clients.wikidata.WikidataApi;
import com.betterreads.clients.wikidata.WikidataProperties;
import com.betterreads.clients.wikidata.WikidataWebClientConfig;
import com.betterreads.clients.wikidata.WikidataWireMock;
import static com.betterreads.clients.wikidata.WikidataEntityJson.FIXTURE_QID;
import static com.betterreads.clients.wikidata.WikidataEntityJson.entity;
import static com.betterreads.clients.wikipedia.PageSummaryJson.pageSummary;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(
    classes = {
        WikidataWebClientConfig.class,
        WikipediaWebClientConfig.class,
        WikidataApi.class,
        WikipediaApi.class,
        WikipediaDescriptionSource.class
    },
    properties = "spring.main.web-application-type=none"
)
@EnableConfigurationProperties({WikidataProperties.class, WikipediaProperties.class})
class WikipediaDescriptionSourceWireMockTest extends WikidataWireMock {

    private static final String ISBN = "9780441013593";

    private static final String TITLE = "Dune";

    private static final String AUTHOR = "Frank Herbert";

    private static final String SUMMARY_PATH = "/api/rest_v1/page/summary/Dune_(novel)";

    @Autowired
    private WikipediaDescriptionSource source;

    @DynamicPropertySource
    static void wireProperties(final DynamicPropertyRegistry registry) {
        registerSource(registry, "wikipedia", "");
    }

    @Nested
    @DisplayName("fetch")
    class Fetch {

        @Test
        @DisplayName("should resolve the enwiki sitelink and return the summary extract")
        void shouldReturnExtractWhenSitelinkResolves() {
            stubEntity(entity());
            stubSummary(pageSummary());

            final Optional<String> description = source.fetch(lookup(FIXTURE_QID));

            assertThat(description).contains(PageSummaryJson.EXTRACT);

            stubSummary(pageSummary().asDisambiguation("Dune may refer to:"));

            final Optional<String> disambiguation = source.fetch(lookup(FIXTURE_QID));

            assertThat(disambiguation).isEmpty();
        }
    }

    private static DescriptionLookup lookup(final @Nullable String qid) {
        return new DescriptionLookup(qid, ISBN, TITLE, AUTHOR, null, null);
    }

    private static void stubSummary(final PageSummaryJson summary) {
        WIREMOCK.stubFor(get(urlPathEqualTo(SUMMARY_PATH)).willReturn(okJson(summary.toString())));
    }
}

package com.betterreads.clients.loc;

import com.betterreads.booksource.SourceBook;
import static com.betterreads.clients.loc.LocRecords.DUNE_ISBN;
import static com.betterreads.clients.loc.LocRecords.sruResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;

import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.matching.RequestPatternBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(
    classes = {
        LocWebClientConfig.class,
        LocSru.class,
        LocClientImpl.class,
        LocMapper.class
    },
    properties = "spring.main.web-application-type=none"
)
@EnableConfigurationProperties(LocProperties.class)
class LocClientWireMockTest extends LocWireMock {

    private static final String JORDAN = "Robert Jordan";

    @Autowired
    private LocClientImpl client;

    private static LocRecords eyeOfTheWorld() {
        return sruResponse().withNonSort("The ").withTitle("eye of the world").withPrimaryNamePart("Jordan, Robert.");
    }

    @Nested
    @DisplayName("fetchByIsbn")
    class FetchByIsbn {

        @Test
        @DisplayName("should query the bath.isbn index")
        void shouldQueryIsbnIndexWhenLookingUpByIsbn() {
            stubSru(sruResponse());

            final Optional<SourceBook> result = client.fetchByIsbn(DUNE_ISBN);

            assertThat(result).isPresent();
            WIREMOCK.verify(sruQueryContaining("bath.isbn=" + DUNE_ISBN));
        }
    }

    @Nested
    @DisplayName("fetchByTitleAuthor")
    class FetchByTitleAuthor {

        @Test
        @DisplayName("should send braces literally")
        void shouldSendBracesLiterally() {
            stubSru(sruResponse());

            client.fetchByTitleAuthor("{x}", JORDAN);

            WIREMOCK.verify(sruQueryContaining("bath.title=\"{x}\""));

            client.fetchByTitleAuthor("Du\"ne", "Herbert");

            WIREMOCK.verify(sruQueryContaining("bath.title=\"Dune\""));
        }

        @Test
        @DisplayName("should reject a record for a different work that shares the query's keywords")
        void shouldRejectRecordWhenWorkDiffersButKeywordsMatch() {
            stubSru(eyeOfTheWorld());

            final Optional<SourceBook> result = client.fetchByTitleAuthor(
                "The World of Robert Jordan's The Wheel of Time", JORDAN);

            assertThat(result).isEmpty();

            final String isbn13 = "9780312850098";
            stubSru(eyeOfTheWorld().withIsbns("0312850093 :", isbn13));

            assertThat(client.fetchByTitleAuthor("The Eye of the World", JORDAN))
                .isPresent()
                .get()
                .satisfies(book -> assertThat(book.isbn13()).isEqualTo(isbn13));
        }
    }

    private static RequestPatternBuilder sruQueryContaining(final String cql) {
        return WireMock.getRequestedFor(urlPathEqualTo(SRU_PATH))
            .withQueryParam("query", WireMock.containing(cql));
    }
}

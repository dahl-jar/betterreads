package com.betterreads.clients.wikidata;

import com.betterreads.booksource.SourceBook;
import static com.betterreads.clients.wikidata.WikidataEntityJson.FIXTURE_QID;
import static com.betterreads.clients.wikidata.WikidataEntityJson.entity;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class WikidataMapperTest {

    private static final String DUNE = "Dune";
    private static final String SCI_FI = "science fiction";
    private static final String NEBULA = "Nebula Award for Best Novel";
    private static final String HUGO = "Hugo Award for Best Novel";
    private static final String SEIUN = "Seiun Award for Best Translated Long Work";
    private static final int DUNE_YEAR = 1965;

    private static final Map<String, String> LABELS = Map.ofEntries(
        Map.entry("Q6095696", DUNE),
        Map.entry("Q905770", "soft science fiction"),
        Map.entry("Q2630193", "planetary romance"),
        Map.entry("Q944250", "social science fiction"),
        Map.entry("Q24925", SCI_FI),
        Map.entry("Q21802675", "adventure fiction"),
        Map.entry("Q266012", NEBULA),
        Map.entry("Q255032", HUGO),
        Map.entry("Q27496509", SEIUN));

    private static final WikidataMapper MAPPER = new WikidataMapper();

    private static SourceBook map(final WikidataEntityJson entity) {
        final Optional<SourceBook> mapped = MAPPER.toSourceBook(entity.node(), FIXTURE_QID, LABELS::get);
        return mapped.orElseThrow();
    }

    @Nested
    class FullEntity {

        @Test
        void shouldReadIdentifiersAndYearWhenEntityComplete() {
            final SourceBook book = map(entity());

            assertThat(book.wikidataQid()).isEqualTo(FIXTURE_QID);
            assertThat(book.openLibraryWorkKey()).isEqualTo("OL893527W");
            assertThat(book.locLccn()).isEqualTo("no2006084758");
            assertThat(book.publicationYear()).isEqualTo(DUNE_YEAR);
            assertThat(book.rawSubjects()).containsExactlyInAnyOrder(SCI_FI, "romance", "fiction");
            assertThat(book.seriesName()).isEqualTo(DUNE);
            assertThat(book.seriesPosition()).isEqualTo(1);
            assertThat(book.awards()).containsExactlyInAnyOrder(NEBULA, HUGO, SEIUN);
        }
    }

    @Nested
    class WithPreferredPublicationDate {

        private static final int PREFERRED_YEAR = 1966;

        @Test
        void shouldReadTheYearFromThePreferredClaimOverAnEarlierOne() {
            final SourceBook preferred = map(entity().withPreferredPublicationDate("+1966-00-00T00:00:00Z"));
            final SourceBook fourDigits = map(entity().withPreferredPublicationDate("+1965"));
            final SourceBook threeDigits = map(entity().withPreferredPublicationDate("+196"));

            assertThat(preferred.publicationYear()).isEqualTo(PREFERRED_YEAR);
            assertThat(fourDigits.publicationYear()).isEqualTo(DUNE_YEAR);
            assertThat(threeDigits.publicationYear()).isNull();
        }
    }
}

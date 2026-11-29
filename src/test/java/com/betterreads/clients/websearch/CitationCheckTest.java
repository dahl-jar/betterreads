package com.betterreads.clients.websearch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import com.betterreads.book.FieldEvidence;
import com.betterreads.book.VerifiedField;
import com.betterreads.book.VerifiedMetadata;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.IntNode;
import tools.jackson.databind.node.StringNode;

class CitationCheckTest {

    private static final JsonMapper JSON = new JsonMapper();

    private static final String SOURCE = MetadataJson.SOURCE;

    private static final int YEAR = MetadataJson.YEAR;

    private static final String YEAR_QUOTE = "first published in 2014 by Del Rey";

    private static final String KEPT_QUOTE = "toils beneath the surface of Mars";

    private static final String PAGE_BLURB = "Darrow’s people are slaves. He joins a rebellion, "
        + "infiltrates the ruling Golds and fights to free Mars from their rule.";

    private static final String HEADING = "Red Rising by Pierce Brown";

    private static final String SIBLING = "Golden Son (Red Rising Saga #2) by Pierce Brown";

    private static final String BLURB_START = "Darrow's people";

    private static final String BLURB_END = "from their rule.";

    private static final String OFF_TOPIC = "Menu. Sign in. The best books of the year.";

    private static final String OFF_TOPIC_QUOTE = "the best books";

    private static final int REVIEW_LINES = 150;

    private static final int YEAR_PREFIX = 201;

    private static final int NEGATIVE_YEAR = -50;

    private static final double HALF_STEP = 1.5;

    private static final String NOTES = "Notes. ";

    private static final String FABRICATED = "Fabricated Title";

    private static final String LAST_LINE = "The end.";

    private static final String READERS = "Readers loved it. ";

    private static final int LAST_IN_RANGE = 5;

    private static final String RANGE_QUOTE = "Red Rising Saga books 2-5";

    private static final String NO_DESCRIPTION = "Red Rising has no publisher description";

    private static final String SEARCH = "https://www.goodreads.com/search?q=Fabricated+Title";

    private static final String RESULTS = "Results for " + FABRICATED;

    private static final String ISBN10_QUOTE = "ISBN 0-345-53978-8";

    private static final String A_NOVEL = "Red Rising, a novel";

    private static final String ELLIPSIS = "...";

    private static final String NOT_THERE = "Red Rising is a science fiction novel.";

    private static final String GOLDEN_SON_QUOTE = "Golden Son by Pierce Brown";

    private static final String AUTHOR_SEARCH = "https://www.goodreads.com/search?q=Pierce+Brown";

    private static final String AUTHOR_QUOTE = "Written by Pierce Brown";

    private static final String WIKI_ECHO = "https://en.wikipedia.org/w/index.php?search=Darrow%27s+people";

    private static final String OTHER_QUOTE = "a Red who joins the Sons of Ares";

    private final SourcePageFetcher fetcher = mock(SourcePageFetcher.class);

    private final CitationCheck check = new CitationCheck(fetcher);

    private final MetadataCheckRequest book = MetadataJson.request(MetadataJson.BOOK_ID);

    private void givenPage(final String text) {
        givenPage(text, text);
    }

    private void givenPage(final String heading, final String text) {
        when(fetcher.page(anyString()))
            .thenReturn(Optional.of(new SourcePage(SOURCE, heading, text)));
    }

    private static FieldVerdict verdict(final CheckedField field, final JsonNode value, final String quote) {
        return new FieldVerdict(field, VerdictStatus.CORRECTED, value, quote, SOURCE);
    }

    private static FieldVerdict yearVerdict(final VerdictStatus status, final String quote) {
        return new FieldVerdict(CheckedField.YEAR, status, IntNode.valueOf(YEAR), quote, SOURCE);
    }

    private static DescriptionVerdict description(
        final DescriptionStatus status, final String start, final String end, final String quote) {
        return new DescriptionVerdict(status, SOURCE, start, end, quote);
    }

    private CheckedBook verifyField(final FieldVerdict verdict) {
        return check.verify(new FieldVerdicts(List.of(verdict), DescriptionVerdict.NONE, Map.of(),
            JSON.createObjectNode()), MetadataJson.request(MetadataJson.BOOK_ID));
    }

    private CheckedBook verifyDescription(final DescriptionVerdict description) {
        return check.verify(new FieldVerdicts(List.of(), description, Map.of(), JSON.createObjectNode()), book);
    }

    private static JsonNode series(final String name, final double number) {
        return JSON.createObjectNode().put("name", name).put("number", number);
    }

    private static JsonNode names(final String... names) {
        return JSON.valueToTree(List.of(names));
    }

    record FieldCase(FieldVerdict verdict, @Nullable SourcePage page, FieldOutcome outcome) {
    }

    record CutCase(SourcePage page, DescriptionVerdict verdict, FieldOutcome outcome) {
    }

    @Nested
    class Fields {

        @ParameterizedTest
        @MethodSource("com.betterreads.clients.websearch.CitationCheckTest#absentValues")
        void shouldRejectAValueAbsentFromItsQuote(final FieldCase rejected) {
            when(fetcher.page(rejected.verdict().source())).thenReturn(Optional.ofNullable(rejected.page()));

            final CheckedBook checked = verifyField(rejected.verdict());

            assertThat(checked.outcomes()).containsEntry(rejected.verdict().field().key(), rejected.outcome());
        }
    }

    @Nested
    class Clears {

        @Test
        void shouldNotClearASeriesWithAQuoteAboutAnotherBook() {
            givenPage(OFF_TOPIC + " " + SIBLING);
            final VerifiedMetadata offTopic = clearSeries(OFF_TOPIC_QUOTE);

            final VerifiedMetadata sibling = clearSeries(SIBLING);

            assertThat(offTopic.seriesCleared()).isFalse();
            assertThat(sibling.seriesCleared()).isFalse();
        }

        @Test
        void shouldNotClearADescriptionWithAQuoteAboutAnotherBook() {
            givenPage(HEADING, OFF_TOPIC);

            final CheckedBook offTopic = verifyDescription(
                description(DescriptionStatus.CLEAR, "", "", OFF_TOPIC_QUOTE));
            final CheckedBook offThePage = verifyDescription(
                description(DescriptionStatus.CLEAR, "", "", NO_DESCRIPTION));

            assertThat(offTopic.outcomes())
                .containsEntry(MetadataJson.DESCRIPTION_FIELD, FieldOutcome.VALUE_NOT_IN_QUOTE);
            assertThat(offTopic.metadata().descriptionCleared()).isFalse();
            assertThat(offThePage.outcomes())
                .containsEntry(MetadataJson.DESCRIPTION_FIELD, FieldOutcome.QUOTE_NOT_ON_PAGE);
        }

        private VerifiedMetadata clearSeries(final String quote) {
            final FieldVerdict clear = new FieldVerdict(
                CheckedField.SERIES, VerdictStatus.CLEAR, series("", 0), quote, SOURCE);
            return verifyField(clear).metadata();
        }
    }

    @Nested
    class Cuts {

        @Test
        void shouldStoreTheCutDescriptionAndNotTheModelText() {
            givenPage(HEADING, PAGE_BLURB + " Other books by Pierce Brown.");

            final CheckedBook checked = verifyDescription(
                description(DescriptionStatus.REPLACE, BLURB_START, BLURB_END, BLURB_START));

            assertThat(checked.outcomes()).containsEntry(MetadataJson.DESCRIPTION_FIELD, FieldOutcome.ACCEPTED);
            assertThat(checked.metadata().description()).isEqualTo(PAGE_BLURB);
            assertThat(checked.metadata().evidence())
                .containsEntry(VerifiedField.DESCRIPTION, new FieldEvidence(SOURCE, BLURB_START + " ... " + BLURB_END));
        }

        @ParameterizedTest
        @MethodSource("com.betterreads.clients.websearch.CitationCheckTest#rejectedCuts")
        void shouldRejectACutFromAPageAboutAnotherBook(final CutCase rejected) {
            when(fetcher.page(rejected.verdict().source())).thenReturn(Optional.of(rejected.page()));

            final CheckedBook checked = verifyDescription(rejected.verdict());

            assertThat(checked.outcomes()).containsEntry(MetadataJson.DESCRIPTION_FIELD, rejected.outcome());
        }
    }

    private static FieldCase absent(final FieldVerdict verdict) {
        return new FieldCase(verdict, new SourcePage(SOURCE, HEADING, NOTES + verdict.quote() + "."),
            FieldOutcome.VALUE_NOT_IN_QUOTE);
    }

    static Stream<FieldCase> absentValues() {
        return Stream.of(
            absent(verdict(CheckedField.TITLE, StringNode.valueOf("Golden Son"), A_NOVEL)),
            absent(verdict(CheckedField.TITLE, StringNode.valueOf(ELLIPSIS), ELLIPSIS)),
            absent(verdict(CheckedField.AUTHORS, names("Mallory Brown"), "By Pierce Brown")),
            absent(verdict(CheckedField.YEAR, IntNode.valueOf(YEAR_PREFIX), YEAR_QUOTE)),
            absent(verdict(CheckedField.YEAR, IntNode.valueOf(NEGATIVE_YEAR), "Over 50 translations")),
            absent(verdict(CheckedField.ISBN, StringNode.valueOf(MetadataJson.ISBN), "ISBN 9780345539793")),
            absent(verdict(CheckedField.SERIES, series("Golden Saga", 1), "Book 1 of the Red Rising Saga")),
            absent(verdict(CheckedField.SERIES, series(MetadataJson.SERIES, 2), "Book 12 of the Red Rising Saga")),
            absent(verdict(CheckedField.SERIES, series(MetadataJson.SERIES, HALF_STEP),
                "Red Rising Saga books 1-5")),
            absent(verdict(CheckedField.SERIES, series(MetadataJson.SERIES, 2), RANGE_QUOTE)),
            absent(verdict(CheckedField.SERIES, series(MetadataJson.SERIES, LAST_IN_RANGE), RANGE_QUOTE)),
            absent(verdict(CheckedField.YEAR, IntNode.valueOf(-NEGATIVE_YEAR), "first told in -50")),
            new FieldCase(yearVerdict(VerdictStatus.CORRECTED, YEAR_QUOTE),
                new SourcePage(SOURCE, NOT_THERE, NOT_THERE), FieldOutcome.QUOTE_NOT_ON_PAGE),
            new FieldCase(yearVerdict(VerdictStatus.CORRECTED, YEAR_QUOTE), null, FieldOutcome.PAGE_UNREACHABLE),
            new FieldCase(verdict(CheckedField.ISBN, StringNode.valueOf(MetadataJson.ISBN), ISBN10_QUOTE),
                new SourcePage(SOURCE, SIBLING, NOTES + ISBN10_QUOTE + "."), FieldOutcome.TITLE_NOT_ON_PAGE),
            new FieldCase(verdict(CheckedField.TITLE, StringNode.valueOf(MetadataJson.GOLDEN_SON), GOLDEN_SON_QUOTE),
                new SourcePage(SOURCE, SIBLING, GOLDEN_SON_QUOTE), FieldOutcome.TITLE_SOURCE_WITHOUT_ISBN),
            new FieldCase(new FieldVerdict(CheckedField.TITLE, VerdictStatus.CORRECTED,
                    StringNode.valueOf(FABRICATED), RESULTS, SEARCH),
                new SourcePage(SEARCH, FABRICATED, RESULTS), FieldOutcome.QUOTE_IN_URL),
            new FieldCase(new FieldVerdict(CheckedField.AUTHORS, VerdictStatus.CONFIRMED,
                    names(MetadataJson.AUTHOR), AUTHOR_QUOTE, AUTHOR_SEARCH),
                new SourcePage(AUTHOR_SEARCH, HEADING, AUTHOR_QUOTE), FieldOutcome.QUOTE_IN_URL));
    }

    static Stream<CutCase> rejectedCuts() {
        final DescriptionVerdict blurb = description(DescriptionStatus.REPLACE, BLURB_START, BLURB_END, "");
        return Stream.of(
            new CutCase(new SourcePage(SOURCE, "Menu", PAGE_BLURB), blurb, FieldOutcome.TITLE_NOT_ON_PAGE),
            new CutCase(new SourcePage(SOURCE, SIBLING, PAGE_BLURB), blurb, FieldOutcome.TITLE_NOT_ON_PAGE),
            new CutCase(new SourcePage(WIKI_ECHO, HEADING, PAGE_BLURB),
                new DescriptionVerdict(DescriptionStatus.REPLACE, WIKI_ECHO, BLURB_START, BLURB_END, ""),
                FieldOutcome.QUOTE_IN_URL),
            new CutCase(new SourcePage(SOURCE, HEADING, PAGE_BLURB + " Reviews. " + READERS.repeat(REVIEW_LINES)
                    + LAST_LINE),
                description(DescriptionStatus.REPLACE, BLURB_START, LAST_LINE, ""), FieldOutcome.CUT_REJECTED),
            new CutCase(new SourcePage(SOURCE, HEADING, "For use in schools and libraries only. " + PAGE_BLURB),
                description(DescriptionStatus.REPLACE, "For use in schools", BLURB_END, ""),
                FieldOutcome.CUT_REJECTED),
            new CutCase(new SourcePage(SOURCE, HEADING, OTHER_QUOTE),
                description(DescriptionStatus.KEEP, "", "", OTHER_QUOTE), FieldOutcome.QUOTE_NOT_STORED),
            new CutCase(new SourcePage(SOURCE, HEADING, MetadataJson.DESCRIPTION),
                description(DescriptionStatus.KEEP, "", "", "the surface"), FieldOutcome.QUOTE_TOO_SHORT),
            new CutCase(new SourcePage(SOURCE, HEADING, "Menu."),
                description(DescriptionStatus.KEEP, "", "", KEPT_QUOTE), FieldOutcome.QUOTE_NOT_ON_PAGE));
    }
}

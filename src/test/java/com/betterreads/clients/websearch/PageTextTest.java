package com.betterreads.clients.websearch;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class PageTextTest {

    private static final String END_ANCHOR = "ends here.";

    private static final String PAGE = "Menu. Darrow’s  world \u2014 Mars burns. Other books by Pierce Brown";

    private static final String MARS_BURNS = "mars burns.";

    private static final String ELLIPSES = "Wait… then… Mars burns.";

    @Nested
    class Matches {

        @Test
        void shouldMatchAQuoteAcrossCurlyQuotesAndDashes() {
            final boolean curly = PageText.holds(PAGE, "Darrow's world - Mars burns.");
            final boolean collapsed = PageText.holds("Red   Rising\n\tis a NOVEL", "red rising is a novel");
            final boolean leading = PageText.holds("Mars burns tonight", "  Mars burns");
            final boolean accents = PageText.holds("A café on Mars", "a cafe on mars");
            final boolean ellipses = PageText.holds(ELLIPSES, "wait... then... mars");
            final boolean initials = PageText.hasWords("The Hobbit by J. R. R. Tolkien", "J.R.R. Tolkien");

            assertThat(curly).isTrue();
            assertThat(collapsed).isTrue();
            assertThat(leading).isTrue();
            assertThat(accents).isTrue();
            assertThat(ellipses).isTrue();
            assertThat(initials).isTrue();
        }

        @Test
        void shouldRejectAQuoteThatIsNotOnThePage() {
            final boolean held = PageText.holds(PAGE, "Darrow's world - Venus burns.");

            assertThat(held).isFalse();
        }
    }

    @Nested
    class Cuts {

        @Test
        void shouldCutTheOriginalTextBetweenAnchors() {
            final String repeated = "Intro. The start of it ends here. More text ends here.";
            final String ellipsed = "Menu. " + ELLIPSES + " Footer";

            final Optional<String> cut = PageText.cut(PAGE, "darrow's world", MARS_BURNS);
            final Optional<String> stopped = PageText.cut(repeated, "The start", END_ANCHOR);
            final Optional<String> acrossEllipsis = PageText.cut(ellipsed, "wait...", MARS_BURNS);

            assertThat(cut).contains("Darrow’s  world \u2014 Mars burns.");
            assertThat(stopped).contains("The start of it ends here.");
            assertThat(acrossEllipsis).contains(ELLIPSES);
        }
    }
}

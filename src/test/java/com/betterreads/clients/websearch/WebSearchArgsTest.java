package com.betterreads.clients.websearch;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;

class WebSearchArgsTest {

    private static final String SCHEMA = "{\"type\":\"object\"}";

    private static final String SEARCH = "WebSearch";

    private static final String COMIC_SITE = "viz.com";

    private static final WebSearchProperties PROPERTIES = WebSearchSamples.properties("claude", Duration.ofMinutes(5));

    @Test
    void shouldLockDownTools() {
        final List<String> argv = WebSearchArgs.argv(PROPERTIES, SCHEMA, WebSearchSamples.DOMAINS);
        final List<String> comicArgv = WebSearchArgs.argv(PROPERTIES, SCHEMA, List.of(COMIC_SITE));

        assertThat(argv)
            .containsSequence("--tools", "WebSearch,WebFetch")
            .containsSequence("--permission-mode", "dontAsk")
            .containsSequence("--setting-sources", "");
        assertThat(comicArgv.stream().filter(arg -> arg.startsWith("WebFetch(")))
            .containsExactly("WebFetch(domain:" + COMIC_SITE + ")");
        assertThat(argv.get(argv.indexOf("--settings") + 1))
            .contains("\"matcher\":\"" + SEARCH + "\"")
            .contains("node " + WebSearchSamples.HOOK_SCRIPT);
    }
}

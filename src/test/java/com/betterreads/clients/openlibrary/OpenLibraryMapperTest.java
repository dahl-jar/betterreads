package com.betterreads.clients.openlibrary;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.betterreads.booksource.SourceBook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class OpenLibraryMapperTest {

    private static final int FIXTURE_YEAR = 2014;

    private static final String ENGLISH = "eng";

    private static final String FRENCH = "fre";

    private static final String TITLE = "Red Rising";

    private static final String AUTHOR = "Pierce Brown";

    private static final String WORK_KEY = "/works/OL1W";

    private final OpenLibraryMapper mapper = new OpenLibraryMapper();

    @Nested
    @DisplayName("language")
    class Language {

        @Test
        void shouldPreferEnglishWhenMultipleLanguages() {
            final OpenLibrarySearchDoc withEnglish = languageDoc(List.of("spa", "tur", ENGLISH, "pol"));
            final OpenLibrarySearchDoc withoutEnglish = languageDoc(List.of(FRENCH, "deu"));

            final SourceBook english = mapper.toSourceBook(withEnglish, null);
            final SourceBook first = mapper.toSourceBook(withoutEnglish, null);

            assertThat(english).isNotNull().extracting(SourceBook::language).isEqualTo(ENGLISH);
            assertThat(first).isNotNull().extracting(SourceBook::language).isEqualTo(FRENCH);
        }

        private OpenLibrarySearchDoc languageDoc(final List<String> languages) {
            return new OpenLibrarySearchDoc(
                WORK_KEY, TITLE, null, List.of(AUTHOR), FIXTURE_YEAR, null,
                languages);
        }
    }
}

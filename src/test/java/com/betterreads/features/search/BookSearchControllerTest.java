package com.betterreads.features.search;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.betterreads.searchmiss.SearchMissSink;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class BookSearchControllerTest {

    private static final String QUERY = "robert jordan";

    private static final int FIRST_PAGE = 0;

    private static final int PAGE_SIZE = 20;

    private static final long SOME_HITS = 5L;

    private final BookSearchService searchService = Mockito.mock(BookSearchService.class);

    private final SearchMissSink stager = Mockito.mock(SearchMissSink.class);

    private final BookSearchController controller = new BookSearchController(
        searchService, stager, Mockito.mock(SearchHitEmitters.class));

    @Test
    @DisplayName("should stage the query on the first page even when the search returns hits")
    void shouldStageQueryWhenFirstPageHasHits() {
        stub(FIRST_PAGE, outcome(SOME_HITS, FIRST_PAGE, false));

        controller.search(QUERY, FIRST_PAGE, PAGE_SIZE);

        verify(stager).stage(QUERY);
    }

    private void stub(final int offset, final SearchOutcome outcome) {
        when(searchService.search(QUERY, offset, PAGE_SIZE)).thenReturn(outcome);
    }

    private static SearchOutcome outcome(final long totalHits, final int offset, final boolean degraded) {
        return new SearchOutcome(new BookSearchResult(List.of(), totalHits, offset, PAGE_SIZE), degraded);
    }
}

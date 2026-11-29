package com.betterreads.features.catalogrefresh;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.betterreads.book.AuthorRepository;
import com.betterreads.bookdiscovery.BookDiscovery;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

class CatalogRefreshServiceTest {

    private static final String JORDAN = "Robert Jordan";

    private static final String SANDERSON = "Brandon Sanderson";

    private final AuthorRepository authors = mock(AuthorRepository.class);

    private final BookDiscovery discovery = mock(BookDiscovery.class);

    private final DueSeriesRefresher dueSeries = mock(DueSeriesRefresher.class);

    private CatalogRefreshService service(final boolean authorsEnabled, final boolean seriesEnabled) {
        return new CatalogRefreshService(authors, discovery, dueSeries,
            CatalogRefreshSamples.properties(authorsEnabled, seriesEnabled));
    }

    @Test
    @DisplayName("each flag switches only its own part of the refresh")
    void shouldRefreshEveryAuthorWhenAuthorsAreEnabled() {
        when(authors.findPrimaryCreditNames()).thenReturn(List.of(JORDAN, SANDERSON));

        service(true, false).refresh();

        verify(discovery).searchAuthorAndStage(JORDAN);
        verify(discovery).searchAuthorAndStage(SANDERSON);
        verify(dueSeries, never()).refresh();

        service(false, true).refresh();

        verify(dueSeries).refresh();
        verify(discovery, times(1)).searchAuthorAndStage(JORDAN);
        verify(discovery, times(1)).searchAuthorAndStage(SANDERSON);
    }

    @Test
    @DisplayName("should continue with the remaining authors when one author fails")
    void shouldContinueWithRemainingAuthorsWhenOneFails() {
        when(authors.findPrimaryCreditNames()).thenReturn(List.of(JORDAN, SANDERSON));
        doThrow(new DataAccessResourceFailureException("boom"))
            .when(discovery).searchAuthorAndStage(JORDAN);

        service(true, false).refresh();

        verify(discovery).searchAuthorAndStage(SANDERSON);
    }
}

package com.betterreads.features.descriptionbackfill;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.concurrent.Executor;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DescriptionBackfillSchedulerTest {

    private final DescriptionBackfillService service = mock(DescriptionBackfillService.class);

    private final Executor sameThread = Runnable::run;

    @Test
    @DisplayName("should do nothing when disabled")
    void shouldDoNothingWhenDisabled() {
        final DescriptionBackfillScheduler scheduler = scheduler(false, false);

        scheduler.scheduledBackfill();

        verify(service, never()).backfillSlice();
        verify(service, never()).fullSweep();

        scheduler(true, false).scheduledBackfill();

        verify(service).backfillSlice();
        verify(service, never()).fullSweep();

        scheduler(true, true).scheduledBackfill();

        verify(service).fullSweep();
        verify(service).backfillSlice();
    }

    private DescriptionBackfillScheduler scheduler(final boolean enabled, final boolean fullSweep) {
        final DescriptionBackfillProperties properties = new DescriptionBackfillProperties(enabled, fullSweep);
        return new DescriptionBackfillScheduler(service, properties, sameThread);
    }
}

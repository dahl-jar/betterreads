package com.betterreads.searchmiss;

import org.springframework.stereotype.Component;

@Component
class NoOpSearchMissSink implements SearchMissSink {

    @Override
    public void stage(final String query) {
    }
}

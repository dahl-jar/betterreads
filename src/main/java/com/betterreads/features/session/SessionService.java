package com.betterreads.features.session;

@FunctionalInterface
interface SessionService {

    void register(RegisterRequest request);
}

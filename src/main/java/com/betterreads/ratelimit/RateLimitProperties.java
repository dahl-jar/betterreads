package com.betterreads.ratelimit;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "auth.rate-limit")
record RateLimitProperties(
    @Positive long searchCapacity,
    @Positive long searchRefillTokens,
    @Positive long searchRefillSeconds,
    @Positive long eventStreamCapacity,
    @Positive long eventStreamRefillTokens,
    @Positive long eventStreamRefillSeconds,
    @Positive long imageCapacity,
    @Positive long imageRefillTokens,
    @Positive long imageRefillSeconds,
    @Positive long bucketTtlSeconds,
    @NotNull List<String> trustedProxies
) {

    public RateLimitProperties {
        trustedProxies = List.copyOf(trustedProxies);
    }
}

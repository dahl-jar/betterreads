package com.betterreads.security;

import jakarta.servlet.http.HttpServletRequest;

import org.jspecify.annotations.Nullable;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.util.StringUtils;

final class CloudflareAccessJwtAssertionResolver implements BearerTokenResolver {

    private static final String HEADER = "Cf-Access-Jwt-Assertion";

    @Override
    @Nullable
    public String resolve(final HttpServletRequest request) {
        final String value = request.getHeader(HEADER);
        return StringUtils.hasText(value) ? value : null;
    }
}

package com.betterreads.security;

import com.betterreads.logging.LogSanitizer;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.web.cors.CorsUtils;
import org.springframework.web.filter.OncePerRequestFilter;

final class CrossSiteFilter extends OncePerRequestFilter {

    private static final Logger LOG = LoggerFactory.getLogger(CrossSiteFilter.class);

    private static final Set<String> WRITE_METHODS = Set.of("POST", "PUT", "PATCH", "DELETE");

    private static final String FETCH_SITE = "Sec-Fetch-Site";

    private final Set<String> allowedOrigins;

    CrossSiteFilter(final List<String> allowedOrigins) {
        super();
        this.allowedOrigins = Set.copyOf(allowedOrigins);
    }

    @Override
    protected boolean shouldNotFilter(final HttpServletRequest request) {
        return !WRITE_METHODS.contains(request.getMethod());
    }

    @Override
    protected void doFilterInternal(
        final HttpServletRequest request, final HttpServletResponse response, final FilterChain chain
    ) throws ServletException, IOException {
        if (isAllowed(request)) {
            chain.doFilter(request, response);
            return;
        }
        LOG.warn("Cross-site write rejected method={} path={} origin={} site={}",
            LogSanitizer.forLog(request.getMethod()), LogSanitizer.forLog(request.getRequestURI()),
            LogSanitizer.forLog(request.getHeader(HttpHeaders.ORIGIN)),
            LogSanitizer.forLog(request.getHeader(FETCH_SITE)));
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
    }

    private boolean isAllowed(final HttpServletRequest request) {
        final boolean cors;
        try {
            cors = CorsUtils.isCorsRequest(request);
        } catch (final IllegalArgumentException ex) {
            return false;
        }
        final String site = request.getHeader(FETCH_SITE);
        final String origin = request.getHeader(HttpHeaders.ORIGIN);
        final boolean trustedOrigin = origin != null && allowedOrigins.contains(origin);
        final boolean localFallback = (site == null || site.isEmpty()) && !cors;
        return "same-origin".equals(site) || "none".equals(site) || trustedOrigin || localFallback;
    }
}

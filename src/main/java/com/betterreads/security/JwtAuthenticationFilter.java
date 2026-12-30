package com.betterreads.security;

import com.betterreads.logging.LogSanitizer;
import com.betterreads.users.AccessTokenCheck;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger LOG = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    private final JwtVerifier verifier;

    private final AccessTokenCheck accessTokenCheck;

    JwtAuthenticationFilter(final JwtVerifier verifier, final AccessTokenCheck accessTokenCheck) {
        super();
        this.verifier = verifier;
        this.accessTokenCheck = accessTokenCheck;
    }

    @Override
    protected boolean shouldNotFilter(final HttpServletRequest request) {
        return SecurityConfig.PUBLIC_REQUESTS.matches(request);
    }

    @Override
    protected void doFilterInternal(
        final HttpServletRequest request,
        final HttpServletResponse response,
        final FilterChain filterChain
    ) throws ServletException, IOException {
        final String token = accessCookie(request);
        if (token != null) {
            authenticate(token, request);
        }
        filterChain.doFilter(request, response);
    }

    private static @Nullable String accessCookie(final HttpServletRequest request) {
        final Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        int count = 0;
        String value = null;
        for (final Cookie cookie : cookies) {
            if (LoginCookies.ACCESS_NAME.equals(cookie.getName())) {
                count++;
                value = cookie.getValue();
            }
        }
        return count == 1 && value != null && !value.isBlank() ? value : null;
    }

    private void authenticate(final String token, final HttpServletRequest request) {
        try {
            final AccessToken accessToken = verifier.parse(token);
            final long userId = accessToken.userId();
            if (!accessTokenCheck.isCurrent(userId, accessToken.credentialVersion(), accessToken.sessionId())) {
                SecurityContextHolder.clearContext();
                LOG.warn("Rejected JWT userId={}", userId);
                return;
            }
            final UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(userId, null, List.of());
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authentication);
            request.setAttribute(AccessToken.SESSION_ID_ATTRIBUTE, accessToken.sessionId());
            LOG.debug("Authenticated request via JWT userId={}", userId);
        } catch (final InvalidJwtException ex) {
            SecurityContextHolder.clearContext();
            LOG.warn("Rejected JWT reason={}", LogSanitizer.forLog(ex.getMessage()));
        }
    }
}

package com.betterreads.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.betterreads.users.AccessTokenCheck;

import jakarta.servlet.http.Cookie;

import java.util.Objects;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

class JwtAuthenticationFilterTest {

    private static final long USER_ID = 42L;

    private static final int VERSION = 3;

    private static final UUID SESSION = UUID.randomUUID();

    private static final String ACCESS = "__Host-access";

    private static final String SESSION_ATTRIBUTE = "com.betterreads.security.sessionId";

    private static final String TOKEN = "signed";

    private final JwtVerifier verifier = mock(JwtVerifier.class);

    private final AccessTokenCheck check = mock(AccessTokenCheck.class);

    private final JwtAuthenticationFilter filter = new JwtAuthenticationFilter(verifier, check);

    private final MockFilterChain chain = new MockFilterChain();

    private final MockHttpServletRequest write = new MockHttpServletRequest("PUT", "/api/v1/books/42");

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest
    @CsvSource({
        "POST,/api/v1/auth/register", "POST,/api/v1/auth/forgot-password", "POST,/api/v1/auth/reset-password",
        "POST,/api/v1/auth/verify-email", "POST,/api/v1/auth/resend-verification", "GET,/healthz", "GET,/version",
        "GET,/api/v1/search/a", "GET,/api/v1/books/a", "GET,/api/v1/authors/a",
        "GET,/api/v1/reviews/a", "GET,/api/v1/comments/a", "GET,/api/v1/images/a"
    })
    void shouldSkipPublicRequests(final String method, final String path) throws Exception {
        final MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        signedCookie(request);

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isSameAs(request);
        verifyNoInteractions(verifier, check);
    }

    @Test
    void shouldAuthenticateACookieWrite() throws Exception {
        write.setCookies(cookie(TOKEN), new Cookie("__Secure-refresh", "refresh"));
        when(verifier.parse(TOKEN)).thenReturn(new AccessToken(USER_ID, VERSION, SESSION));
        write.addHeader(HttpHeaders.AUTHORIZATION, "Bearer unrelated");
        when(check.isCurrent(USER_ID, VERSION, SESSION)).thenReturn(true);

        filter.doFilter(write, new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isSameAs(write);
        verify(check).isCurrent(USER_ID, VERSION, SESSION);
        assertThat(Objects.requireNonNull(SecurityContextHolder.getContext().getAuthentication()).getPrincipal())
            .isEqualTo(USER_ID);
        assertThat(write.getAttribute(SESSION_ATTRIBUTE)).isEqualTo(SESSION);
    }

    @Test
    void shouldRefuseAnEndedSession() throws Exception {
        signedCookie(write);
        when(check.isCurrent(USER_ID, VERSION, SESSION)).thenReturn(false);

        filter.doFilter(write, new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isSameAs(write);
        verify(check).isCurrent(USER_ID, VERSION, SESSION);
        assertAnonymous();
    }

    @ParameterizedTest
    @CsvSource({",", "'',", "'  ',", "signed,signed", "'',signed", "legacy,"})
    void shouldRefuseUnusableCookies(final @Nullable String first, final @Nullable String second) throws Exception {
        when(verifier.parse(TOKEN)).thenReturn(new AccessToken(USER_ID, VERSION, SESSION));
        when(verifier.parse("legacy"))
            .thenThrow(new InvalidJwtException("missing sid", new IllegalArgumentException()));
        if (first == null) {
            write.addHeader(HttpHeaders.AUTHORIZATION, "Bearer signed");
        } else if (second == null) {
            write.setCookies(cookie(first));
        } else {
            write.setCookies(cookie(first), cookie(second));
        }

        filter.doFilter(write, new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isSameAs(write);
        assertAnonymous();
        verifyNoInteractions(check);
    }

    private static Cookie cookie(final String value) {
        final Cookie cookie = new Cookie(ACCESS, value);
        cookie.setSecure(true);
        cookie.setHttpOnly(true);
        return cookie;
    }

    private void signedCookie(final MockHttpServletRequest request) {
        request.setCookies(cookie(TOKEN));
        when(verifier.parse(TOKEN)).thenReturn(new AccessToken(USER_ID, VERSION, SESSION));
    }

    private void assertAnonymous() {
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(write.getAttribute(SESSION_ATTRIBUTE)).isNull();
    }
}

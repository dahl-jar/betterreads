package com.betterreads.security;

import java.time.Duration;

import org.springframework.http.ResponseCookie;

public final class LoginCookies {

    public static final String ACCESS_NAME = "__Host-access";

    public static final String COOKIE_PATH = "/api/v1/auth";

    private static final String REFRESH_NAME = "__Secure-refresh";

    private LoginCookies() {
    }

    public static String clearAccess() {
        return expired(ACCESS_NAME, "/");
    }

    public static String clearRefresh() {
        return expired(REFRESH_NAME, COOKIE_PATH);
    }

    private static String expired(final String name, final String path) {
        return ResponseCookie.from(name, "").path(path).maxAge(Duration.ZERO)
            .secure(true).httpOnly(true).sameSite("Strict").build().toString();
    }
}

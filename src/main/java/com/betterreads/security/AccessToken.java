package com.betterreads.security;

import java.util.UUID;

public record AccessToken(long userId, int credentialVersion, UUID sessionId) {

    public static final String SESSION_ID_ATTRIBUTE = "com.betterreads.security.sessionId";
}

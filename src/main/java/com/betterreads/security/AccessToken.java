package com.betterreads.security;

import java.util.UUID;

public record AccessToken(long userId, int credentialVersion, UUID sessionId) {
}

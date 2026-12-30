package com.betterreads.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.Keys;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.springframework.stereotype.Component;

@Component
public final class JwtVerifier {

    private static final String AUDIENCE = "betterreads-api";

    private static final String CREDENTIAL_VERSION_CLAIM = "cv";

    private static final String SESSION_ID_CLAIM = "sid";

    private final SecretKey verificationKey;

    private final String issuer;

    public JwtVerifier(final JwtProperties properties) {
        this.verificationKey = Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8));
        this.issuer = properties.issuer();
    }

    public AccessToken parse(final String token) {
        try {
            final Jws<Claims> parsed = Jwts.parser()
                .verifyWith(verificationKey)
                .requireIssuer(issuer)
                .requireAudience(AUDIENCE)
                .build()
                .parseSignedClaims(token);
            final Claims claims = parsed.getPayload();
            requireExpiry(claims);
            final int credentialVersion = Optional.ofNullable(claims.get(CREDENTIAL_VERSION_CLAIM, Integer.class))
                .orElseThrow(() -> new MalformedJwtException("token has no credential version"));
            return new AccessToken(Long.parseLong(claims.getSubject()), credentialVersion, sessionId(claims));
        } catch (final JwtException | IllegalArgumentException ex) {
            throw new InvalidJwtException("Invalid JWT: " + ex.getClass().getSimpleName(), ex);
        }
    }

    private static void requireExpiry(final Claims claims) {
        if (claims.getExpiration() == null) {
            throw new MalformedJwtException("token has no expiry");
        }
    }

    private static UUID sessionId(final Claims claims) {
        if (claims.get(SESSION_ID_CLAIM) instanceof String value) {
            final UUID id = UUID.fromString(value);
            if (id.toString().equals(value)) {
                return id;
            }
        }
        throw new MalformedJwtException("Invalid session id");
    }
}

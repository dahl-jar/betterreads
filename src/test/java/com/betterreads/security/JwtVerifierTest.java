package com.betterreads.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Stream;

import javax.crypto.SecretKey;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class JwtVerifierTest {

    private static final long TOKEN_LIFETIME_SECONDS = 3600;

    private static final String SECRET = "this-is-a-very-long-secret-for-hs256-tests-only-12345";

    private static final String OTHER_SECRET = "a-completely-different-secret-of-sufficient-length-67890";

    private static final String ISSUER = "betterreads-test";

    private static final long USER_ID = 42L;

    private static final int CREDENTIAL_VERSION = 3;

    private static final String SESSION_ID = "sid";

    private static final UUID SESSION = UUID.fromString("550e8400-e29b-41d4-a716-446655440000");

    private static final SecretKey SIGNING_KEY = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));

    private final JwtVerifier verifier = new JwtVerifier(new JwtProperties(SECRET, ISSUER));

    @Test
    void shouldReadTheSignedSessionId() {
        final String signed = token().compact();

        final AccessToken parsed = verifier.parse(signed);

        assertThat(parsed.userId()).isEqualTo(USER_ID);
        assertThat(parsed.credentialVersion()).isEqualTo(CREDENTIAL_VERSION);
        assertThat(parsed.sessionId()).isEqualTo(SESSION);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidTokens")
    void shouldRejectEveryTokenThatIsForgedExpiredOrForeign(final JwtBuilder builder) {
        final String signed = builder.compact();

        assertThatThrownBy(() -> verifier.parse(signed))
            .isInstanceOf(InvalidJwtException.class);
    }

    private static Stream<Named<JwtBuilder>> invalidTokens() {
        final SecretKey otherKey = Keys.hmacShaKeyFor(OTHER_SECRET.getBytes(StandardCharsets.UTF_8));
        return Stream.of(
            Named.of("forged", token().signWith(otherKey)),
            Named.of("expired", token().expiration(Date.from(Instant.EPOCH))),
            Named.of("wrong issuer", token().issuer("some-other-service")),
            Named.of("wrong audience", token().claim("aud", "some-other-api")),
            Named.of("no expiry", token().expiration(null)),
            Named.of("no credential version", token().claim("cv", null)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidSessionIds")
    void shouldRejectInvalidSessionIds(final JwtBuilder builder) {
        final String signed = builder.compact();

        assertThatThrownBy(() -> verifier.parse(signed))
            .isInstanceOf(InvalidJwtException.class);
    }

    private static Stream<Named<JwtBuilder>> invalidSessionIds() {
        final JwtBuilder nullSession = Jwts.builder().content("""
            {"iss":"betterreads-test","aud":"betterreads-api","sub":"42","cv":3,"sid":null,"exp":%d}\
            """.formatted(Instant.now().plusSeconds(TOKEN_LIFETIME_SECONDS).getEpochSecond())).signWith(SIGNING_KEY);
        return Stream.of(
            Named.of("missing", token().claims().delete(SESSION_ID).and()),
            Named.of("null", nullSession),
            Named.of("number", token().claim(SESSION_ID, USER_ID)),
            Named.of("short form", token().claim(SESSION_ID, "1-1-1-1-1")),
            Named.of("uppercase", token().claim(SESSION_ID, SESSION.toString().toUpperCase(Locale.ROOT))),
            Named.of("no UUID", token().claim(SESSION_ID, "invalid")));
    }

    private static JwtBuilder token() {
        return Jwts.builder()
            .issuer(ISSUER)
            .audience().add("betterreads-api").and()
            .subject(Long.toString(USER_ID))
            .claim("cv", CREDENTIAL_VERSION)
            .claim(SESSION_ID, SESSION.toString())
            .expiration(Date.from(Instant.now().plusSeconds(TOKEN_LIFETIME_SECONDS)))
            .signWith(SIGNING_KEY);
    }
}

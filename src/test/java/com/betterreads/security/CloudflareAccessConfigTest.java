package com.betterreads.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.time.Instant;
import java.util.Date;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

class CloudflareAccessConfigTest {

    private static final String AUD = "sun-eater-aud";

    private static final String AUD_CLAIM = "aud";

    private static final String OTHER_AUD = "red-rising-aud";

    private static final String TEAM_DOMAIN = "hadrian.example.test";

    private static final int KEY_SIZE = 2048;

    private static final long ONE_MINUTE_SECONDS = 60L;

    @Test
    void shouldBuildDecoderWhenAccessIsConfigured() {
        final CloudflareAccessProperties properties = new CloudflareAccessProperties(AUD, TEAM_DOMAIN);

        final JwtDecoder decoder = new CloudflareAccessConfig().cloudflareAccessJwtDecoder(properties);

        assertThat(decoder).isInstanceOf(NimbusJwtDecoder.class);
    }

    @Test
    void shouldRejectTokenForOtherAccessApp() throws JOSEException {
        final RSAKey key = new RSAKeyGenerator(KEY_SIZE).generate();
        final NimbusJwtDecoder signedBy = NimbusJwtDecoder.withPublicKey(key.toRSAPublicKey()).build();
        final NimbusJwtDecoder decoder = CloudflareAccessConfig.withAudienceCheck(signedBy, AUD);
        final String otherAppToken = tokenFor(key, OTHER_AUD);
        final String noAudienceToken = tokenFor(key, null);

        assertThatThrownBy(() -> decoder.decode(otherAppToken))
            .isInstanceOf(JwtValidationException.class)
            .hasMessageContaining(AUD_CLAIM);
        assertThatThrownBy(() -> decoder.decode(noAudienceToken))
            .isInstanceOf(JwtValidationException.class)
            .hasMessageContaining(AUD_CLAIM);
    }

    private static String tokenFor(final RSAKey key, final @Nullable String audience) throws JOSEException {
        final JWTClaimsSet.Builder builder = new JWTClaimsSet.Builder();
        if (audience != null) {
            builder.audience(audience);
        }
        final JWTClaimsSet claims = builder
            .expirationTime(Date.from(Instant.now().plusSeconds(ONE_MINUTE_SECONDS)))
            .build();
        final SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }
}

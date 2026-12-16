package hr.osobnefinancije.persistence;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.nimbusds.jose.proc.SecurityContext;
import hr.osobnefinancije.auth.JwtTokenService;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JwtTokenServiceTest {

    private static final String SECRET = "a-random-test-secret-with-32-bytes";

    @Test
    void issuedTokenHasExpectedIssuerSubjectAndTwoHourLifetime() {
        SecretKey key = new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        JwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<SecurityContext>(key));
        JwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        Instant issuedAt = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
        Clock clock = Clock.fixed(issuedAt, ZoneOffset.UTC);
        JwtTokenService tokenService = new JwtTokenService(encoder, clock, "https://finance-api");
        UserEntity user = new UserEntity("Alice", "alice@example.com", "hash", null);
        user.id = 42;

        JwtTokenService.IssuedToken issuedToken = tokenService.issueFor(user);
        Jwt jwt = decoder.decode(issuedToken.accessToken());

        assertEquals(7200, issuedToken.expiresIn());
        assertEquals("https://finance-api", jwt.getIssuer().toString());
        assertEquals("alice@example.com", jwt.getSubject());
        assertEquals(42L, (Long) jwt.getClaim("userId"));
        assertEquals(Duration.ofHours(2), Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt()));
    }
}

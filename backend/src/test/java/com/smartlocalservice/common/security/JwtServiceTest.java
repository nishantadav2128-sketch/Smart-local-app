package com.smartlocalservice.common.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET =
            "unit-test-secret-key-that-is-long-enough-for-hs256-0123456789abcdef";

    private JwtService service(long expirationMinutes) {
        return new JwtService(SECRET, expirationMinutes);
    }

    @Test
    void createAndParseRoundTripCarriesClaims() {
        JwtService jwt = service(30);
        String token = jwt.createToken(42L, "user@test.com", "PROVIDER");

        Claims claims = jwt.parse(token);

        assertThat(claims.getSubject()).isEqualTo("42");
        assertThat(claims.get("role", String.class)).isEqualTo("PROVIDER");
        assertThat(claims.get("email", String.class)).isEqualTo("user@test.com");
    }

    @Test
    void expiredTokenIsRejected() {
        JwtService jwt = service(-1); // already expired at creation
        String token = jwt.createToken(1L, "x@test.com", "RECEIVER");

        assertThatThrownBy(() -> jwt.parse(token))
                .isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void tokenSignedWithDifferentSecretIsRejected() {
        String token = service(30).createToken(7L, "a@b.com", "ADMIN");
        JwtService other = new JwtService(
                "another-unit-test-secret-key-that-is-long-enough-for-hs256-abcdef", 30);

        assertThatThrownBy(() -> other.parse(token))
                .isInstanceOf(io.jsonwebtoken.JwtException.class);
    }

    @Test
    void tamperedPayloadIsRejected() {
        JwtService jwt = service(30);
        String token = jwt.createToken(7L, "a@b.com", "ADMIN");
        String[] parts = token.split("\\.");
        String tampered = parts[0] + "." + parts[1] + "x." + parts[2];

        assertThatThrownBy(() -> jwt.parse(tampered))
                .isInstanceOf(io.jsonwebtoken.JwtException.class);
    }
}

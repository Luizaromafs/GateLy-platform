package com.gately.api.infra.security;

import com.gately.api.config.JwtProperties;
import com.gately.api.domain.enums.Role;
import com.gately.api.domain.model.User;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String VALID_SECRET = "gately-test-secret-key-with-more-than-32-bytes-length";

    @Test
    void shouldGenerateAndParseValidJwtWithRoleClaim() {
        JwtService jwtService = new JwtService(new JwtProperties(VALID_SECRET, 3_600_000L, "gately-api"));
        User user = new User("Ana Silva", "ana@gately.app", "hash", Role.ORGANIZER);
        UUID userId = UUID.randomUUID();
        user.setId(userId);
        user.setTokenVersion(3L);

        String token = jwtService.generateToken(user);
        Optional<JwtService.JwtPayload> payload = jwtService.parseToken(token);

        assertThat(payload).isPresent();
        assertThat(payload.get().userId()).isEqualTo(userId);
        assertThat(payload.get().email()).isEqualTo("ana@gately.app");
        assertThat(payload.get().role()).isEqualTo(Role.ORGANIZER);
        assertThat(payload.get().tokenVersion()).isEqualTo(3L);

        String[] parts = token.split("\\.");
        assertThat(parts).hasSize(3);
        String headerJson = new String(java.util.Base64.getUrlDecoder().decode(parts[0]), java.nio.charset.StandardCharsets.UTF_8);
        String claimsJson = new String(java.util.Base64.getUrlDecoder().decode(parts[1]), java.nio.charset.StandardCharsets.UTF_8);
        assertThat(headerJson).contains("\"alg\":\"HS256\"");
        assertThat(claimsJson).contains("\"jti\"").contains("\"ver\":3");
    }

    @Test
    void shouldRejectTamperedOrMalformedToken() {
        JwtService jwtService = new JwtService(new JwtProperties(VALID_SECRET, 3_600_000L, "gately-api"));
        User user = new User("Ana Silva", "ana@gately.app", "hash", Role.PARTICIPANT);
        user.setId(UUID.randomUUID());

        String token = jwtService.generateToken(user);

        assertThat(jwtService.parseToken(token + "tampered")).isEmpty();
        assertThat(jwtService.parseToken("not.a.jwt")).isEmpty();
        assertThat(jwtService.parseToken("")).isEmpty();
    }

    @Test
    void shouldRejectExpiredToken() throws InterruptedException {
        JwtService jwtService = new JwtService(new JwtProperties(VALID_SECRET, 1L, "gately-api"));
        User user = new User("Staff User", "staff@gately.app", "hash", Role.STAFF);
        user.setId(UUID.randomUUID());

        String token = jwtService.generateToken(user);
        Thread.sleep(20L);

        assertThat(jwtService.parseToken(token)).isEmpty();
    }

    @Test
    void shouldFailFastWhenSecretIsTooShort() {
        assertThatThrownBy(() -> new JwtService(new JwtProperties("short-secret", 3_600_000L, "gately-api")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("32 bytes");
    }
}
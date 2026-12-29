package com.gately.api.config;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProdSecurityValidatorTest {

    private static final String STRONG_SECRET = "9fK2mP7qX4vB8nL1cR5tY3wZ6hJ0dS8uA2eG4kM6pQ9r";

    @Test
    void shouldAcceptStrongSecretAndExplicitCorsOrigins() {
        ProdSecurityValidator validator = new ProdSecurityValidator(
                new JwtProperties(STRONG_SECRET, 3_600_000L, "gately-api"),
                new CorsProperties(List.of("https://gately.vercel.app"))
        );

        assertThatCode(validator::validate).doesNotThrowAnyException();
    }

    @Test
    void shouldRejectDevDefaultSecretInProd() {
        ProdSecurityValidator validator = new ProdSecurityValidator(
                new JwtProperties(ProdSecurityValidator.DEV_DEFAULT_SECRET, 3_600_000L, "gately-api"),
                new CorsProperties(List.of("https://gately.vercel.app"))
        );

        assertThatThrownBy(validator::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("desenvolvimento");
    }

    @Test
    void shouldRejectShortSecretInProd() {
        ProdSecurityValidator validator = new ProdSecurityValidator(
                new JwtProperties("too-short-secret", 3_600_000L, "gately-api"),
                new CorsProperties(List.of("https://gately.vercel.app"))
        );

        assertThatThrownBy(validator::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 bytes");
    }

    @Test
    void shouldRejectWildcardOrEmptyCorsOriginsInProd() {
        ProdSecurityValidator wildcardValidator = new ProdSecurityValidator(
                new JwtProperties(STRONG_SECRET, 3_600_000L, "gately-api"),
                new CorsProperties(List.of("*"))
        );
        assertThatThrownBy(wildcardValidator::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("'*'");

        ProdSecurityValidator emptyValidator = new ProdSecurityValidator(
                new JwtProperties(STRONG_SECRET, 3_600_000L, "gately-api"),
                new CorsProperties(List.of())
        );
        assertThatThrownBy(emptyValidator::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_CORS_ALLOWED_ORIGINS");
    }
}

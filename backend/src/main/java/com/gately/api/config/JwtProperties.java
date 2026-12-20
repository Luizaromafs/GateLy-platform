package com.gately.api.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(
        @NotBlank(message = "JWT secret não pode estar vazio")
        String secret,

        @Positive(message = "JWT expirationMs deve ser positivo")
        long expirationMs,

        @NotBlank(message = "JWT issuer não pode estar vazio")
        String issuer
) {
}
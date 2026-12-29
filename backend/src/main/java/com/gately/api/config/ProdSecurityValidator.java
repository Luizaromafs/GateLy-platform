package com.gately.api.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Component
@Profile("prod")
public class ProdSecurityValidator implements ApplicationRunner {

    static final String DEV_DEFAULT_SECRET = "gately-dev-super-secret-key-change-me-in-production-256bits";

    private final JwtProperties jwtProperties;
    private final CorsProperties corsProperties;

    public ProdSecurityValidator(JwtProperties jwtProperties, CorsProperties corsProperties) {
        this.jwtProperties = jwtProperties;
        this.corsProperties = corsProperties;
    }

    @Override
    public void run(ApplicationArguments args) {
        validate();
    }

    public void validate() {
        String secret = jwtProperties.secret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("JWT_SECRET em produção deve possuir ao menos 32 bytes (256 bits).");
        }
        String lowerSecret = secret.toLowerCase(Locale.ROOT);
        if (DEV_DEFAULT_SECRET.equals(secret) || lowerSecret.contains("change-me")) {
            throw new IllegalStateException("JWT_SECRET em produção não pode utilizar o segredo padrão de desenvolvimento.");
        }

        if (corsProperties.allowedOrigins().isEmpty()) {
            throw new IllegalStateException("APP_CORS_ALLOWED_ORIGINS deve ser configurado em produção.");
        }
        if (corsProperties.allowedOrigins().stream().anyMatch("*"::equals)) {
            throw new IllegalStateException("APP_CORS_ALLOWED_ORIGINS não pode conter '*' em produção.");
        }
    }
}

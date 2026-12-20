package com.gately.api.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    public static final String BEARER_AUTH_SCHEME = "bearerAuth";

    @Bean
    public OpenAPI gatelyOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Gately API")
                        .version("1.0.0")
                        .description("API REST da plataforma Gately para gestão de eventos, inscrição em lotes sem overbooking e check-in com QR Code.")
                        .contact(new Contact().name("Equipe Gately")))
                .components(new Components()
                        .addSecuritySchemes(BEARER_AUTH_SCHEME, new SecurityScheme()
                                .name(BEARER_AUTH_SCHEME)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Informe o token JWT obtido em POST /api/auth/login ou POST /api/auth/register.")));
    }
}
package com.gately.api.config;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.mail")
public record MailProperties(
        @NotBlank(message = "Remetente de e-mail é obrigatório")
        @Email(message = "Remetente de e-mail inválido")
        String from
) {
}
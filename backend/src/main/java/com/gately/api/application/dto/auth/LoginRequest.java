package com.gately.api.application.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Credenciais para autenticação na plataforma")
public record LoginRequest(
        @Schema(description = "E-mail cadastrado", example = "ana.silva@gately.app")
        @NotBlank(message = "E-mail é obrigatório.")
        @Email(message = "Informe um endereço de e-mail válido.")
        String email,

        @Schema(description = "Senha cadastrada", example = "SenhaForte123")
        @NotBlank(message = "Senha é obrigatória.")
        String password
) {
}
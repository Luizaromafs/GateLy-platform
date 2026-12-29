package com.gately.api.application.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Credenciais para autenticação na plataforma")
public record LoginRequest(
        @Schema(description = "E-mail cadastrado", example = "ana.silva@gately.app")
        @NotBlank(message = "E-mail é obrigatório.")
        @Email(message = "Informe um endereço de e-mail válido.")
        @Size(max = 255, message = "E-mail deve ter no máximo 255 caracteres.")
        String email,

        @Schema(description = "Senha cadastrada", example = "SenhaForte123")
        @NotBlank(message = "Senha é obrigatória.")
        @Size(max = 72, message = "Senha deve ter no máximo 72 caracteres.")
        String password
) {
}
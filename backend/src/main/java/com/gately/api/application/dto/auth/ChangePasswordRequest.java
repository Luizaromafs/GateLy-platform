package com.gately.api.application.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "Dados para alteração de senha do usuário autenticado")
public record ChangePasswordRequest(
        @Schema(description = "Senha atual", example = "SenhaForte123")
        @NotBlank(message = "Senha atual é obrigatória.")
        @Size(max = 72, message = "Senha atual deve ter no máximo 72 caracteres.")
        String currentPassword,

        @Schema(description = "Nova senha (mínimo 8 caracteres, maiúscula, minúscula e número)", example = "NovaSenha456")
        @NotBlank(message = "Nova senha é obrigatória.")
        @Size(min = 8, max = 72, message = "A nova senha deve ter entre 8 e 72 caracteres.")
        @Pattern(
                regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).+$",
                message = "A nova senha deve conter ao menos uma letra maiúscula, uma minúscula e um número."
        )
        String newPassword
) {
}

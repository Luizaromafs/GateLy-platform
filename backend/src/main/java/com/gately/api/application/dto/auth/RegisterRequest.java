package com.gately.api.application.dto.auth;

import com.gately.api.domain.enums.Role;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Dados para criação de uma nova conta no Gately")
public record RegisterRequest(
        @Schema(description = "Nome completo do usuário", example = "Ana Silva")
        @NotBlank(message = "Nome é obrigatório.")
        @Size(min = 2, max = 150, message = "Nome deve ter entre 2 e 150 caracteres.")
        String name,

        @Schema(description = "Endereço de e-mail único", example = "ana.silva@gately.app")
        @NotBlank(message = "E-mail é obrigatório.")
        @Email(message = "Informe um endereço de e-mail válido.")
        @Size(max = 255, message = "E-mail deve ter no máximo 255 caracteres.")
        String email,

        @Schema(description = "Senha de acesso (mínimo 6 caracteres)", example = "SenhaForte123")
        @NotBlank(message = "Senha é obrigatória.")
        @Size(min = 6, max = 100, message = "Senha deve ter entre 6 e 100 caracteres.")
        String password,

        @Schema(description = "Perfil de acesso do usuário", example = "PARTICIPANT")
        @NotNull(message = "Perfil (role) é obrigatório.")
        Role role
) {
}
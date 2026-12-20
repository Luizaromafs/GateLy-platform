package com.gately.api.application.dto.staff;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "E-mail do usuário STAFF a ser associado ao evento")
public record AddStaffRequest(
        @Schema(description = "E-mail do usuário com perfil STAFF", example = "porteiro@gately.app")
        @NotBlank(message = "E-mail do staff é obrigatório.")
        @Email(message = "Informe um endereço de e-mail válido.")
        String email
) {
}
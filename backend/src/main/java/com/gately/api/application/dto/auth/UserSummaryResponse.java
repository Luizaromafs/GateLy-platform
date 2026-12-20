package com.gately.api.application.dto.auth;

import com.gately.api.domain.enums.Role;
import com.gately.api.domain.model.User;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

@Schema(description = "Resumo público dos dados do usuário autenticado")
public record UserSummaryResponse(
        @Schema(description = "Identificador único do usuário", example = "550e8400-e29b-41d4-a716-446655440000")
        UUID id,

        @Schema(description = "Nome do usuário", example = "Ana Silva")
        String name,

        @Schema(description = "E-mail do usuário", example = "ana.silva@gately.app")
        String email,

        @Schema(description = "Perfil de acesso", example = "PARTICIPANT")
        Role role,

        @Schema(description = "Data/hora de criação da conta em UTC", example = "2026-12-20T21:45:00Z")
        Instant createdAt
) {
    public static UserSummaryResponse from(User user) {
        return new UserSummaryResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.getCreatedAt()
        );
    }
}
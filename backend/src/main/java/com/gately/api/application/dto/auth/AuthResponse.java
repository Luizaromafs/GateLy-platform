package com.gately.api.application.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resposta de autenticação contendo o token JWT e os dados do usuário")
public record AuthResponse(
        @Schema(description = "Token JWT Bearer", example = "eyJhbGciOiJIUzI1NiJ9...")
        String token,

        @Schema(description = "Dados do usuário autenticado")
        UserSummaryResponse user
) {
}
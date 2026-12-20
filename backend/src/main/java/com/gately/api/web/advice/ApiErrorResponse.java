package com.gately.api.web.advice;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;

@Schema(description = "Formato padronizado de resposta de erro da API Gately")
public record ApiErrorResponse(
        @Schema(description = "Instante do erro em UTC", example = "2026-12-20T21:45:00Z")
        Instant timestamp,

        @Schema(description = "Código HTTP", example = "400")
        int status,

        @Schema(description = "Nome do status HTTP", example = "Bad Request")
        String error,

        @Schema(description = "Mensagem descritiva em português", example = "Dados de entrada inválidos.")
        String message,

        @Schema(description = "Caminho da requisição", example = "/api/auth/register")
        String path,

        @Schema(description = "Detalhes adicionais ou erros por campo")
        List<String> details
) {
    public ApiErrorResponse {
        details = details == null ? List.of() : List.copyOf(details);
    }

    public static ApiErrorResponse of(int status, String error, String message, String path, List<String> details) {
        return new ApiErrorResponse(Instant.now(), status, error, message, path, details);
    }
}
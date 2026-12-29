package com.gately.api.application.dto.checkin;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

@Schema(description = "Payload enviado pelo leitor de QR Code na portaria")
public record CheckInRequest(
        @Schema(description = "Token único lido do QR Code do ingresso", example = "gately-9f8e7d6c5b4a...")
        @NotBlank(message = "O token do QR Code é obrigatório.")
        @Size(max = 128, message = "Token do QR Code inválido.")
        String qrToken,

        @Schema(description = "ID do evento selecionado na portaria", example = "550e8400-e29b-41d4-a716-446655440000")
        @NotNull(message = "O identificador do evento é obrigatório.")
        UUID eventId
) {
}
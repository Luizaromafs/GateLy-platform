package com.gately.api.application.dto.checkin;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

@Schema(description = "Resposta de check-in aprovado (feedback VERDE na portaria)")
public record CheckInResponse(
        UUID checkInId,
        UUID registrationId,
        UUID eventId,
        String eventTitle,
        String batchName,
        String participantName,
        String participantEmail,
        Instant checkedInAt,
        String message
) {
}
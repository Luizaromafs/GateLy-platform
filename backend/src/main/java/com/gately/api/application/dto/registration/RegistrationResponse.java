package com.gately.api.application.dto.registration;

import com.gately.api.domain.enums.RegistrationStatus;
import com.gately.api.domain.model.CheckIn;
import com.gately.api.domain.model.Registration;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

@Schema(description = "Ingresso / inscrição de um participante em um lote")
public record RegistrationResponse(
        UUID id,
        UUID eventId,
        String eventTitle,
        String eventLocation,
        Instant eventStartsAt,
        Instant eventEndsAt,
        String eventBannerUrl,
        UUID batchId,
        String batchName,
        long priceCents,
        RegistrationStatus status,
        String qrToken,
        boolean checkedIn,
        Instant checkedInAt,
        Instant createdAt
) {
    public static RegistrationResponse from(Registration registration, CheckIn checkIn) {
        var batch = registration.getBatch();
        var event = batch.getEvent();
        return new RegistrationResponse(
                registration.getId(),
                event.getId(),
                event.getTitle(),
                event.getLocation(),
                event.getStartsAt(),
                event.getEndsAt(),
                event.getBannerUrl(),
                batch.getId(),
                batch.getName(),
                batch.getPriceCents(),
                registration.getStatus(),
                registration.getQrToken(),
                checkIn != null,
                checkIn != null ? checkIn.getCheckedInAt() : null,
                registration.getCreatedAt()
        );
    }
}
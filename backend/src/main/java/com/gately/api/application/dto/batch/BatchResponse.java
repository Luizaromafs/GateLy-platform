package com.gately.api.application.dto.batch;

import com.gately.api.domain.model.Batch;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

@Schema(description = "Representação de um lote de ingressos")
public record BatchResponse(
        UUID id,
        UUID eventId,
        String name,
        int capacity,
        long priceCents,
        int soldCount,
        int remainingSlots,
        boolean soldOut,
        Instant startsAt,
        Instant endsAt,
        Instant createdAt
) {
    public static BatchResponse from(Batch batch) {
        return new BatchResponse(
                batch.getId(),
                batch.getEvent().getId(),
                batch.getName(),
                batch.getCapacity(),
                batch.getPriceCents(),
                batch.getSoldCount(),
                batch.remainingSlots(),
                batch.isSoldOut(),
                batch.getStartsAt(),
                batch.getEndsAt(),
                batch.getCreatedAt()
        );
    }
}
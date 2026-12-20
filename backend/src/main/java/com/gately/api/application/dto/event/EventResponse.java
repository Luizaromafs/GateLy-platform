package com.gately.api.application.dto.event;

import com.gately.api.application.dto.batch.BatchResponse;
import com.gately.api.domain.enums.EventStatus;
import com.gately.api.domain.model.Event;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Schema(description = "Detalhes completos de um evento com seus lotes")
public record EventResponse(
        UUID id,
        UUID organizerId,
        String organizerName,
        String title,
        String description,
        String location,
        Instant startsAt,
        Instant endsAt,
        String bannerUrl,
        EventStatus status,
        Instant createdAt,
        List<BatchResponse> batches
) {
    public static EventResponse from(Event event, List<BatchResponse> batches) {
        return new EventResponse(
                event.getId(),
                event.getOrganizer().getId(),
                event.getOrganizer().getName(),
                event.getTitle(),
                event.getDescription(),
                event.getLocation(),
                event.getStartsAt(),
                event.getEndsAt(),
                event.getBannerUrl(),
                event.getStatus(),
                event.getCreatedAt(),
                batches == null ? List.of() : List.copyOf(batches)
        );
    }
}
package com.gately.api.application.event;

import java.time.Instant;
import java.util.UUID;

public record TicketIssuedEvent(
        UUID registrationId,
        String participantName,
        String participantEmail,
        String eventTitle,
        String eventLocation,
        Instant eventStartsAt,
        String batchName,
        String qrToken
) {
}
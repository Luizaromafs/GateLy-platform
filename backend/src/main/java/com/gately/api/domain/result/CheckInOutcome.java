package com.gately.api.domain.result;

import java.time.Instant;
import java.util.UUID;

public sealed interface CheckInOutcome
        permits CheckInOutcome.Approved,
                CheckInOutcome.AlreadyCheckedIn,
                CheckInOutcome.Invalid {

    record Approved(
            UUID checkInId,
            UUID registrationId,
            UUID eventId,
            String eventTitle,
            String batchName,
            String participantName,
            String participantEmail,
            Instant checkedInAt
    ) implements CheckInOutcome {
    }

    record AlreadyCheckedIn(
            UUID registrationId,
            String participantName,
            Instant previousCheckedInAt
    ) implements CheckInOutcome {
    }

    record Invalid(
            String reason,
            boolean notFound
    ) implements CheckInOutcome {
    }
}
package com.gately.api.application.service;

import com.gately.api.domain.enums.Role;
import com.gately.api.domain.model.Batch;
import com.gately.api.domain.model.CheckIn;
import com.gately.api.domain.model.Event;
import com.gately.api.domain.model.Registration;
import com.gately.api.domain.model.User;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CertificateServiceTest {

    private final CertificateService certificateService = new CertificateService();

    @Test
    void shouldGenerateValidPdfCertificateInMemory() {
        User organizer = new User("Org", "org@gately.app", "hash", Role.ORGANIZER);
        organizer.setId(UUID.randomUUID());
        User participant = new User("Maria Oliveira", "maria@gately.app", "hash", Role.PARTICIPANT);
        participant.setId(UUID.randomUUID());
        User staff = new User("Staff", "staff@gately.app", "hash", Role.STAFF);
        staff.setId(UUID.randomUUID());

        Instant now = Instant.now();
        Event event = new Event(organizer, "Gately Summit 2027", "Desc", "São Paulo - SP",
                now.plus(5, ChronoUnit.DAYS), now.plus(6, ChronoUnit.DAYS), null);
        event.setId(UUID.randomUUID());

        Batch batch = new Batch(event, "1º Lote", 100, 5000L,
                now.minus(1, ChronoUnit.DAYS), now.plus(4, ChronoUnit.DAYS));
        batch.setId(UUID.randomUUID());

        Registration registration = new Registration(batch, participant, "GTL-token-pdf");
        registration.setId(UUID.randomUUID());

        CheckIn checkIn = new CheckIn(registration, staff);
        checkIn.setId(UUID.randomUUID());
        checkIn.setCheckedInAt(now);

        byte[] pdf = certificateService.generateCertificatePdf(registration, checkIn);

        assertThat(pdf).isNotNull();
        assertThat(pdf.length).isGreaterThan(500);
        String header = new String(pdf, 0, 5, StandardCharsets.US_ASCII);
        assertThat(header).isEqualTo("%PDF-");
    }
}
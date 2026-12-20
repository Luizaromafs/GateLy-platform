package com.gately.api.application.service;

import com.gately.api.application.dto.metrics.EventMetricsResponse;
import com.gately.api.domain.enums.RegistrationStatus;
import com.gately.api.domain.enums.Role;
import com.gately.api.domain.model.Batch;
import com.gately.api.domain.model.Event;
import com.gately.api.domain.model.User;
import com.gately.api.infra.persistence.BatchRepository;
import com.gately.api.infra.persistence.CheckInRepository;
import com.gately.api.infra.persistence.RegistrationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MetricsServiceTest {

    @Mock
    private EventService eventService;

    @Mock
    private BatchRepository batchRepository;

    @Mock
    private RegistrationRepository registrationRepository;

    @Mock
    private CheckInRepository checkInRepository;

    @InjectMocks
    private MetricsService metricsService;

    @Test
    void shouldCalculateAttendanceRateSoldOutBatchesAndSalesByBatch() {
        User org = new User("Org", "org@gately.app", "hash", Role.ORGANIZER);
        org.setId(UUID.randomUUID());

        Instant now = Instant.now();
        Event event = new Event(org, "Gately Summit", "Desc", "SP", now, now.plus(5, ChronoUnit.HOURS), null);
        event.setId(UUID.randomUUID());

        Batch b1 = new Batch(event, "1º Lote", 10, 5000L, now, now.plus(1, ChronoUnit.DAYS));
        b1.setId(UUID.randomUUID());
        b1.setSoldCount(10);

        Batch b2 = new Batch(event, "2º Lote", 20, 8000L, now, now.plus(2, ChronoUnit.DAYS));
        b2.setId(UUID.randomUUID());
        b2.setSoldCount(5);

        when(eventService.getOwnedEvent(event.getId(), org.getId())).thenReturn(event);
        when(batchRepository.findAllByEventIdOrderByStartsAtAsc(event.getId())).thenReturn(List.of(b1, b2));
        when(registrationRepository.countByBatchEventIdAndStatus(event.getId(), RegistrationStatus.CONFIRMED)).thenReturn(15L);
        when(checkInRepository.countByRegistrationBatchEventId(event.getId())).thenReturn(12L);

        EventMetricsResponse metrics = metricsService.getEventMetrics(event.getId(), org.getId());

        assertThat(metrics.totalRegistrations()).isEqualTo(15L);
        assertThat(metrics.totalCheckedIn()).isEqualTo(12L);
        assertThat(metrics.soldOutBatches()).isEqualTo(1L);
        assertThat(metrics.attendanceRate()).isEqualTo(80.0);
        assertThat(metrics.salesByBatch()).hasSize(2);
        assertThat(metrics.salesByBatch().get(0).revenueCents()).isEqualTo(50000L);
        assertThat(metrics.salesByBatch().get(0).soldOut()).isTrue();
    }

    @Test
    void shouldReturnZeroAttendanceRateWhenNoRegistrationsExist() {
        User org = new User("Org", "org@gately.app", "hash", Role.ORGANIZER);
        org.setId(UUID.randomUUID());

        Instant now = Instant.now();
        Event event = new Event(org, "Vazio", "Desc", "SP", now, now.plus(5, ChronoUnit.HOURS), null);
        event.setId(UUID.randomUUID());

        when(eventService.getOwnedEvent(event.getId(), org.getId())).thenReturn(event);
        when(batchRepository.findAllByEventIdOrderByStartsAtAsc(event.getId())).thenReturn(List.of());
        when(registrationRepository.countByBatchEventIdAndStatus(event.getId(), RegistrationStatus.CONFIRMED)).thenReturn(0L);
        when(checkInRepository.countByRegistrationBatchEventId(event.getId())).thenReturn(0L);

        EventMetricsResponse metrics = metricsService.getEventMetrics(event.getId(), org.getId());
        assertThat(metrics.attendanceRate()).isEqualTo(0.0);
    }
}
package com.gately.api.application.service;

import com.gately.api.application.dto.metrics.BatchSalesMetric;
import com.gately.api.application.dto.metrics.EventMetricsResponse;
import com.gately.api.domain.enums.RegistrationStatus;
import com.gately.api.domain.model.Batch;
import com.gately.api.domain.model.Event;
import com.gately.api.infra.persistence.BatchRepository;
import com.gately.api.infra.persistence.CheckInRepository;
import com.gately.api.infra.persistence.RegistrationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;

@Service
public class MetricsService {

    private final EventService eventService;
    private final BatchRepository batchRepository;
    private final RegistrationRepository registrationRepository;
    private final CheckInRepository checkInRepository;

    public MetricsService(
            EventService eventService,
            BatchRepository batchRepository,
            RegistrationRepository registrationRepository,
            CheckInRepository checkInRepository
    ) {
        this.eventService = eventService;
        this.batchRepository = batchRepository;
        this.registrationRepository = registrationRepository;
        this.checkInRepository = checkInRepository;
    }

    @Transactional(readOnly = true)
    public EventMetricsResponse getEventMetrics(UUID eventId, UUID organizerId) {
        Event event = eventService.getOwnedEvent(eventId, organizerId);
        List<Batch> batches = batchRepository.findAllByEventIdOrderByStartsAtAsc(eventId);

        long totalRegistrations = registrationRepository.countByBatchEventIdAndStatus(
                eventId, RegistrationStatus.CONFIRMED
        );
        long totalCheckedIn = checkInRepository.countByRegistrationBatchEventId(eventId);
        long soldOutBatches = batches.stream().filter(Batch::isSoldOut).count();

        double attendanceRate = totalRegistrations == 0
                ? 0.0
                : BigDecimal.valueOf((totalCheckedIn * 100.0) / totalRegistrations)
                        .setScale(2, RoundingMode.HALF_UP)
                        .doubleValue();

        List<BatchSalesMetric> salesByBatch = batches.stream()
                .map(BatchSalesMetric::from)
                .toList();

        return new EventMetricsResponse(
                event.getId(),
                event.getTitle(),
                totalRegistrations,
                totalCheckedIn,
                soldOutBatches,
                attendanceRate,
                salesByBatch
        );
    }
}
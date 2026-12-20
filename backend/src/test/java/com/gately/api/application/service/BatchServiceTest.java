package com.gately.api.application.service;

import com.gately.api.application.dto.batch.BatchResponse;
import com.gately.api.application.dto.batch.CreateBatchRequest;
import com.gately.api.application.dto.batch.UpdateBatchRequest;
import com.gately.api.domain.enums.Role;
import com.gately.api.domain.exception.BadRequestException;
import com.gately.api.domain.exception.ForbiddenException;
import com.gately.api.domain.model.Batch;
import com.gately.api.domain.model.Event;
import com.gately.api.domain.model.User;
import com.gately.api.infra.persistence.BatchRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BatchServiceTest {

    @Mock
    private BatchRepository batchRepository;

    @Mock
    private EventService eventService;

    @InjectMocks
    private BatchService batchService;

    private User organizer;
    private Event event;
    private Instant startsAt;
    private Instant endsAt;

    @BeforeEach
    void setUp() {
        organizer = new User("Org", "org@gately.app", "hash", Role.ORGANIZER);
        organizer.setId(UUID.randomUUID());

        startsAt = Instant.now();
        endsAt = startsAt.plus(5, ChronoUnit.DAYS);

        event = new Event(organizer, "Evento", "Desc", "SP", endsAt, endsAt.plus(1, ChronoUnit.DAYS), null);
        event.setId(UUID.randomUUID());
    }

    @Test
    void shouldCreateAndUpdateBatchSuccessfully() {
        when(eventService.getOwnedEvent(event.getId(), organizer.getId())).thenReturn(event);
        when(batchRepository.save(any(Batch.class))).thenAnswer(inv -> {
            Batch b = inv.getArgument(0);
            if (b.getId() == null) b.setId(UUID.randomUUID());
            return b;
        });

        BatchResponse created = batchService.createBatch(
                event.getId(),
                new CreateBatchRequest("1º Lote", 50, 4900L, startsAt, endsAt),
                organizer.getId()
        );
        assertThat(created.capacity()).isEqualTo(50);
        assertThat(created.remainingSlots()).isEqualTo(50);

        Batch existing = new Batch(event, "1º Lote", 50, 4900L, startsAt, endsAt);
        existing.setId(UUID.randomUUID());
        existing.setSoldCount(10);

        when(batchRepository.findByIdWithEvent(existing.getId())).thenReturn(Optional.of(existing));

        BatchResponse updated = batchService.updateBatch(
                existing.getId(),
                new UpdateBatchRequest("1º Lote Extra", 80, 5900L, startsAt, endsAt),
                organizer.getId()
        );
        assertThat(updated.capacity()).isEqualTo(80);
        assertThat(updated.remainingSlots()).isEqualTo(70);
    }

    @Test
    void shouldRejectCapacityBelowSoldCountInvalidDatesAndWrongOwner() {
        Batch existing = new Batch(event, "1º Lote", 20, 4900L, startsAt, endsAt);
        existing.setId(UUID.randomUUID());
        existing.setSoldCount(15);

        when(batchRepository.findByIdWithEvent(existing.getId())).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> batchService.updateBatch(
                existing.getId(),
                new UpdateBatchRequest("1º Lote", 10, 4900L, startsAt, endsAt),
                organizer.getId()
        ))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("15");

        assertThatThrownBy(() -> batchService.updateBatch(
                existing.getId(),
                new UpdateBatchRequest("1º Lote", 25, 4900L, startsAt, endsAt),
                UUID.randomUUID()
        )).isInstanceOf(ForbiddenException.class);

        assertThatThrownBy(() -> batchService.createBatch(
                event.getId(),
                new CreateBatchRequest("Inválido", 10, 0L, endsAt, startsAt),
                organizer.getId()
        )).isInstanceOf(BadRequestException.class);
    }
}
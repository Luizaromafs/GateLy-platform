package com.gately.api.application.service;

import com.gately.api.application.dto.batch.BatchResponse;
import com.gately.api.application.dto.batch.CreateBatchRequest;
import com.gately.api.application.dto.batch.UpdateBatchRequest;
import com.gately.api.domain.enums.EventStatus;
import com.gately.api.domain.exception.BadRequestException;
import com.gately.api.domain.exception.ForbiddenException;
import com.gately.api.domain.exception.ResourceNotFoundException;
import com.gately.api.domain.model.Batch;
import com.gately.api.domain.model.Event;
import com.gately.api.infra.persistence.BatchRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class BatchService {

    private final BatchRepository batchRepository;
    private final EventService eventService;

    public BatchService(BatchRepository batchRepository, EventService eventService) {
        this.batchRepository = batchRepository;
        this.eventService = eventService;
    }

    @Transactional
    public BatchResponse createBatch(UUID eventId, CreateBatchRequest request, UUID organizerId) {
        validateBatchDates(request.startsAt(), request.endsAt());
        Event event = eventService.getOwnedEvent(eventId, organizerId);

        if (event.getStatus() == EventStatus.CANCELLED) {
            throw new BadRequestException("Não é possível criar lotes para um evento cancelado.");
        }

        Batch batch = new Batch(
                event,
                request.name().trim(),
                request.capacity(),
                request.priceCents(),
                request.startsAt(),
                request.endsAt()
        );

        Batch saved = batchRepository.save(batch);
        return BatchResponse.from(saved);
    }

    @Transactional
    public BatchResponse updateBatch(UUID batchId, UpdateBatchRequest request, UUID organizerId) {
        validateBatchDates(request.startsAt(), request.endsAt());

        Batch batch = batchRepository.findByIdWithEvent(batchId)
                .orElseThrow(() -> new ResourceNotFoundException("Lote não encontrado."));

        if (!batch.getEvent().isOwnedBy(organizerId)) {
            throw new ForbiddenException("Você não tem permissão para alterar este lote.");
        }

        if (batch.getEvent().getStatus() == EventStatus.CANCELLED) {
            throw new BadRequestException("Não é possível editar lotes de um evento cancelado.");
        }

        if (request.capacity() < batch.getSoldCount()) {
            throw new BadRequestException(
                    "A capacidade do lote não pode ser menor que a quantidade já vendida (" + batch.getSoldCount() + ")."
            );
        }

        batch.setName(request.name().trim());
        batch.setCapacity(request.capacity());
        batch.setPriceCents(request.priceCents());
        batch.setStartsAt(request.startsAt());
        batch.setEndsAt(request.endsAt());

        Batch saved = batchRepository.save(batch);
        return BatchResponse.from(saved);
    }

    private void validateBatchDates(Instant startsAt, Instant endsAt) {
        if (!endsAt.isAfter(startsAt)) {
            throw new BadRequestException("A data de término do lote deve ser posterior à data de início.");
        }
    }
}
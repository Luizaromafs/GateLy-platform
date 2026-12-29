package com.gately.api.application.service;

import com.gately.api.application.dto.batch.BatchResponse;
import com.gately.api.application.dto.event.CreateEventRequest;
import com.gately.api.application.dto.event.EventResponse;
import com.gately.api.application.dto.event.UpdateEventRequest;
import com.gately.api.domain.enums.EventStatus;
import com.gately.api.domain.exception.BadRequestException;
import com.gately.api.domain.exception.ConflictException;
import com.gately.api.domain.exception.ForbiddenException;
import com.gately.api.domain.exception.ResourceNotFoundException;
import com.gately.api.domain.model.Event;
import com.gately.api.domain.model.User;
import com.gately.api.infra.persistence.BatchRepository;
import com.gately.api.infra.persistence.EventRepository;
import com.gately.api.infra.persistence.EventStaffRepository;
import com.gately.api.infra.persistence.RegistrationRepository;
import com.gately.api.infra.persistence.UserRepository;
import com.gately.api.infra.security.AuthenticatedUser;
import jakarta.persistence.criteria.JoinType;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class EventService {

    private final EventRepository eventRepository;
    private final BatchRepository batchRepository;
    private final UserRepository userRepository;
    private final RegistrationRepository registrationRepository;
    private final EventStaffRepository eventStaffRepository;

    public EventService(
            EventRepository eventRepository,
            BatchRepository batchRepository,
            UserRepository userRepository,
            RegistrationRepository registrationRepository,
            EventStaffRepository eventStaffRepository
    ) {
        this.eventRepository = eventRepository;
        this.batchRepository = batchRepository;
        this.userRepository = userRepository;
        this.registrationRepository = registrationRepository;
        this.eventStaffRepository = eventStaffRepository;
    }

    @Transactional
    public EventResponse createEvent(CreateEventRequest request, UUID organizerId) {
        validateEventDates(request.startsAt(), request.endsAt());

        User organizer = userRepository.findById(organizerId)
                .orElseThrow(() -> new ResourceNotFoundException("Organizador não encontrado."));

        Event event = new Event(
                organizer,
                request.title().trim(),
                trimOrNull(request.description()),
                request.location().trim(),
                request.startsAt(),
                request.endsAt(),
                trimOrNull(request.bannerUrl())
        );

        Event saved = eventRepository.save(event);
        return EventResponse.from(saved, List.of());
    }

    @Transactional
    public EventResponse updateEvent(UUID eventId, UpdateEventRequest request, UUID organizerId) {
        validateEventDates(request.startsAt(), request.endsAt());
        Event event = getOwnedEvent(eventId, organizerId);

        if (event.getStatus() == EventStatus.CANCELLED) {
            throw new BadRequestException("Não é possível editar um evento cancelado.");
        }

        event.setTitle(request.title().trim());
        event.setDescription(trimOrNull(request.description()));
        event.setLocation(request.location().trim());
        event.setStartsAt(request.startsAt());
        event.setEndsAt(request.endsAt());
        event.setBannerUrl(trimOrNull(request.bannerUrl()));

        Event saved = eventRepository.save(event);
        return toEventResponse(saved);
    }

    @Transactional
    public void deleteEvent(UUID eventId, UUID organizerId) {
        Event event = getOwnedEvent(eventId, organizerId);

        if (registrationRepository.existsByBatchEventId(eventId)) {
            throw new ConflictException("Não é possível excluir um evento que já possui inscrições confirmadas.");
        }

        eventRepository.delete(event);
    }

    @Transactional
    public EventResponse publishEvent(UUID eventId, UUID organizerId) {
        Event event = getOwnedEvent(eventId, organizerId);

        if (event.getStatus() == EventStatus.CANCELLED) {
            throw new BadRequestException("Não é possível publicar um evento cancelado.");
        }

        event.publish();
        Event saved = eventRepository.save(event);
        return toEventResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<EventResponse> listPublicEvents(String search, String location, Instant from, Instant to) {
        List<Specification<Event>> specs = new ArrayList<>();

        specs.add((root, query, cb) -> {
            if (query != null && Long.class != query.getResultType() && long.class != query.getResultType()) {
                root.fetch("organizer", JoinType.INNER);
            }
            return cb.equal(root.get("status"), EventStatus.PUBLISHED);
        });

        if (search != null && !search.isBlank()) {
            String pattern = "%" + escapeLikePattern(search.trim().toLowerCase(Locale.ROOT)) + "%";
            specs.add((root, query, cb) -> cb.or(
                    cb.like(cb.lower(root.get("title")), pattern, '\\'),
                    cb.like(cb.lower(cb.coalesce(root.get("description"), "")), pattern, '\\'),
                    cb.like(cb.lower(root.get("location")), pattern, '\\')
            ));
        }

        if (location != null && !location.isBlank()) {
            String locationPattern = "%" + escapeLikePattern(location.trim().toLowerCase(Locale.ROOT)) + "%";
            specs.add((root, query, cb) -> cb.like(cb.lower(root.get("location")), locationPattern, '\\'));
        }

        if (from != null) {
            specs.add((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("startsAt"), from));
        }

        if (to != null) {
            specs.add((root, query, cb) -> cb.lessThanOrEqualTo(root.get("startsAt"), to));
        }

        List<Event> events = eventRepository.findAll(
                Specification.allOf(specs),
                Sort.by(Sort.Direction.ASC, "startsAt")
        );

        return mapEventsWithBatches(events);
    }

    @Transactional(readOnly = true)
    public EventResponse getEventById(UUID eventId, Optional<AuthenticatedUser> requester) {
        Event event = eventRepository.findWithOrganizerById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Evento não encontrado."));

        if (event.getStatus() != EventStatus.PUBLISHED) {
            boolean allowed = requester
                    .map(user -> event.isOwnedBy(user.getId())
                            || eventStaffRepository.existsByIdEventIdAndIdUserId(eventId, user.getId()))
                    .orElse(false);

            if (!allowed) {
                throw new ResourceNotFoundException("Evento não encontrado.");
            }
        }

        return toEventResponse(event);
    }

    @Transactional(readOnly = true)
    public List<EventResponse> listOrganizerEvents(UUID organizerId) {
        List<Event> events = eventRepository.findAllByOrganizerIdOrderByCreatedAtDesc(organizerId);
        return mapEventsWithBatches(events);
    }

    @Transactional(readOnly = true)
    public List<EventResponse> listAccessibleCheckInEvents(UUID userId) {
        List<Event> events = eventRepository.findAccessibleForCheckIn(userId, EventStatus.PUBLISHED);
        return mapEventsWithBatches(events);
    }

    public Event getOwnedEvent(UUID eventId, UUID organizerId) {
        Event event = eventRepository.findWithOrganizerById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Evento não encontrado."));
        if (!event.isOwnedBy(organizerId)) {
            throw new ForbiddenException("Você não tem permissão para gerenciar este evento.");
        }
        return event;
    }

    private EventResponse toEventResponse(Event event) {
        List<BatchResponse> batches = batchRepository.findAllByEventIdOrderByStartsAtAsc(event.getId()).stream()
                .map(BatchResponse::from)
                .toList();
        return EventResponse.from(event, batches);
    }

    private List<EventResponse> mapEventsWithBatches(List<Event> events) {
        if (events.isEmpty()) {
            return List.of();
        }
        List<UUID> eventIds = events.stream().map(Event::getId).toList();
        Map<UUID, List<BatchResponse>> batchesByEvent = batchRepository.findAllByEventIdInOrderByStartsAtAsc(eventIds)
                .stream()
                .collect(Collectors.groupingBy(
                        batch -> batch.getEvent().getId(),
                        Collectors.mapping(BatchResponse::from, Collectors.toList())
                ));

        return events.stream()
                .map(event -> EventResponse.from(event, batchesByEvent.getOrDefault(event.getId(), List.of())))
                .toList();
    }

    private void validateEventDates(Instant startsAt, Instant endsAt) {
        if (!endsAt.isAfter(startsAt)) {
            throw new BadRequestException("A data de término do evento deve ser posterior à data de início.");
        }
    }

    private String trimOrNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    String escapeLikePattern(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}
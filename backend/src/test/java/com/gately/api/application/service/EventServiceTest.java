package com.gately.api.application.service;

import com.gately.api.application.dto.event.CreateEventRequest;
import com.gately.api.application.dto.event.EventResponse;
import com.gately.api.application.dto.event.UpdateEventRequest;
import com.gately.api.domain.enums.EventStatus;
import com.gately.api.domain.enums.Role;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventServiceTest {

    @Mock
    private EventRepository eventRepository;

    @Mock
    private BatchRepository batchRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private RegistrationRepository registrationRepository;

    @Mock
    private EventStaffRepository eventStaffRepository;

    @InjectMocks
    private EventService eventService;

    private User organizer;
    private Event draftEvent;
    private Instant startsAt;
    private Instant endsAt;

    @BeforeEach
    void setUp() {
        organizer = new User("Org", "org@gately.app", "hash", Role.ORGANIZER);
        organizer.setId(UUID.randomUUID());

        startsAt = Instant.now().plus(10, ChronoUnit.DAYS);
        endsAt = startsAt.plus(6, ChronoUnit.HOURS);

        draftEvent = new Event(organizer, "Gately Conf", "Desc", "São Paulo", startsAt, endsAt, null);
        draftEvent.setId(UUID.randomUUID());
        draftEvent.setCreatedAt(Instant.now());
    }

    @Test
    void shouldCreateUpdatePublishAndDeleteEvent() {
        when(userRepository.findById(organizer.getId())).thenReturn(Optional.of(organizer));
        when(eventRepository.save(any(Event.class))).thenAnswer(inv -> {
            Event e = inv.getArgument(0);
            if (e.getId() == null) e.setId(UUID.randomUUID());
            return e;
        });

        EventResponse created = eventService.createEvent(
                new CreateEventRequest("  Gately Conf ", "  Desc ", " SP ", startsAt, endsAt, " "),
                organizer.getId()
        );
        assertThat(created.title()).isEqualTo("Gately Conf");
        assertThat(created.status()).isEqualTo(EventStatus.DRAFT);
        assertThat(created.bannerUrl()).isNull();

        when(eventRepository.findWithOrganizerById(draftEvent.getId())).thenReturn(Optional.of(draftEvent));
        when(batchRepository.findAllByEventIdOrderByStartsAtAsc(draftEvent.getId())).thenReturn(List.of());

        EventResponse updated = eventService.updateEvent(
                draftEvent.getId(),
                new UpdateEventRequest("Novo Título", "Nova desc", "Rio", startsAt, endsAt, "https://img.test/b.png"),
                organizer.getId()
        );
        assertThat(updated.title()).isEqualTo("Novo Título");
        assertThat(updated.bannerUrl()).isEqualTo("https://img.test/b.png");

        EventResponse published = eventService.publishEvent(draftEvent.getId(), organizer.getId());
        assertThat(published.status()).isEqualTo(EventStatus.PUBLISHED);

        when(registrationRepository.existsByBatchEventId(draftEvent.getId())).thenReturn(false);
        eventService.deleteEvent(draftEvent.getId(), organizer.getId());
        verify(eventRepository).delete(draftEvent);
    }

    @Test
    void shouldRejectInvalidDatesWrongOwnerAndDeletingEventWithRegistrations() {
        assertThatThrownBy(() -> eventService.createEvent(
                new CreateEventRequest("Evento", "Desc", "SP", endsAt, startsAt, null),
                organizer.getId()
        )).isInstanceOf(BadRequestException.class);

        when(eventRepository.findWithOrganizerById(draftEvent.getId())).thenReturn(Optional.of(draftEvent));

        UUID otherOrganizerId = UUID.randomUUID();
        assertThatThrownBy(() -> eventService.publishEvent(draftEvent.getId(), otherOrganizerId))
                .isInstanceOf(ForbiddenException.class);

        when(registrationRepository.existsByBatchEventId(draftEvent.getId())).thenReturn(true);
        assertThatThrownBy(() -> eventService.deleteEvent(draftEvent.getId(), organizer.getId()))
                .isInstanceOf(ConflictException.class);

        draftEvent.cancel();
        assertThatThrownBy(() -> eventService.publishEvent(draftEvent.getId(), organizer.getId()))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> eventService.updateEvent(
                draftEvent.getId(),
                new UpdateEventRequest("T", "D", "L", startsAt, endsAt, null),
                organizer.getId()
        )).isInstanceOf(BadRequestException.class);
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldHideDraftFromPublicAndListPublicOrganizerAndStaffEvents() {
        when(eventRepository.findWithOrganizerById(draftEvent.getId())).thenReturn(Optional.of(draftEvent));
        when(batchRepository.findAllByEventIdOrderByStartsAtAsc(draftEvent.getId())).thenReturn(List.of());

        assertThatThrownBy(() -> eventService.getEventById(draftEvent.getId(), Optional.empty()))
                .isInstanceOf(ResourceNotFoundException.class);

        EventResponse asOwner = eventService.getEventById(draftEvent.getId(), Optional.of(AuthenticatedUser.from(organizer)));
        assertThat(asOwner.id()).isEqualTo(draftEvent.getId());

        draftEvent.publish();
        EventResponse asAnonymous = eventService.getEventById(draftEvent.getId(), Optional.empty());
        assertThat(asAnonymous.status()).isEqualTo(EventStatus.PUBLISHED);

        when(eventRepository.findAll(any(Specification.class), any(Sort.class))).thenReturn(List.of(draftEvent));
        when(batchRepository.findAllByEventIdInOrderByStartsAtAsc(List.of(draftEvent.getId()))).thenReturn(List.of());
        assertThat(eventService.listPublicEvents("Gately", "SP", startsAt.minusSeconds(60), endsAt)).hasSize(1);

        when(eventRepository.findAllByOrganizerIdOrderByCreatedAtDesc(organizer.getId())).thenReturn(List.of(draftEvent));
        assertThat(eventService.listOrganizerEvents(organizer.getId())).hasSize(1);

        when(eventRepository.findAccessibleForCheckIn(organizer.getId(), EventStatus.PUBLISHED)).thenReturn(List.of());
        assertThat(eventService.listAccessibleCheckInEvents(organizer.getId())).isEmpty();

        assertThat(eventService.escapeLikePattern("100%_off\\deal")).isEqualTo("100\\%\\_off\\\\deal");
    }
}
package com.gately.api.application.service;

import com.gately.api.application.dto.checkin.CheckInRequest;
import com.gately.api.application.dto.checkin.CheckInResponse;
import com.gately.api.domain.enums.RegistrationStatus;
import com.gately.api.domain.enums.Role;
import com.gately.api.domain.exception.BadRequestException;
import com.gately.api.domain.exception.ConflictException;
import com.gately.api.domain.exception.ForbiddenException;
import com.gately.api.domain.exception.ResourceNotFoundException;
import com.gately.api.domain.model.Batch;
import com.gately.api.domain.model.CheckIn;
import com.gately.api.domain.model.Event;
import com.gately.api.domain.model.Registration;
import com.gately.api.domain.model.User;
import com.gately.api.infra.persistence.CheckInRepository;
import com.gately.api.infra.persistence.EventRepository;
import com.gately.api.infra.persistence.EventStaffRepository;
import com.gately.api.infra.persistence.RegistrationRepository;
import com.gately.api.infra.persistence.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CheckInServiceTest {

    @Mock
    private EventRepository eventRepository;

    @Mock
    private EventStaffRepository eventStaffRepository;

    @Mock
    private RegistrationRepository registrationRepository;

    @Mock
    private CheckInRepository checkInRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CheckInService checkInService;

    private User organizer;
    private User staff;
    private User participant;
    private Event targetEvent;
    private Event otherEvent;
    private Registration validRegistration;

    @BeforeEach
    void setUp() {
        organizer = new User("Org", "org@gately.app", "hash", Role.ORGANIZER);
        organizer.setId(UUID.randomUUID());

        staff = new User("Porteiro Staff", "staff@gately.app", "hash", Role.STAFF);
        staff.setId(UUID.randomUUID());

        participant = new User("Carlos Participante", "carlos@gately.app", "hash", Role.PARTICIPANT);
        participant.setId(UUID.randomUUID());

        Instant now = Instant.now();
        targetEvent = new Event(organizer, "Gately Live", "Desc", "SP", now, now.plus(4, ChronoUnit.HOURS), null);
        targetEvent.setId(UUID.randomUUID());
        targetEvent.publish();

        otherEvent = new Event(organizer, "Outro Evento", "Desc", "RJ", now, now.plus(4, ChronoUnit.HOURS), null);
        otherEvent.setId(UUID.randomUUID());
        otherEvent.publish();

        Batch batch = new Batch(targetEvent, "1º Lote", 50, 0L, now.minus(1, ChronoUnit.DAYS), now.plus(1, ChronoUnit.DAYS));
        batch.setId(UUID.randomUUID());

        validRegistration = new Registration(batch, participant, "GTL-valid-qr-token");
        validRegistration.setId(UUID.randomUUID());
    }

    @Test
    void shouldApproveCheckInForAuthorizedStaff() {
        when(eventRepository.findWithOrganizerById(targetEvent.getId())).thenReturn(Optional.of(targetEvent));
        when(eventStaffRepository.existsByIdEventIdAndIdUserId(targetEvent.getId(), staff.getId())).thenReturn(true);
        when(registrationRepository.findByQrTokenWithDetails("GTL-valid-qr-token"))
                .thenReturn(Optional.of(validRegistration));
        when(checkInRepository.findByRegistrationId(validRegistration.getId())).thenReturn(Optional.empty());
        when(userRepository.findById(staff.getId())).thenReturn(Optional.of(staff));
        when(checkInRepository.saveAndFlush(any(CheckIn.class))).thenAnswer(inv -> {
            CheckIn ci = inv.getArgument(0);
            ci.setId(UUID.randomUUID());
            return ci;
        });

        CheckInResponse response = checkInService.checkIn(
                new CheckInRequest("GTL-valid-qr-token", targetEvent.getId()),
                staff.getId()
        );

        assertThat(response.registrationId()).isEqualTo(validRegistration.getId());
        assertThat(response.participantName()).isEqualTo("Carlos Participante");
        assertThat(response.checkedInAt()).isNotNull();
        assertThat(response.message()).contains("Entrada liberada");
    }

    @Test
    void shouldThrowConflictWithPreviousTimestampWhenTicketAlreadyCheckedIn() {
        Instant previousTime = Instant.parse("2026-12-20T20:15:30Z");
        CheckIn existing = new CheckIn(validRegistration, staff);
        existing.setId(UUID.randomUUID());
        existing.setCheckedInAt(previousTime);

        when(eventRepository.findWithOrganizerById(targetEvent.getId())).thenReturn(Optional.of(targetEvent));
        when(registrationRepository.findByQrTokenWithDetails("GTL-valid-qr-token"))
                .thenReturn(Optional.of(validRegistration));
        when(checkInRepository.findByRegistrationId(validRegistration.getId())).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> checkInService.checkIn(
                new CheckInRequest("GTL-valid-qr-token", targetEvent.getId()),
                organizer.getId()
        ))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Ingresso já utilizado em")
                .satisfies(ex -> {
                    ConflictException conflict = (ConflictException) ex;
                    assertThat(conflict.getDetails()).anyMatch(d -> d.contains(previousTime.toString()));
                    assertThat(conflict.getDetails()).anyMatch(d -> d.contains("Carlos Participante"));
                });
    }

    @Test
    void shouldCatchDataIntegrityViolationOnConcurrentDuplicateCheckInAndReturnPreviousTimestamp() {
        Instant winningTime = Instant.parse("2026-12-20T20:20:00Z");
        CheckIn winningCheckIn = new CheckIn(validRegistration, staff);
        winningCheckIn.setCheckedInAt(winningTime);

        when(eventRepository.findWithOrganizerById(targetEvent.getId())).thenReturn(Optional.of(targetEvent));
        when(eventStaffRepository.existsByIdEventIdAndIdUserId(targetEvent.getId(), staff.getId())).thenReturn(true);
        when(registrationRepository.findByQrTokenWithDetails("GTL-valid-qr-token"))
                .thenReturn(Optional.of(validRegistration));
        when(checkInRepository.findByRegistrationId(validRegistration.getId()))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(winningCheckIn));
        when(userRepository.findById(staff.getId())).thenReturn(Optional.of(staff));
        when(checkInRepository.saveAndFlush(any(CheckIn.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key value violates unique constraint uq_check_ins_registration_id"));

        assertThatThrownBy(() -> checkInService.checkIn(
                new CheckInRequest("GTL-valid-qr-token", targetEvent.getId()),
                staff.getId()
        ))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Ingresso já utilizado em")
                .satisfies(ex -> {
                    ConflictException conflict = (ConflictException) ex;
                    assertThat(conflict.getDetails()).anyMatch(d -> d.contains(winningTime.toString()));
                });
    }

    @Test
    void shouldThrowBadRequestWhenTicketIsCancelled() {
        validRegistration.setStatus(RegistrationStatus.CANCELLED);

        when(eventRepository.findWithOrganizerById(targetEvent.getId())).thenReturn(Optional.of(targetEvent));
        when(registrationRepository.findByQrTokenWithDetails("GTL-valid-qr-token"))
                .thenReturn(Optional.of(validRegistration));

        assertThatThrownBy(() -> checkInService.checkIn(
                new CheckInRequest("GTL-valid-qr-token", targetEvent.getId()),
                organizer.getId()
        ))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("cancelado");
    }

    @Test
    void shouldThrowBadRequestWhenTicketBelongsToAnotherEvent() {
        when(eventRepository.findWithOrganizerById(otherEvent.getId())).thenReturn(Optional.of(otherEvent));
        when(registrationRepository.findByQrTokenWithDetails("GTL-valid-qr-token"))
                .thenReturn(Optional.of(validRegistration));

        assertThatThrownBy(() -> checkInService.checkIn(
                new CheckInRequest("GTL-valid-qr-token", otherEvent.getId()),
                organizer.getId()
        ))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("outro evento");
    }

    @Test
    void shouldThrowNotFoundWhenQrTokenDoesNotExist() {
        when(eventRepository.findWithOrganizerById(targetEvent.getId())).thenReturn(Optional.of(targetEvent));
        when(registrationRepository.findByQrTokenWithDetails("INVALID")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> checkInService.checkIn(
                new CheckInRequest("INVALID", targetEvent.getId()),
                organizer.getId()
        ))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("inválido");
    }

    @Test
    void shouldThrowForbiddenWhenOperatorIsNotAuthorizedForEvent() {
        UUID unauthorizedUserId = UUID.randomUUID();
        when(eventRepository.findWithOrganizerById(targetEvent.getId())).thenReturn(Optional.of(targetEvent));
        when(eventStaffRepository.existsByIdEventIdAndIdUserId(targetEvent.getId(), unauthorizedUserId))
                .thenReturn(false);

        assertThatThrownBy(() -> checkInService.checkIn(
                new CheckInRequest("GTL-valid-qr-token", targetEvent.getId()),
                unauthorizedUserId
        ))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void shouldRejectCheckInWhenEventIsCancelled() {
        targetEvent.cancel();
        when(eventRepository.findWithOrganizerById(targetEvent.getId())).thenReturn(Optional.of(targetEvent));

        assertThatThrownBy(() -> checkInService.checkIn(
                new CheckInRequest("GTL-valid-qr-token", targetEvent.getId()),
                organizer.getId()
        ))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("cancelado");
    }
}
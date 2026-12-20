package com.gately.api.application.service;

import com.gately.api.application.dto.registration.RegistrationResponse;
import com.gately.api.application.event.TicketIssuedEvent;
import com.gately.api.domain.enums.EventStatus;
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
import com.gately.api.infra.persistence.BatchRepository;
import com.gately.api.infra.persistence.CheckInRepository;
import com.gately.api.infra.persistence.RegistrationRepository;
import com.gately.api.infra.persistence.UserRepository;
import com.gately.api.infra.security.AuthenticatedUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RegistrationServiceTest {

    @Mock
    private BatchRepository batchRepository;

    @Mock
    private RegistrationRepository registrationRepository;

    @Mock
    private CheckInRepository checkInRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private QrCodeService qrCodeService;

    @Mock
    private CertificateService certificateService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private RegistrationService registrationService;

    private User organizer;
    private User participant;
    private Event publishedEvent;
    private Batch activeBatch;

    @BeforeEach
    void setUp() {
        organizer = new User("Org", "org@gately.app", "hash", Role.ORGANIZER);
        organizer.setId(UUID.randomUUID());

        participant = new User("João Participante", "joao@gately.app", "hash", Role.PARTICIPANT);
        participant.setId(UUID.randomUUID());

        Instant now = Instant.now();
        publishedEvent = new Event(organizer, "Gately Conf", "Desc", "São Paulo",
                now.plus(5, ChronoUnit.DAYS), now.plus(6, ChronoUnit.DAYS), null);
        publishedEvent.setId(UUID.randomUUID());
        publishedEvent.publish();

        activeBatch = new Batch(publishedEvent, "1º Lote", 10, 5000L,
                now.minus(1, ChronoUnit.HOURS), now.plus(3, ChronoUnit.DAYS));
        activeBatch.setId(UUID.randomUUID());
    }

    @Test
    void shouldThrowConflictExceptionWhenBatchIsSoldOut() {
        activeBatch.setCapacity(2);
        activeBatch.setSoldCount(2);

        when(batchRepository.findByIdWithPessimisticLock(activeBatch.getId())).thenReturn(Optional.of(activeBatch));

        assertThatThrownBy(() -> registrationService.registerInBatch(activeBatch.getId(), participant.getId()))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Lote esgotado");

        verify(batchRepository).findByIdWithPessimisticLock(activeBatch.getId());
        verify(registrationRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void shouldRegisterParticipantUsingPessimisticLockAndPublishAsyncTicketEvent() {
        when(batchRepository.findByIdWithPessimisticLock(activeBatch.getId())).thenReturn(Optional.of(activeBatch));
        when(registrationRepository.existsByBatchIdAndParticipantIdAndStatus(
                activeBatch.getId(), participant.getId(), RegistrationStatus.CONFIRMED)).thenReturn(false);
        when(userRepository.findById(participant.getId())).thenReturn(Optional.of(participant));
        when(batchRepository.save(any(Batch.class))).thenAnswer(inv -> inv.getArgument(0));
        when(registrationRepository.save(any(Registration.class))).thenAnswer(inv -> {
            Registration reg = inv.getArgument(0);
            reg.setId(UUID.randomUUID());
            reg.setCreatedAt(Instant.now());
            return reg;
        });

        RegistrationResponse response = registrationService.registerInBatch(activeBatch.getId(), participant.getId());

        assertThat(activeBatch.getSoldCount()).isEqualTo(1);
        assertThat(response.status()).isEqualTo(RegistrationStatus.CONFIRMED);
        assertThat(response.qrToken()).startsWith("GTL-");
        assertThat(response.checkedIn()).isFalse();

        ArgumentCaptor<TicketIssuedEvent> eventCaptor = ArgumentCaptor.forClass(TicketIssuedEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue().participantEmail()).isEqualTo("joao@gately.app");
        assertThat(eventCaptor.getValue().qrToken()).isEqualTo(response.qrToken());
    }

    @Test
    void shouldRejectRegistrationWhenEventIsNotPublishedOrOutsideSaleWindow() {
        publishedEvent.setStatus(EventStatus.DRAFT);
        when(batchRepository.findByIdWithPessimisticLock(activeBatch.getId())).thenReturn(Optional.of(activeBatch));

        assertThatThrownBy(() -> registrationService.registerInBatch(activeBatch.getId(), participant.getId()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("não está aberto");

        publishedEvent.publish();
        activeBatch.setStartsAt(Instant.now().plus(2, ChronoUnit.HOURS));
        assertThatThrownBy(() -> registrationService.registerInBatch(activeBatch.getId(), participant.getId()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("ainda não foram iniciadas");

        activeBatch.setStartsAt(Instant.now().minus(5, ChronoUnit.DAYS));
        activeBatch.setEndsAt(Instant.now().minus(1, ChronoUnit.HOURS));
        assertThatThrownBy(() -> registrationService.registerInBatch(activeBatch.getId(), participant.getId()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("encerrado");
    }

    @Test
    void shouldRejectDuplicateRegistrationInSameBatch() {
        when(batchRepository.findByIdWithPessimisticLock(activeBatch.getId())).thenReturn(Optional.of(activeBatch));
        when(registrationRepository.existsByBatchIdAndParticipantIdAndStatus(
                activeBatch.getId(), participant.getId(), RegistrationStatus.CONFIRMED)).thenReturn(true);

        assertThatThrownBy(() -> registrationService.registerInBatch(activeBatch.getId(), participant.getId()))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("já possui uma inscrição");
    }

    @Test
    void shouldReturnMyRegistrationsWithCheckInStatus() {
        Registration reg1 = new Registration(activeBatch, participant, "GTL-1");
        reg1.setId(UUID.randomUUID());
        reg1.setCreatedAt(Instant.now());

        Registration reg2 = new Registration(activeBatch, participant, "GTL-2");
        reg2.setId(UUID.randomUUID());
        reg2.setCreatedAt(Instant.now());

        CheckIn checkIn = new CheckIn(reg1, organizer);
        Instant checkedAt = Instant.now();
        checkIn.setCheckedInAt(checkedAt);

        when(registrationRepository.findAllByParticipantIdWithDetails(participant.getId()))
                .thenReturn(List.of(reg1, reg2));
        when(checkInRepository.findAllByRegistrationIdIn(List.of(reg1.getId(), reg2.getId())))
                .thenReturn(List.of(checkIn));

        List<RegistrationResponse> result = registrationService.getMyRegistrations(participant.getId());

        assertThat(result).hasSize(2);
        assertThat(result.get(0).checkedIn()).isTrue();
        assertThat(result.get(0).checkedInAt()).isEqualTo(checkedAt);
        assertThat(result.get(1).checkedIn()).isFalse();
        assertThat(result.get(1).checkedInAt()).isNull();
    }

    @Test
    void shouldEnforceOwnershipAndStatusOnQrCodeAndCertificate() {
        Registration reg = new Registration(activeBatch, participant, "GTL-token");
        reg.setId(UUID.randomUUID());
        AuthenticatedUser owner = AuthenticatedUser.from(participant);
        AuthenticatedUser stranger = new AuthenticatedUser(UUID.randomUUID(), "Outro", "outro@gately.app", "h", Role.PARTICIPANT);

        when(registrationRepository.findByIdWithDetails(reg.getId())).thenReturn(Optional.of(reg));
        when(qrCodeService.generatePng("GTL-token")).thenReturn(new byte[]{1, 2, 3});

        assertThat(registrationService.getRegistrationQrCode(reg.getId(), owner)).containsExactly(1, 2, 3);
        assertThatThrownBy(() -> registrationService.getRegistrationQrCode(reg.getId(), stranger))
                .isInstanceOf(ForbiddenException.class);

        when(checkInRepository.findByRegistrationId(reg.getId())).thenReturn(Optional.empty());
        assertThatThrownBy(() -> registrationService.getRegistrationCertificate(reg.getId(), owner))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("check-in");

        CheckIn checkIn = new CheckIn(reg, organizer);
        when(checkInRepository.findByRegistrationId(reg.getId())).thenReturn(Optional.of(checkIn));
        when(certificateService.generateCertificatePdf(reg, checkIn)).thenReturn(new byte[]{0x25, 0x50, 0x44, 0x46});
        assertThat(registrationService.getRegistrationCertificate(reg.getId(), owner)).hasSize(4);

        assertThatThrownBy(() -> registrationService.getRegistrationCertificate(reg.getId(), stranger))
                .isInstanceOf(ForbiddenException.class);

        reg.setStatus(RegistrationStatus.CANCELLED);
        assertThatThrownBy(() -> registrationService.getRegistrationQrCode(reg.getId(), owner))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> registrationService.getRegistrationCertificate(reg.getId(), owner))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void shouldThrowNotFoundWhenBatchDoesNotExist() {
        UUID missing = UUID.randomUUID();
        when(batchRepository.findByIdWithPessimisticLock(missing)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> registrationService.registerInBatch(missing, participant.getId()))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
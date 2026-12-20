package com.gately.api.application.service;

import com.gately.api.application.dto.registration.RegistrationResponse;
import com.gately.api.application.event.TicketIssuedEvent;
import com.gately.api.domain.enums.EventStatus;
import com.gately.api.domain.enums.RegistrationStatus;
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
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class RegistrationService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final BatchRepository batchRepository;
    private final RegistrationRepository registrationRepository;
    private final CheckInRepository checkInRepository;
    private final UserRepository userRepository;
    private final QrCodeService qrCodeService;
    private final CertificateService certificateService;
    private final ApplicationEventPublisher eventPublisher;

    public RegistrationService(
            BatchRepository batchRepository,
            RegistrationRepository registrationRepository,
            CheckInRepository checkInRepository,
            UserRepository userRepository,
            QrCodeService qrCodeService,
            CertificateService certificateService,
            ApplicationEventPublisher eventPublisher
    ) {
        this.batchRepository = batchRepository;
        this.registrationRepository = registrationRepository;
        this.checkInRepository = checkInRepository;
        this.userRepository = userRepository;
        this.qrCodeService = qrCodeService;
        this.certificateService = certificateService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public RegistrationResponse registerInBatch(UUID batchId, UUID participantId) {
        // Adquire lock pessimista (SELECT ... FOR UPDATE) na linha do lote até o commit da transação
        Batch batch = batchRepository.findByIdWithPessimisticLock(batchId)
                .orElseThrow(() -> new ResourceNotFoundException("Lote não encontrado."));

        Event event = batch.getEvent();
        if (event.getStatus() != EventStatus.PUBLISHED) {
            throw new BadRequestException("Este evento não está aberto para inscrições no momento.");
        }

        Instant now = Instant.now();
        if (now.isBefore(batch.getStartsAt())) {
            throw new BadRequestException("As vendas deste lote ainda não foram iniciadas.");
        }
        if (now.isAfter(batch.getEndsAt())) {
            throw new BadRequestException("O período de vendas deste lote já foi encerrado.");
        }

        if (!batch.hasAvailableSlots()) {
            throw new ConflictException("Lote esgotado. Não há mais vagas disponíveis neste lote.");
        }

        if (registrationRepository.existsByBatchIdAndParticipantIdAndStatus(
                batchId, participantId, RegistrationStatus.CONFIRMED)) {
            throw new ConflictException("Você já possui uma inscrição confirmada neste lote.");
        }

        User participant = userRepository.findById(participantId)
                .orElseThrow(() -> new ResourceNotFoundException("Participante não encontrado."));

        batch.incrementSoldCount();
        batchRepository.save(batch);

        Registration registration = new Registration(batch, participant, generateQrToken());
        Registration saved = registrationRepository.save(registration);

        eventPublisher.publishEvent(new TicketIssuedEvent(
                saved.getId(),
                participant.getName(),
                participant.getEmail(),
                event.getTitle(),
                event.getLocation(),
                event.getStartsAt(),
                batch.getName(),
                saved.getQrToken()
        ));

        return RegistrationResponse.from(saved, null);
    }

    @Transactional(readOnly = true)
    public List<RegistrationResponse> getMyRegistrations(UUID participantId) {
        List<Registration> registrations = registrationRepository.findAllByParticipantIdWithDetails(participantId);
        if (registrations.isEmpty()) {
            return List.of();
        }

        List<UUID> registrationIds = registrations.stream().map(Registration::getId).toList();
        Map<UUID, CheckIn> checkInsByRegistration = checkInRepository.findAllByRegistrationIdIn(registrationIds)
                .stream()
                .collect(Collectors.toMap(
                        checkIn -> checkIn.getRegistration().getId(),
                        Function.identity()
                ));

        return registrations.stream()
                .map(reg -> RegistrationResponse.from(reg, checkInsByRegistration.get(reg.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public byte[] getRegistrationQrCode(UUID registrationId, AuthenticatedUser requester) {
        Registration registration = registrationRepository.findByIdWithDetails(registrationId)
                .orElseThrow(() -> new ResourceNotFoundException("Inscrição não encontrada."));

        boolean isParticipant = registration.getParticipant().getId().equals(requester.getId());
        boolean isOrganizer = registration.getBatch().getEvent().isOwnedBy(requester.getId());
        if (!isParticipant && !isOrganizer) {
            throw new ForbiddenException("Você não tem permissão para acessar o QR Code deste ingresso.");
        }

        if (registration.getStatus() == RegistrationStatus.CANCELLED) {
            throw new BadRequestException("Este ingresso foi cancelado e não possui QR Code ativo.");
        }

        return qrCodeService.generatePng(registration.getQrToken());
    }

    @Transactional(readOnly = true)
    public byte[] getRegistrationCertificate(UUID registrationId, AuthenticatedUser requester) {
        Registration registration = registrationRepository.findByIdWithDetails(registrationId)
                .orElseThrow(() -> new ResourceNotFoundException("Inscrição não encontrada."));

        if (!registration.getParticipant().getId().equals(requester.getId())) {
            throw new ForbiddenException("Você não tem permissão para baixar o certificado deste ingresso.");
        }

        if (registration.getStatus() == RegistrationStatus.CANCELLED) {
            throw new BadRequestException("Ingressos cancelados não possuem direito a certificado.");
        }

        CheckIn checkIn = checkInRepository.findByRegistrationId(registrationId)
                .orElseThrow(() -> new BadRequestException(
                        "O certificado só fica disponível após a confirmação do check-in no evento."
                ));

        return certificateService.generateCertificatePdf(registration, checkIn);
    }

    private String generateQrToken() {
        byte[] bytes = new byte[24];
        SECURE_RANDOM.nextBytes(bytes);
        return "GTL-" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
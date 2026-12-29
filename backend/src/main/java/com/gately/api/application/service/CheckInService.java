package com.gately.api.application.service;

import com.gately.api.application.dto.checkin.CheckInRequest;
import com.gately.api.application.dto.checkin.CheckInResponse;
import com.gately.api.domain.enums.EventStatus;
import com.gately.api.domain.enums.RegistrationStatus;
import com.gately.api.domain.exception.BadRequestException;
import com.gately.api.domain.exception.ConflictException;
import com.gately.api.domain.exception.ForbiddenException;
import com.gately.api.domain.exception.ResourceNotFoundException;
import com.gately.api.domain.model.CheckIn;
import com.gately.api.domain.model.Event;
import com.gately.api.domain.model.Registration;
import com.gately.api.domain.model.User;
import com.gately.api.domain.result.CheckInOutcome;
import com.gately.api.infra.persistence.CheckInRepository;
import com.gately.api.infra.persistence.EventRepository;
import com.gately.api.infra.persistence.EventStaffRepository;
import com.gately.api.infra.persistence.RegistrationRepository;
import com.gately.api.infra.persistence.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class CheckInService {

    private static final DateTimeFormatter BRAZIL_DATE_TIME =
            DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm:ss").withZone(ZoneId.of("America/Sao_Paulo"));

    private final EventRepository eventRepository;
    private final EventStaffRepository eventStaffRepository;
    private final RegistrationRepository registrationRepository;
    private final CheckInRepository checkInRepository;
    private final UserRepository userRepository;

    public CheckInService(
            EventRepository eventRepository,
            EventStaffRepository eventStaffRepository,
            RegistrationRepository registrationRepository,
            CheckInRepository checkInRepository,
            UserRepository userRepository
    ) {
        this.eventRepository = eventRepository;
        this.eventStaffRepository = eventStaffRepository;
        this.registrationRepository = registrationRepository;
        this.checkInRepository = checkInRepository;
        this.userRepository = userRepository;
    }

    /**
     * Intencionalmente sem @Transactional externo para que a violação da constraint UNIQUE
     * (check_ins.registration_id) em concorrência aborte apenas a transação do saveAndFlush,
     * permitindo consultar o horário do check-in anterior em uma transação limpa.
     */
    public CheckInResponse checkIn(CheckInRequest request, UUID operatorUserId) {
        CheckInOutcome outcome = evaluateAndRecordCheckIn(request, operatorUserId);

        return switch (outcome) {
            case CheckInOutcome.Approved approved -> new CheckInResponse(
                    approved.checkInId(),
                    approved.registrationId(),
                    approved.eventId(),
                    approved.eventTitle(),
                    approved.batchName(),
                    approved.participantName(),
                    approved.participantEmail(),
                    approved.checkedInAt(),
                    "Entrada liberada! Check-in realizado com sucesso."
            );
            case CheckInOutcome.AlreadyCheckedIn duplicate -> throw buildDuplicateCheckInException(duplicate);
            case CheckInOutcome.Invalid invalid when invalid.notFound() ->
                    throw new ResourceNotFoundException(invalid.reason());
            case CheckInOutcome.Invalid invalid -> throw new BadRequestException(invalid.reason());
        };
    }

    private CheckInOutcome evaluateAndRecordCheckIn(CheckInRequest request, UUID operatorUserId) {
        Event targetEvent = eventRepository.findWithOrganizerById(request.eventId())
                .orElseThrow(() -> new ResourceNotFoundException("Evento não encontrado."));

        boolean authorized = targetEvent.isOwnedBy(operatorUserId)
                || eventStaffRepository.existsByIdEventIdAndIdUserId(targetEvent.getId(), operatorUserId);
        if (!authorized) {
            throw new ForbiddenException("Você não está autorizado a realizar check-in neste evento.");
        }

        if (targetEvent.getStatus() == EventStatus.CANCELLED) {
            return new CheckInOutcome.Invalid("Este evento foi cancelado e não permite check-in.", false);
        }

        Optional<Registration> registrationOpt = registrationRepository
                .findByQrTokenWithDetails(request.qrToken().trim());
        if (registrationOpt.isEmpty()) {
            return new CheckInOutcome.Invalid("Ingresso inválido ou não encontrado.", true);
        }

        Registration registration = registrationOpt.get();
        Event ticketEvent = registration.getBatch().getEvent();

        if (!ticketEvent.getId().equals(request.eventId())) {
            return new CheckInOutcome.Invalid("Este ingresso pertence a outro evento.", false);
        }

        if (registration.getStatus() == RegistrationStatus.CANCELLED) {
            return new CheckInOutcome.Invalid("Este ingresso foi cancelado e não permite entrada.", false);
        }

        Optional<CheckIn> existingCheckIn = checkInRepository.findByRegistrationId(registration.getId());
        if (existingCheckIn.isPresent()) {
            return new CheckInOutcome.AlreadyCheckedIn(
                    registration.getId(),
                    registration.getParticipant().getName(),
                    existingCheckIn.get().getCheckedInAt()
            );
        }

        User operator = userRepository.findById(operatorUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Operador de check-in não encontrado."));

        try {
            CheckIn saved = checkInRepository.saveAndFlush(new CheckIn(registration, operator));
            return new CheckInOutcome.Approved(
                    saved.getId(),
                    registration.getId(),
                    ticketEvent.getId(),
                    ticketEvent.getTitle(),
                    registration.getBatch().getName(),
                    registration.getParticipant().getName(),
                    registration.getParticipant().getEmail(),
                    saved.getCheckedInAt()
            );
        } catch (DataIntegrityViolationException ex) {
            Instant previousTime = checkInRepository.findByRegistrationId(registration.getId())
                    .map(CheckIn::getCheckedInAt)
                    .orElse(null);

            return new CheckInOutcome.AlreadyCheckedIn(
                    registration.getId(),
                    registration.getParticipant().getName(),
                    previousTime
            );
        }
    }

    private ConflictException buildDuplicateCheckInException(CheckInOutcome.AlreadyCheckedIn duplicate) {
        List<String> details = new ArrayList<>();
        details.add("participantName: " + duplicate.participantName());

        String message;
        if (duplicate.previousCheckedInAt() != null) {
            details.add("checkedInAt: " + duplicate.previousCheckedInAt());
            message = "Ingresso já utilizado em " + BRAZIL_DATE_TIME.format(duplicate.previousCheckedInAt()) + ".";
        } else {
            message = "Ingresso já utilizado anteriormente.";
        }

        return new ConflictException(message, details);
    }
}
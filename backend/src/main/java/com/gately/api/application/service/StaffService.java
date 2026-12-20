package com.gately.api.application.service;

import com.gately.api.application.dto.staff.AddStaffRequest;
import com.gately.api.application.dto.staff.StaffMemberResponse;
import com.gately.api.domain.enums.Role;
import com.gately.api.domain.exception.BadRequestException;
import com.gately.api.domain.exception.ConflictException;
import com.gately.api.domain.exception.ResourceNotFoundException;
import com.gately.api.domain.model.Event;
import com.gately.api.domain.model.EventStaff;
import com.gately.api.domain.model.User;
import com.gately.api.infra.persistence.EventStaffRepository;
import com.gately.api.infra.persistence.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class StaffService {

    private final EventService eventService;
    private final UserRepository userRepository;
    private final EventStaffRepository eventStaffRepository;

    public StaffService(
            EventService eventService,
            UserRepository userRepository,
            EventStaffRepository eventStaffRepository
    ) {
        this.eventService = eventService;
        this.userRepository = userRepository;
        this.eventStaffRepository = eventStaffRepository;
    }

    @Transactional
    public StaffMemberResponse addStaff(UUID eventId, AddStaffRequest request, UUID organizerId) {
        Event event = eventService.getOwnedEvent(eventId, organizerId);
        String email = request.email().trim().toLowerCase(Locale.ROOT);

        User staffUser = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("Nenhum usuário encontrado com o e-mail informado."));

        if (staffUser.getRole() != Role.STAFF) {
            throw new BadRequestException("Apenas usuários com perfil STAFF podem ser associados à equipe de portaria.");
        }

        if (eventStaffRepository.existsByIdEventIdAndIdUserId(eventId, staffUser.getId())) {
            throw new ConflictException("Este usuário já está associado como STAFF neste evento.");
        }

        eventStaffRepository.save(new EventStaff(event, staffUser));
        return StaffMemberResponse.from(staffUser);
    }

    @Transactional
    public void removeStaff(UUID eventId, UUID staffUserId, UUID organizerId) {
        eventService.getOwnedEvent(eventId, organizerId);

        if (!eventStaffRepository.existsByIdEventIdAndIdUserId(eventId, staffUserId)) {
            throw new ResourceNotFoundException("Membro de staff não encontrado neste evento.");
        }

        eventStaffRepository.deleteByIdEventIdAndIdUserId(eventId, staffUserId);
    }

    @Transactional(readOnly = true)
    public List<StaffMemberResponse> listStaff(UUID eventId, UUID organizerId) {
        eventService.getOwnedEvent(eventId, organizerId);
        return eventStaffRepository.findAllByEventIdWithUser(eventId).stream()
                .map(es -> StaffMemberResponse.from(es.getUser()))
                .toList();
    }
}
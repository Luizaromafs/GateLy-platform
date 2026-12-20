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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
class StaffServiceTest {

    @Mock
    private EventService eventService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private EventStaffRepository eventStaffRepository;

    @InjectMocks
    private StaffService staffService;

    private User organizer;
    private User staffUser;
    private Event event;

    @BeforeEach
    void setUp() {
        organizer = new User("Org", "org@gately.app", "hash", Role.ORGANIZER);
        organizer.setId(UUID.randomUUID());

        staffUser = new User("Porteiro", "staff@gately.app", "hash", Role.STAFF);
        staffUser.setId(UUID.randomUUID());

        Instant now = Instant.now();
        event = new Event(organizer, "Evento", "Desc", "SP", now, now.plus(2, ChronoUnit.HOURS), null);
        event.setId(UUID.randomUUID());
    }

    @Test
    void shouldAddListAndRemoveStaffMember() {
        when(eventService.getOwnedEvent(event.getId(), organizer.getId())).thenReturn(event);
        when(userRepository.findByEmailIgnoreCase("staff@gately.app")).thenReturn(Optional.of(staffUser));
        when(eventStaffRepository.existsByIdEventIdAndIdUserId(event.getId(), staffUser.getId())).thenReturn(false);

        StaffMemberResponse added = staffService.addStaff(
                event.getId(),
                new AddStaffRequest(" STAFF@gately.app "),
                organizer.getId()
        );
        assertThat(added.userId()).isEqualTo(staffUser.getId());
        verify(eventStaffRepository).save(any(EventStaff.class));

        when(eventStaffRepository.findAllByEventIdWithUser(event.getId()))
                .thenReturn(List.of(new EventStaff(event, staffUser)));
        assertThat(staffService.listStaff(event.getId(), organizer.getId())).hasSize(1);

        when(eventStaffRepository.existsByIdEventIdAndIdUserId(event.getId(), staffUser.getId())).thenReturn(true);
        staffService.removeStaff(event.getId(), staffUser.getId(), organizer.getId());
        verify(eventStaffRepository).deleteByIdEventIdAndIdUserId(event.getId(), staffUser.getId());
    }

    @Test
    void shouldRejectNonStaffRoleDuplicateOrMissingUser() {
        when(eventService.getOwnedEvent(event.getId(), organizer.getId())).thenReturn(event);

        User participant = new User("Part", "part@gately.app", "hash", Role.PARTICIPANT);
        participant.setId(UUID.randomUUID());
        when(userRepository.findByEmailIgnoreCase("part@gately.app")).thenReturn(Optional.of(participant));
        assertThatThrownBy(() -> staffService.addStaff(event.getId(), new AddStaffRequest("part@gately.app"), organizer.getId()))
                .isInstanceOf(BadRequestException.class);

        when(userRepository.findByEmailIgnoreCase("staff@gately.app")).thenReturn(Optional.of(staffUser));
        when(eventStaffRepository.existsByIdEventIdAndIdUserId(event.getId(), staffUser.getId())).thenReturn(true);
        assertThatThrownBy(() -> staffService.addStaff(event.getId(), new AddStaffRequest("staff@gately.app"), organizer.getId()))
                .isInstanceOf(ConflictException.class);

        when(userRepository.findByEmailIgnoreCase("missing@gately.app")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> staffService.addStaff(event.getId(), new AddStaffRequest("missing@gately.app"), organizer.getId()))
                .isInstanceOf(ResourceNotFoundException.class);

        UUID unknownStaffId = UUID.randomUUID();
        when(eventStaffRepository.existsByIdEventIdAndIdUserId(event.getId(), unknownStaffId)).thenReturn(false);
        assertThatThrownBy(() -> staffService.removeStaff(event.getId(), unknownStaffId, organizer.getId()))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
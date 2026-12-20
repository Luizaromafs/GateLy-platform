package com.gately.api.application.dto.staff;

import com.gately.api.domain.enums.Role;
import com.gately.api.domain.model.User;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

@Schema(description = "Membro da equipe de portaria associado ao evento")
public record StaffMemberResponse(
        UUID userId,
        String name,
        String email,
        Role role
) {
    public static StaffMemberResponse from(User user) {
        return new StaffMemberResponse(user.getId(), user.getName(), user.getEmail(), user.getRole());
    }
}
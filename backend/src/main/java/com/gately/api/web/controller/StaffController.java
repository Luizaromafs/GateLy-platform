package com.gately.api.web.controller;

import com.gately.api.application.dto.staff.AddStaffRequest;
import com.gately.api.application.dto.staff.StaffMemberResponse;
import com.gately.api.application.service.StaffService;
import com.gately.api.config.OpenApiConfig;
import com.gately.api.infra.security.SecurityUtils;
import com.gately.api.web.advice.ApiErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/events/{id}/staff")
@Tag(name = "Equipe de Portaria (Staff)", description = "Associação de usuários STAFF aos eventos do organizador")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
public class StaffController {

    private final StaffService staffService;

    public StaffController(StaffService staffService) {
        this.staffService = staffService;
    }

    @GetMapping
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Listar equipe de staff do evento")
    public ResponseEntity<List<StaffMemberResponse>> listStaff(@PathVariable UUID id) {
        return ResponseEntity.ok(staffService.listStaff(id, SecurityUtils.currentUser().getId()));
    }

    @PostMapping
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Associar usuário STAFF ao evento", description = "Vincula um usuário existente com perfil STAFF à portaria do evento.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Staff associado com sucesso"),
            @ApiResponse(responseCode = "400", description = "Usuário não possui perfil STAFF",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Evento pertence a outro organizador",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Evento ou usuário não encontrado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Staff já associado ao evento",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<StaffMemberResponse> addStaff(
            @PathVariable UUID id,
            @Valid @RequestBody AddStaffRequest request
    ) {
        StaffMemberResponse member = staffService.addStaff(id, request, SecurityUtils.currentUser().getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(member);
    }

    @DeleteMapping("/{userId}")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Remover usuário STAFF do evento")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Staff removido com sucesso"),
            @ApiResponse(responseCode = "403", description = "Evento pertence a outro organizador",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Evento ou vínculo de staff não encontrado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<Void> removeStaff(@PathVariable UUID id, @PathVariable UUID userId) {
        staffService.removeStaff(id, userId, SecurityUtils.currentUser().getId());
        return ResponseEntity.noContent().build();
    }
}
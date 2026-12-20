package com.gately.api.web.controller;

import com.gately.api.application.dto.checkin.CheckInRequest;
import com.gately.api.application.dto.checkin.CheckInResponse;
import com.gately.api.application.dto.event.EventResponse;
import com.gately.api.application.service.CheckInService;
import com.gately.api.application.service.EventService;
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
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/check-in")
@Tag(name = "Check-in (Portaria)", description = "Validação instantânea de QR Codes na portaria")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
public class CheckInController {

    private final CheckInService checkInService;
    private final EventService eventService;

    public CheckInController(CheckInService checkInService, EventService eventService) {
        this.checkInService = checkInService;
        this.eventService = eventService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('STAFF', 'ORGANIZER')")
    @Operation(
            summary = "Validar ingresso via QR Code",
            description = "200 OK (VERDE: entrada liberada), 409 Conflict (AMARELO: ingresso já utilizado com horário anterior), 400/404 (VERMELHO: inválido, cancelado ou de outro evento)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "VERDE - Entrada liberada"),
            @ApiResponse(responseCode = "400", description = "VERMELHO - Ingresso cancelado ou de outro evento",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Operador não autorizado para este evento",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "VERMELHO - Ingresso ou evento não encontrado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "AMARELO - Ingresso já utilizado anteriormente",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<CheckInResponse> checkIn(@Valid @RequestBody CheckInRequest request) {
        return ResponseEntity.ok(checkInService.checkIn(request, SecurityUtils.currentUser().getId()));
    }

    @GetMapping("/events")
    @PreAuthorize("hasAnyRole('STAFF', 'ORGANIZER')")
    @Operation(
            summary = "Listar eventos disponíveis para portaria",
            description = "Retorna eventos publicados nos quais o usuário autenticado é organizador ou membro de STAFF."
    )
    public ResponseEntity<List<EventResponse>> accessibleEvents() {
        return ResponseEntity.ok(eventService.listAccessibleCheckInEvents(SecurityUtils.currentUser().getId()));
    }
}
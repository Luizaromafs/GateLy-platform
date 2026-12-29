package com.gately.api.web.controller;

import com.gately.api.application.dto.event.CreateEventRequest;
import com.gately.api.application.dto.event.EventResponse;
import com.gately.api.application.dto.event.UpdateEventRequest;
import com.gately.api.application.service.EventService;
import com.gately.api.config.OpenApiConfig;
import com.gately.api.infra.security.SecurityUtils;
import com.gately.api.web.advice.ApiErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@Validated
@RequestMapping("/api")
@Tag(name = "Eventos", description = "Catálogo público e gestão completa de eventos por organizadores")
public class EventController {

    private final EventService eventService;

    public EventController(EventService eventService) {
        this.eventService = eventService;
    }

    @PostMapping("/events")
    @PreAuthorize("hasRole('ORGANIZER')")
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
    @Operation(summary = "Criar evento", description = "Cria um novo evento em status DRAFT vinculado ao organizador autenticado.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Evento criado com sucesso"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Acesso restrito a ORGANIZER",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<EventResponse> create(@Valid @RequestBody CreateEventRequest request) {
        EventResponse created = eventService.createEvent(request, SecurityUtils.currentUser().getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/events/{id}")
    @PreAuthorize("hasRole('ORGANIZER')")
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
    @Operation(summary = "Editar evento", description = "Atualiza dados de um evento pertencente ao organizador autenticado.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Evento atualizado com sucesso"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos ou evento cancelado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Evento pertence a outro organizador",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Evento não encontrado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<EventResponse> update(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateEventRequest request
    ) {
        return ResponseEntity.ok(eventService.updateEvent(id, request, SecurityUtils.currentUser().getId()));
    }

    @DeleteMapping("/events/{id}")
    @PreAuthorize("hasRole('ORGANIZER')")
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
    @Operation(summary = "Excluir evento", description = "Remove um evento do organizador caso ainda não possua inscrições.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Evento removido com sucesso"),
            @ApiResponse(responseCode = "403", description = "Sem permissão para excluir o evento",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Evento não encontrado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Evento já possui inscrições",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        eventService.deleteEvent(id, SecurityUtils.currentUser().getId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/events/{id}/publish")
    @PreAuthorize("hasRole('ORGANIZER')")
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
    @Operation(summary = "Publicar evento", description = "Altera o status do evento para PUBLISHED, tornando-o visível no catálogo público.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Evento publicado com sucesso"),
            @ApiResponse(responseCode = "400", description = "Evento cancelado não pode ser publicado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Sem permissão",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Evento não encontrado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<EventResponse> publish(@PathVariable UUID id) {
        return ResponseEntity.ok(eventService.publishEvent(id, SecurityUtils.currentUser().getId()));
    }

    @GetMapping("/events")
    @Operation(
            summary = "Listar catálogo público de eventos",
            description = "Retorna eventos publicados com suporte a busca textual e filtros por local e intervalo de datas."
    )
    public ResponseEntity<List<EventResponse>> listPublic(
            @Parameter(description = "Busca por título, descrição ou local")
            @RequestParam(required = false) @Size(max = 120, message = "Termo de busca deve ter no máximo 120 caracteres.") String search,
            @Parameter(description = "Filtro por cidade ou local")
            @RequestParam(required = false) @Size(max = 120, message = "Filtro de local deve ter no máximo 120 caracteres.") String location,
            @Parameter(description = "Data mínima de início (ISO-8601 UTC)")
            @RequestParam(required = false) Instant from,
            @Parameter(description = "Data máxima de início (ISO-8601 UTC)")
            @RequestParam(required = false) Instant to
    ) {
        return ResponseEntity.ok(eventService.listPublicEvents(search, location, from, to));
    }

    @GetMapping("/events/{id}")
    @Operation(
            summary = "Detalhar evento",
            description = "Retorna os detalhes e lotes de um evento publicado (ou rascunho se consultado pelo organizador/staff)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Evento encontrado"),
            @ApiResponse(responseCode = "404", description = "Evento não encontrado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<EventResponse> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(eventService.getEventById(id, SecurityUtils.currentUserOptional()));
    }

    @GetMapping("/organizer/events")
    @PreAuthorize("hasRole('ORGANIZER')")
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
    @Operation(summary = "Listar meus eventos (Organizador)", description = "Lista todos os eventos criados pelo organizador autenticado (incluindo rascunhos).")
    public ResponseEntity<List<EventResponse>> listOrganizerEvents() {
        return ResponseEntity.ok(eventService.listOrganizerEvents(SecurityUtils.currentUser().getId()));
    }
}
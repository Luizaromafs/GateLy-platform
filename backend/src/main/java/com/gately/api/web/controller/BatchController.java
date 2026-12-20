package com.gately.api.web.controller;

import com.gately.api.application.dto.batch.BatchResponse;
import com.gately.api.application.dto.batch.CreateBatchRequest;
import com.gately.api.application.dto.batch.UpdateBatchRequest;
import com.gately.api.application.service.BatchService;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api")
@Tag(name = "Lotes", description = "Configuração de lotes de ingressos por evento")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
public class BatchController {

    private final BatchService batchService;

    public BatchController(BatchService batchService) {
        this.batchService = batchService;
    }

    @PostMapping("/events/{eventId}/batches")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Criar lote em um evento", description = "Adiciona um novo lote com capacidade e preço a um evento do organizador.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Lote criado com sucesso"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Sem permissão para gerenciar o evento",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Evento não encontrado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<BatchResponse> createBatch(
            @PathVariable UUID eventId,
            @Valid @RequestBody CreateBatchRequest request
    ) {
        BatchResponse created = batchService.createBatch(eventId, request, SecurityUtils.currentUser().getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/batches/{id}")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Atualizar lote", description = "Atualiza nome, capacidade, preço e período de vendas de um lote existente.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lote atualizado com sucesso"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos ou capacidade menor que ingressos vendidos",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Sem permissão para editar este lote",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Lote não encontrado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<BatchResponse> updateBatch(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateBatchRequest request
    ) {
        return ResponseEntity.ok(batchService.updateBatch(id, request, SecurityUtils.currentUser().getId()));
    }
}
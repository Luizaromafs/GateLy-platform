package com.gately.api.web.controller;

import com.gately.api.application.dto.metrics.EventMetricsResponse;
import com.gately.api.application.service.MetricsService;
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
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/events/{id}/metrics")
@Tag(name = "Dashboard e Métricas", description = "Indicadores de vendas por lote e taxa de comparecimento")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
public class MetricsController {

    private final MetricsService metricsService;

    public MetricsController(MetricsService metricsService) {
        this.metricsService = metricsService;
    }

    @GetMapping
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(
            summary = "Consultar métricas do evento",
            description = "Retorna total de inscritos, check-ins, lotes esgotados, taxa de presença e vendas por lote."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Métricas calculadas com sucesso"),
            @ApiResponse(responseCode = "403", description = "Evento pertence a outro organizador",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Evento não encontrado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<EventMetricsResponse> getMetrics(@PathVariable UUID id) {
        return ResponseEntity.ok(metricsService.getEventMetrics(id, SecurityUtils.currentUser().getId()));
    }
}
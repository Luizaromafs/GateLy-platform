package com.gately.api.application.dto.metrics;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.UUID;

@Schema(description = "Métricas consolidadas do dashboard de um evento")
public record EventMetricsResponse(
        UUID eventId,
        String eventTitle,
        long totalRegistrations,
        long totalCheckedIn,
        long soldOutBatches,
        double attendanceRate,
        List<BatchSalesMetric> salesByBatch
) {
}
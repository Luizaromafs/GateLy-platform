package com.gately.api.application.dto.metrics;

import com.gately.api.domain.model.Batch;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

@Schema(description = "Desempenho de vendas de um lote específico")
public record BatchSalesMetric(
        UUID batchId,
        String batchName,
        int capacity,
        int soldCount,
        int remainingSlots,
        long priceCents,
        long revenueCents,
        boolean soldOut
) {
    public static BatchSalesMetric from(Batch batch) {
        return new BatchSalesMetric(
                batch.getId(),
                batch.getName(),
                batch.getCapacity(),
                batch.getSoldCount(),
                batch.remainingSlots(),
                batch.getPriceCents(),
                (long) batch.getSoldCount() * batch.getPriceCents(),
                batch.isSoldOut()
        );
    }
}
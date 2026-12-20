package com.gately.api.application.dto.batch;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.Instant;

@Schema(description = "Dados para criação de um lote de ingressos")
public record CreateBatchRequest(
        @Schema(description = "Nome do lote", example = "1º Lote - Early Bird")
        @NotBlank(message = "Nome do lote é obrigatório.")
        @Size(min = 2, max = 120, message = "Nome do lote deve ter entre 2 e 120 caracteres.")
        String name,

        @Schema(description = "Capacidade máxima de vagas do lote", example = "100")
        @NotNull(message = "Capacidade é obrigatória.")
        @Positive(message = "Capacidade deve ser maior que zero.")
        Integer capacity,

        @Schema(description = "Preço em centavos (0 para gratuito)", example = "7500")
        @NotNull(message = "Preço em centavos é obrigatório.")
        @PositiveOrZero(message = "Preço não pode ser negativo.")
        Long priceCents,

        @Schema(description = "Início das vendas do lote (UTC)", example = "2026-12-20T12:00:00Z")
        @NotNull(message = "Data de início das vendas é obrigatória.")
        Instant startsAt,

        @Schema(description = "Término das vendas do lote (UTC)", example = "2027-03-10T23:59:59Z")
        @NotNull(message = "Data de término das vendas é obrigatória.")
        Instant endsAt
) {
}
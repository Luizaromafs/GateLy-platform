package com.gately.api.application.dto.event;

import com.gately.api.application.validation.SafeHttpUrl;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

@Schema(description = "Dados para criação de um novo evento")
public record CreateEventRequest(
        @Schema(description = "Título do evento", example = "Gately Tech Summit 2027")
        @NotBlank(message = "Título do evento é obrigatório.")
        @Size(min = 3, max = 200, message = "Título deve ter entre 3 e 200 caracteres.")
        String title,

        @Schema(description = "Descrição detalhada do evento", example = "Conferência anual de engenharia de software e arquitetura.")
        @Size(max = 5000, message = "Descrição deve ter no máximo 5000 caracteres.")
        String description,

        @Schema(description = "Local do evento", example = "Centro de Convenções Paulista, São Paulo - SP")
        @NotBlank(message = "Local do evento é obrigatório.")
        @Size(min = 3, max = 255, message = "Local deve ter entre 3 e 255 caracteres.")
        String location,

        @Schema(description = "Data/hora de início do evento (UTC)", example = "2027-04-15T12:00:00Z")
        @NotNull(message = "Data de início do evento é obrigatória.")
        Instant startsAt,

        @Schema(description = "Data/hora de término do evento (UTC)", example = "2027-04-15T21:00:00Z")
        @NotNull(message = "Data de término do evento é obrigatória.")
        Instant endsAt,

        @Schema(description = "URL da imagem de capa/banner", example = "https://images.unsplash.com/photo-1540575467063-178a50c2df87")
        @Size(max = 500, message = "URL do banner deve ter no máximo 500 caracteres.")
        @SafeHttpUrl
        String bannerUrl
) {
}
package com.gately.api.web.controller;

import com.gately.api.application.dto.registration.RegistrationResponse;
import com.gately.api.application.service.RegistrationService;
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
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
@Tag(name = "Inscrições e Ingressos", description = "Inscrição em lotes com lock pessimista, QR Code PNG e certificados PDF")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
public class RegistrationController {

    private final RegistrationService registrationService;

    public RegistrationController(RegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @PostMapping("/batches/{id}/register")
    @PreAuthorize("hasRole('PARTICIPANT')")
    @Operation(
            summary = "Inscrever-se em um lote",
            description = "Reserva vaga usando lock pessimista (PESSIMISTIC_WRITE) contra overbooking e dispara o envio assíncrono do ingresso por e-mail."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Inscrição confirmada com sucesso"),
            @ApiResponse(responseCode = "400", description = "Evento não publicado ou lote fora da janela de vendas",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Lote não encontrado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Lote esgotado ou participante já inscrito neste lote",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<RegistrationResponse> register(@PathVariable UUID id) {
        RegistrationResponse response = registrationService.registerInBatch(id, SecurityUtils.currentUser().getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/me/registrations")
    @PreAuthorize("hasRole('PARTICIPANT')")
    @Operation(summary = "Listar Meus Ingressos", description = "Retorna todas as inscrições do participante autenticado com status de check-in.")
    public ResponseEntity<List<RegistrationResponse>> myRegistrations() {
        return ResponseEntity.ok(registrationService.getMyRegistrations(SecurityUtils.currentUser().getId()));
    }

    @GetMapping(value = "/registrations/{id}/qrcode", produces = MediaType.IMAGE_PNG_VALUE)
    @PreAuthorize("hasAnyRole('PARTICIPANT', 'ORGANIZER')")
    @Operation(summary = "Gerar QR Code do ingresso", description = "Gera em memória a imagem PNG do QR Code referente ao token do ingresso.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Imagem PNG gerada com sucesso",
                    content = @Content(mediaType = MediaType.IMAGE_PNG_VALUE)),
            @ApiResponse(responseCode = "403", description = "Ingresso pertence a outro participante",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Inscrição não encontrada",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<byte[]> qrCode(@PathVariable UUID id) {
        byte[] pngBytes = registrationService.getRegistrationQrCode(id, SecurityUtils.currentUser());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore().mustRevalidate())
                .header(HttpHeaders.PRAGMA, "no-cache")
                .contentType(MediaType.IMAGE_PNG)
                .body(pngBytes);
    }

    @GetMapping(value = "/registrations/{id}/certificate", produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize("hasRole('PARTICIPANT')")
    @Operation(
            summary = "Baixar certificado em PDF",
            description = "Gera o certificado digital de participação em PDF. Liberado somente após a confirmação do check-in."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Certificado PDF gerado com sucesso",
                    content = @Content(mediaType = MediaType.APPLICATION_PDF_VALUE)),
            @ApiResponse(responseCode = "400", description = "Check-in ainda não confirmado ou ingresso cancelado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Ingresso pertence a outro participante",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Inscrição não encontrada",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<byte[]> certificate(@PathVariable UUID id) {
        byte[] pdfBytes = registrationService.getRegistrationCertificate(id, SecurityUtils.currentUser());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setCacheControl(CacheControl.noStore().mustRevalidate());
        headers.setPragma("no-cache");
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("certificado-gately-" + id + ".pdf")
                .build());
        return ResponseEntity.ok().headers(headers).body(pdfBytes);
    }
}
package com.gately.api.web.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gately.api.application.dto.checkin.CheckInRequest;
import com.gately.api.application.dto.checkin.CheckInResponse;
import com.gately.api.application.service.CheckInService;
import com.gately.api.application.service.EventService;
import com.gately.api.application.service.RegistrationService;
import com.gately.api.config.CorsProperties;
import com.gately.api.config.SecurityConfig;
import com.gately.api.domain.enums.Role;
import com.gately.api.domain.exception.BadRequestException;
import com.gately.api.domain.exception.ConflictException;
import com.gately.api.infra.security.AuthenticatedUser;
import com.gately.api.infra.security.JwtAuthenticationFilter;
import com.gately.api.infra.security.JwtService;
import com.gately.api.web.advice.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {CheckInController.class, RegistrationController.class})
@Import({
        SecurityConfig.class,
        GlobalExceptionHandler.class,
        JwtAuthenticationFilter.class,
        CheckInAndRegistrationWebTest.TestCorsConfig.class
})
class CheckInAndRegistrationWebTest {

    @TestConfiguration
    static class TestCorsConfig {
        @Bean
        CorsProperties corsProperties() {
            return new CorsProperties(List.of("http://localhost:4200"));
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private CheckInService checkInService;

    @MockitoBean
    private EventService eventService;

    @MockitoBean
    private RegistrationService registrationService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    private void mockBearer(String token, UUID userId, String email, Role role) {
        AuthenticatedUser principal = new AuthenticatedUser(userId, "User", email, "hash", role);
        when(jwtService.parseToken(token)).thenReturn(Optional.of(new JwtService.JwtPayload(userId, email, role)));
        when(userDetailsService.loadUserByUsername(email)).thenReturn(principal);
    }

    @Test
    void shouldReturn403WhenParticipantAttemptsCheckIn() throws Exception {
        UUID participantId = UUID.randomUUID();
        mockBearer("part-token", participantId, "part@gately.app", Role.PARTICIPANT);

        mockMvc.perform(post("/api/check-in")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer part-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CheckInRequest("GTL-1", UUID.randomUUID()))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.path").value("/api/check-in"));
    }

    @Test
    void shouldReturn200GreenAnd409YellowAnd400RedOnCheckInEndpoint() throws Exception {
        UUID staffId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        mockBearer("staff-token", staffId, "staff@gately.app", Role.STAFF);

        CheckInResponse okResponse = new CheckInResponse(
                UUID.randomUUID(), UUID.randomUUID(), eventId, "Summit", "1º Lote",
                "Maria", "maria@gately.app", Instant.now(), "Entrada liberada!"
        );
        when(checkInService.checkIn(any(CheckInRequest.class), eq(staffId))).thenReturn(okResponse);

        mockMvc.perform(post("/api/check-in")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer staff-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CheckInRequest("GTL-OK", eventId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.participantName").value("Maria"));

        when(checkInService.checkIn(any(CheckInRequest.class), eq(staffId)))
                .thenThrow(new ConflictException("Ingresso já utilizado em 20/12/2026 às 19:00:00.",
                        List.of("participantName: Maria", "checkedInAt: 2026-12-20T22:00:00Z")));

        mockMvc.perform(post("/api/check-in")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer staff-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CheckInRequest("GTL-DUP", eventId))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.details", hasItem("checkedInAt: 2026-12-20T22:00:00Z")));

        when(checkInService.checkIn(any(CheckInRequest.class), eq(staffId)))
                .thenThrow(new BadRequestException("Este ingresso pertence a outro evento."));

        mockMvc.perform(post("/api/check-in")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer staff-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CheckInRequest("GTL-OTHER", eventId))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Este ingresso pertence a outro evento."));
    }

    @Test
    void shouldServeQrCodePngAndCertificatePdfWithCorrectContentTypes() throws Exception {
        UUID participantId = UUID.randomUUID();
        UUID regId = UUID.randomUUID();
        mockBearer("part-token", participantId, "part@gately.app", Role.PARTICIPANT);

        when(registrationService.getRegistrationQrCode(eq(regId), any())).thenReturn(new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47});
        when(registrationService.getRegistrationCertificate(eq(regId), any())).thenReturn("%PDF-1.4".getBytes());

        mockMvc.perform(get("/api/registrations/{id}/qrcode", regId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer part-token"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG));

        mockMvc.perform(get("/api/registrations/{id}/certificate", regId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer part-token"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("certificado-gately-")));
    }
}
package com.gately.api.web.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gately.api.application.dto.auth.AuthResponse;
import com.gately.api.application.dto.auth.LoginRequest;
import com.gately.api.application.dto.auth.RegisterRequest;
import com.gately.api.application.dto.auth.UserSummaryResponse;
import com.gately.api.application.service.AuthService;
import com.gately.api.config.CorsProperties;
import com.gately.api.config.SecurityConfig;
import com.gately.api.domain.enums.Role;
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

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AuthController.class)
@Import({
        SecurityConfig.class,
        GlobalExceptionHandler.class,
        JwtAuthenticationFilter.class,
        AuthControllerTest.TestCorsConfig.class
})
class AuthControllerTest {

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
    private AuthService authService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void shouldRegisterUserAndReturn201() throws Exception {
        UUID userId = UUID.randomUUID();
        UserSummaryResponse user = new UserSummaryResponse(userId, "Ana Silva", "ana@gately.app", Role.PARTICIPANT, Instant.now());
        when(authService.register(any(RegisterRequest.class))).thenReturn(new AuthResponse("mock-jwt", user));

        RegisterRequest request = new RegisterRequest("Ana Silva", "ana@gately.app", "Senha123", Role.PARTICIPANT);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").value("mock-jwt"))
                .andExpect(jsonPath("$.user.email").value("ana@gately.app"))
                .andExpect(jsonPath("$.user.role").value("PARTICIPANT"));
    }

    @Test
    void shouldReturnStandardized400WhenRegisterPayloadIsInvalid() throws Exception {
        RegisterRequest invalid = new RegisterRequest("", "email-invalido", "123", null);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.path").value("/api/auth/register"))
                .andExpect(jsonPath("$.details", hasItem(containsString("email:"))));
    }

    @Test
    void shouldReturn409WhenEmailAlreadyExists() throws Exception {
        when(authService.register(any(RegisterRequest.class)))
                .thenThrow(new ConflictException("Já existe uma conta cadastrada com este e-mail."));

        RegisterRequest request = new RegisterRequest("Ana Silva", "ana@gately.app", "Senha123", Role.PARTICIPANT);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Já existe uma conta cadastrada com este e-mail."));
    }

    @Test
    void shouldLoginAndReturn200() throws Exception {
        UUID userId = UUID.randomUUID();
        UserSummaryResponse user = new UserSummaryResponse(userId, "Ana Silva", "ana@gately.app", Role.ORGANIZER, Instant.now());
        when(authService.login(any(LoginRequest.class))).thenReturn(new AuthResponse("login-jwt", user));

        LoginRequest request = new LoginRequest("ana@gately.app", "Senha123");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("login-jwt"))
                .andExpect(jsonPath("$.user.role").value("ORGANIZER"));
    }

    @Test
    void shouldReturnStandardized401WhenAccessingMeWithoutToken() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.path").value("/api/auth/me"));
    }

    @Test
    void shouldReturnProfileWhenValidBearerTokenIsProvided() throws Exception {
        UUID userId = UUID.randomUUID();
        AuthenticatedUser principal = new AuthenticatedUser(userId, "Ana Silva", "ana@gately.app", "hash", Role.ORGANIZER);
        UserSummaryResponse summary = new UserSummaryResponse(userId, "Ana Silva", "ana@gately.app", Role.ORGANIZER, Instant.now());

        when(jwtService.parseToken("valid-jwt"))
                .thenReturn(Optional.of(new JwtService.JwtPayload(userId, "ana@gately.app", Role.ORGANIZER)));
        when(userDetailsService.loadUserByUsername("ana@gately.app")).thenReturn(principal);
        when(authService.getProfile(userId)).thenReturn(summary);

        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer valid-jwt"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userId.toString()))
                .andExpect(jsonPath("$.email").value("ana@gately.app"))
                .andExpect(jsonPath("$.role").value("ORGANIZER"));
    }
}
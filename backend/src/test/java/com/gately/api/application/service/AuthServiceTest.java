package com.gately.api.application.service;

import com.gately.api.application.dto.auth.AuthResponse;
import com.gately.api.application.dto.auth.ChangePasswordRequest;
import com.gately.api.application.dto.auth.LoginRequest;
import com.gately.api.application.dto.auth.RegisterRequest;
import com.gately.api.application.dto.auth.UserSummaryResponse;
import com.gately.api.domain.enums.Role;
import com.gately.api.domain.exception.BadRequestException;
import com.gately.api.domain.exception.ConflictException;
import com.gately.api.domain.exception.ResourceNotFoundException;
import com.gately.api.domain.exception.UnauthorizedException;
import com.gately.api.domain.model.User;
import com.gately.api.infra.persistence.UserRepository;
import com.gately.api.infra.security.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private AuthenticationManager authenticationManager;

    @InjectMocks
    private AuthService authService;

    @Test
    void shouldRegisterUserWithNormalizedEmailAndEncodedPassword() {
        RegisterRequest request = new RegisterRequest("  Ana Silva  ", "  Ana@Gately.APP ", "Senha123", Role.ORGANIZER);
        UUID generatedId = UUID.randomUUID();

        when(userRepository.existsByEmailIgnoreCase("ana@gately.app")).thenReturn(false);
        when(passwordEncoder.encode("Senha123")).thenReturn("$2a$10$encodedHash");
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(generatedId);
            user.setCreatedAt(Instant.now());
            return user;
        });
        when(jwtService.generateToken(any(User.class))).thenReturn("jwt-token-value");

        AuthResponse response = authService.register(request);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(captor.capture());

        assertThat(captor.getValue().getName()).isEqualTo("Ana Silva");
        assertThat(captor.getValue().getEmail()).isEqualTo("ana@gately.app");
        assertThat(captor.getValue().getPasswordHash()).isEqualTo("$2a$10$encodedHash");
        assertThat(captor.getValue().getRole()).isEqualTo(Role.ORGANIZER);

        assertThat(response.token()).isEqualTo("jwt-token-value");
        assertThat(response.user().id()).isEqualTo(generatedId);
        assertThat(response.user().role()).isEqualTo(Role.ORGANIZER);
    }

    @Test
    void shouldThrowConflictWhenRegisteringDuplicateEmail() {
        RegisterRequest request = new RegisterRequest("Ana", "ana@gately.app", "Senha123", Role.PARTICIPANT);
        when(userRepository.existsByEmailIgnoreCase("ana@gately.app")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Já existe uma conta cadastrada com este e-mail.");
    }

    @Test
    void shouldLoginSuccessfullyAndReturnJwt() {
        LoginRequest request = new LoginRequest("ANA@gately.app", "Senha123");
        User user = new User("Ana Silva", "ana@gately.app", "$2a$10$encodedHash", Role.PARTICIPANT);
        user.setId(UUID.randomUUID());
        user.setCreatedAt(Instant.now());

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(new UsernamePasswordAuthenticationToken("ana@gately.app", null));
        when(userRepository.findByEmailIgnoreCase("ana@gately.app")).thenReturn(Optional.of(user));
        when(jwtService.generateToken(user)).thenReturn("signed-jwt");

        AuthResponse response = authService.login(request);

        assertThat(response.token()).isEqualTo("signed-jwt");
        assertThat(response.user().email()).isEqualTo("ana@gately.app");
    }

    @Test
    void shouldThrowUnauthorizedWhenCredentialsAreInvalid() {
        LoginRequest request = new LoginRequest("ana@gately.app", "wrong");
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("E-mail ou senha inválidos.");
    }

    @Test
    void shouldReturnUserProfileOrThrowNotFound() {
        UUID existingId = UUID.randomUUID();
        User user = new User("Carlos Staff", "carlos@gately.app", "hash", Role.STAFF);
        user.setId(existingId);
        user.setCreatedAt(Instant.now());

        when(userRepository.findById(existingId)).thenReturn(Optional.of(user));

        UserSummaryResponse profile = authService.getProfile(existingId);
        assertThat(profile.id()).isEqualTo(existingId);
        assertThat(profile.role()).isEqualTo(Role.STAFF);

        UUID missingId = UUID.randomUUID();
        when(userRepository.findById(missingId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> authService.getProfile(missingId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void shouldIncrementTokenVersionOnLogout() {
        UUID userId = UUID.randomUUID();
        User user = new User("Ana Silva", "ana@gately.app", "hash", Role.PARTICIPANT);
        user.setId(userId);
        user.setTokenVersion(2L);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        authService.logout(userId);

        assertThat(user.getTokenVersion()).isEqualTo(3L);
        verify(userRepository).save(user);
    }

    @Test
    void shouldChangePasswordValidateCurrentRejectSameAndRotateTokenVersion() {
        UUID userId = UUID.randomUUID();
        User user = new User("Ana Silva", "ana@gately.app", "$2a$12$oldHash", Role.ORGANIZER);
        user.setId(userId);
        user.setTokenVersion(1L);
        user.setCreatedAt(Instant.now());

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Wrong123", "$2a$12$oldHash")).thenReturn(false);

        assertThatThrownBy(() -> authService.changePassword(userId, new ChangePasswordRequest("Wrong123", "NewPass456")))
                .isInstanceOf(UnauthorizedException.class);

        when(passwordEncoder.matches("OldPass123", "$2a$12$oldHash")).thenReturn(true);
        assertThatThrownBy(() -> authService.changePassword(userId, new ChangePasswordRequest("OldPass123", "OldPass123")))
                .isInstanceOf(BadRequestException.class);

        when(passwordEncoder.encode("NewPass456")).thenReturn("$2a$12$newHash");
        when(userRepository.saveAndFlush(user)).thenReturn(user);
        when(jwtService.generateToken(user)).thenReturn("rotated-jwt");

        AuthResponse response = authService.changePassword(userId, new ChangePasswordRequest("OldPass123", "NewPass456"));

        assertThat(user.getPasswordHash()).isEqualTo("$2a$12$newHash");
        assertThat(user.getTokenVersion()).isEqualTo(2L);
        assertThat(response.token()).isEqualTo("rotated-jwt");
    }
}
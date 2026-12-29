package com.gately.api.application.service;

import com.gately.api.application.dto.auth.AuthResponse;
import com.gately.api.application.dto.auth.ChangePasswordRequest;
import com.gately.api.application.dto.auth.LoginRequest;
import com.gately.api.application.dto.auth.RegisterRequest;
import com.gately.api.application.dto.auth.UserSummaryResponse;
import com.gately.api.domain.exception.BadRequestException;
import com.gately.api.domain.exception.ConflictException;
import com.gately.api.domain.exception.ResourceNotFoundException;
import com.gately.api.domain.exception.UnauthorizedException;
import com.gately.api.domain.model.User;
import com.gately.api.infra.persistence.UserRepository;
import com.gately.api.infra.security.JwtService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AuthenticationManager authenticationManager
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.authenticationManager = authenticationManager;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = normalizeEmail(request.email());

        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("Já existe uma conta cadastrada com este e-mail.");
        }

        User user = new User(
                request.name().trim(),
                normalizedEmail,
                passwordEncoder.encode(request.password()),
                request.role()
        );

        try {
            User savedUser = userRepository.saveAndFlush(user);
            String token = jwtService.generateToken(savedUser);
            return new AuthResponse(token, UserSummaryResponse.from(savedUser));
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Já existe uma conta cadastrada com este e-mail.");
        }
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = normalizeEmail(request.email());

        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(normalizedEmail, request.password())
            );
        } catch (AuthenticationException ex) {
            throw new UnauthorizedException("E-mail ou senha inválidos.");
        }

        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new UnauthorizedException("E-mail ou senha inválidos."));

        String token = jwtService.generateToken(user);
        return new AuthResponse(token, UserSummaryResponse.from(user));
    }

    @Transactional
    public void logout(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
        user.incrementTokenVersion();
        userRepository.save(user);
    }

    @Transactional
    public AuthResponse changePassword(UUID userId, ChangePasswordRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));

        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new UnauthorizedException("Senha atual incorreta.");
        }

        if (request.currentPassword().equals(request.newPassword())) {
            throw new BadRequestException("A nova senha deve ser diferente da senha atual.");
        }

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.incrementTokenVersion();

        User saved = userRepository.saveAndFlush(user);
        String token = jwtService.generateToken(saved);
        return new AuthResponse(token, UserSummaryResponse.from(saved));
    }

    @Transactional(readOnly = true)
    public UserSummaryResponse getProfile(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
        return UserSummaryResponse.from(user);
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
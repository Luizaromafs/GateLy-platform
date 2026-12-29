package com.gately.api.integration;

import com.gately.api.application.dto.auth.AuthResponse;
import com.gately.api.application.dto.auth.LoginRequest;
import com.gately.api.application.dto.auth.RegisterRequest;
import com.gately.api.application.dto.batch.BatchResponse;
import com.gately.api.application.dto.batch.CreateBatchRequest;
import com.gately.api.application.dto.checkin.CheckInRequest;
import com.gately.api.application.dto.event.CreateEventRequest;
import com.gately.api.application.dto.event.EventResponse;
import com.gately.api.application.dto.metrics.EventMetricsResponse;
import com.gately.api.application.dto.registration.RegistrationResponse;
import com.gately.api.application.dto.staff.AddStaffRequest;
import com.gately.api.domain.enums.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Fluxo ponta a ponta com PostgreSQL 16 real (Flyway V1 + ddl-auto=validate),
 * validando concorrência real contra overbooking e check-in simultâneo.
 * Executa automaticamente quando o Docker estiver ativo (ex.: CI ou dev com Docker Desktop).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers(disabledWithoutDocker = true)
class GatelyEndToEndIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void shouldPreventOverbookingAndDuplicateCheckInUnderRealConcurrency() throws Exception {
        AuthResponse organizer = register("Organizador", "org-e2e@gately.app", "Senha123", Role.ORGANIZER);
        AuthResponse staff = register("Staff", "staff-e2e@gately.app", "Senha123", Role.STAFF);
        AuthResponse p1 = register("Participante 1", "p1-e2e@gately.app", "Senha123", Role.PARTICIPANT);
        AuthResponse p2 = register("Participante 2", "p2-e2e@gately.app", "Senha123", Role.PARTICIPANT);

        ResponseEntity<AuthResponse> loginRes = restTemplate.postForEntity(
                "/api/auth/login",
                new LoginRequest("org-e2e@gately.app", "Senha123"),
                AuthResponse.class
        );
        assertThat(loginRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        String orgToken = loginRes.getBody().token();

        Instant now = Instant.now();
        ResponseEntity<EventResponse> eventRes = restTemplate.exchange(
                "/api/events",
                HttpMethod.POST,
                withBearer(orgToken, new CreateEventRequest(
                        "Gately Concurrency Summit", "Teste E2E", "São Paulo",
                        now.plus(2, ChronoUnit.DAYS), now.plus(3, ChronoUnit.DAYS), null
                )),
                EventResponse.class
        );
        assertThat(eventRes.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        UUID eventId = eventRes.getBody().id();

        ResponseEntity<BatchResponse> batchRes = restTemplate.exchange(
                "/api/events/" + eventId + "/batches",
                HttpMethod.POST,
                withBearer(orgToken, new CreateBatchRequest(
                        "Lote Único", 1, 0L,
                        now.minus(1, ChronoUnit.HOURS), now.plus(1, ChronoUnit.DAYS)
                )),
                BatchResponse.class
        );
        assertThat(batchRes.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        UUID batchId = batchRes.getBody().id();

        ResponseEntity<EventResponse> publishRes = restTemplate.exchange(
                "/api/events/" + eventId + "/publish",
                HttpMethod.POST,
                withBearer(orgToken, null),
                EventResponse.class
        );
        assertThat(publishRes.getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<String> staffRes = restTemplate.exchange(
                "/api/events/" + eventId + "/staff",
                HttpMethod.POST,
                withBearer(orgToken, new AddStaffRequest("staff-e2e@gately.app")),
                String.class
        );
        assertThat(staffRes.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch startRegistration = new CountDownLatch(1);
        List<Future<ResponseEntity<RegistrationResponse>>> regFutures = new ArrayList<>();

        for (String token : List.of(p1.token(), p2.token())) {
            regFutures.add(pool.submit(() -> {
                startRegistration.await();
                return restTemplate.exchange(
                        "/api/batches/" + batchId + "/register",
                        HttpMethod.POST,
                        withBearer(token, null),
                        RegistrationResponse.class
                );
            }));
        }
        startRegistration.countDown();

        List<ResponseEntity<RegistrationResponse>> regResults = List.of(regFutures.get(0).get(), regFutures.get(1).get());
        assertThat(regResults.stream().filter(r -> r.getStatusCode() == HttpStatus.CREATED).count()).isEqualTo(1);
        assertThat(regResults.stream().filter(r -> r.getStatusCode() == HttpStatus.CONFLICT).count()).isEqualTo(1);

        int winnerIdx = regResults.get(0).getStatusCode() == HttpStatus.CREATED ? 0 : 1;
        String winnerToken = winnerIdx == 0 ? p1.token() : p2.token();
        RegistrationResponse winningTicket = regResults.get(winnerIdx).getBody();
        assertThat(winningTicket).isNotNull();

        ResponseEntity<byte[]> qrRes = restTemplate.exchange(
                "/api/registrations/" + winningTicket.id() + "/qrcode",
                HttpMethod.GET,
                withBearer(winnerToken, null),
                byte[].class
        );
        assertThat(qrRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(qrRes.getBody()).isNotNull();
        assertThat(qrRes.getBody()[0]).isEqualTo((byte) 0x89);

        ResponseEntity<String> certBeforeCheckIn = restTemplate.exchange(
                "/api/registrations/" + winningTicket.id() + "/certificate",
                HttpMethod.GET,
                withBearer(winnerToken, null),
                String.class
        );
        assertThat(certBeforeCheckIn.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        CountDownLatch startCheckIn = new CountDownLatch(1);
        CheckInRequest checkInReq = new CheckInRequest(winningTicket.qrToken(), eventId);
        Future<ResponseEntity<String>> ci1 = pool.submit(() -> {
            startCheckIn.await();
            return restTemplate.exchange("/api/check-in", HttpMethod.POST, withBearer(staff.token(), checkInReq), String.class);
        });
        Future<ResponseEntity<String>> ci2 = pool.submit(() -> {
            startCheckIn.await();
            return restTemplate.exchange("/api/check-in", HttpMethod.POST, withBearer(orgToken, checkInReq), String.class);
        });
        startCheckIn.countDown();

        List<ResponseEntity<String>> checkInResults = List.of(ci1.get(), ci2.get());
        pool.shutdown();

        assertThat(checkInResults.stream().filter(r -> r.getStatusCode() == HttpStatus.OK).count()).isEqualTo(1);
        assertThat(checkInResults.stream().filter(r -> r.getStatusCode() == HttpStatus.CONFLICT).count()).isEqualTo(1);

        ResponseEntity<byte[]> certRes = restTemplate.exchange(
                "/api/registrations/" + winningTicket.id() + "/certificate",
                HttpMethod.GET,
                withBearer(winnerToken, null),
                byte[].class
        );
        assertThat(certRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(new String(certRes.getBody(), 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");

        ResponseEntity<EventMetricsResponse> metricsRes = restTemplate.exchange(
                "/api/events/" + eventId + "/metrics",
                HttpMethod.GET,
                withBearer(orgToken, null),
                EventMetricsResponse.class
        );
        assertThat(metricsRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(metricsRes.getBody().totalRegistrations()).isEqualTo(1L);
        assertThat(metricsRes.getBody().soldOutBatches()).isEqualTo(1L);
        assertThat(metricsRes.getBody().attendanceRate()).isEqualTo(100.0);

        ResponseEntity<String> healthRes = restTemplate.getForEntity("/api/health", String.class);
        assertThat(healthRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(healthRes.getBody()).contains("UP");

        AuthResponse logoutUser = register("Logout Test", "logout-e2e@gately.app", "Senha123", Role.PARTICIPANT);
        ResponseEntity<String> meBefore = restTemplate.exchange(
                "/api/auth/me", HttpMethod.GET, withBearer(logoutUser.token(), null), String.class
        );
        assertThat(meBefore.getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<Void> logoutRes = restTemplate.exchange(
                "/api/auth/logout", HttpMethod.POST, withBearer(logoutUser.token(), null), Void.class
        );
        assertThat(logoutRes.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        ResponseEntity<String> meAfter = restTemplate.exchange(
                "/api/auth/me", HttpMethod.GET, withBearer(logoutUser.token(), null), String.class
        );
        assertThat(meAfter.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    private AuthResponse register(String name, String email, String password, Role role) {
        ResponseEntity<AuthResponse> res = restTemplate.postForEntity(
                "/api/auth/register",
                new RegisterRequest(name, email, password, role),
                AuthResponse.class
        );
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return res.getBody();
    }

    private <T> HttpEntity<T> withBearer(String token, T body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return new HttpEntity<>(body, headers);
    }
}
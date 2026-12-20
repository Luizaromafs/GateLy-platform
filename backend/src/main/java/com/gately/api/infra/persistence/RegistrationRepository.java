package com.gately.api.infra.persistence;

import com.gately.api.domain.enums.RegistrationStatus;
import com.gately.api.domain.model.Registration;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RegistrationRepository extends JpaRepository<Registration, UUID> {

    @Query("""
            SELECT r FROM Registration r
            JOIN FETCH r.batch b
            JOIN FETCH b.event e
            JOIN FETCH r.participant p
            WHERE r.participant.id = :participantId
            ORDER BY r.createdAt DESC
            """)
    List<Registration> findAllByParticipantIdWithDetails(@Param("participantId") UUID participantId);

    @Query("""
            SELECT r FROM Registration r
            JOIN FETCH r.batch b
            JOIN FETCH b.event e
            JOIN FETCH e.organizer
            JOIN FETCH r.participant p
            WHERE r.id = :id
            """)
    Optional<Registration> findByIdWithDetails(@Param("id") UUID id);

    @Query("""
            SELECT r FROM Registration r
            JOIN FETCH r.batch b
            JOIN FETCH b.event e
            JOIN FETCH r.participant p
            WHERE r.qrToken = :qrToken
            """)
    Optional<Registration> findByQrTokenWithDetails(@Param("qrToken") String qrToken);

    boolean existsByBatchIdAndParticipantIdAndStatus(UUID batchId, UUID participantId, RegistrationStatus status);

    boolean existsByBatchEventId(UUID eventId);

    long countByBatchEventIdAndStatus(UUID eventId, RegistrationStatus status);
}
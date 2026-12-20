package com.gately.api.infra.persistence;

import com.gately.api.domain.enums.EventStatus;
import com.gately.api.domain.model.Event;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EventRepository extends JpaRepository<Event, UUID>, JpaSpecificationExecutor<Event> {

    @EntityGraph(attributePaths = "organizer")
    Optional<Event> findWithOrganizerById(UUID id);

    @EntityGraph(attributePaths = "organizer")
    List<Event> findAllByOrganizerIdOrderByCreatedAtDesc(UUID organizerId);

    @Query("""
            SELECT DISTINCT e FROM Event e
            JOIN FETCH e.organizer
            LEFT JOIN EventStaff es ON es.event.id = e.id AND es.user.id = :userId
            WHERE e.status = :status
              AND (e.organizer.id = :userId OR es.user.id = :userId)
            ORDER BY e.startsAt ASC
            """)
    List<Event> findAccessibleForCheckIn(@Param("userId") UUID userId, @Param("status") EventStatus status);
}
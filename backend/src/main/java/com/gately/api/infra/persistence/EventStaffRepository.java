package com.gately.api.infra.persistence;

import com.gately.api.domain.model.EventStaff;
import com.gately.api.domain.model.EventStaffId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface EventStaffRepository extends JpaRepository<EventStaff, EventStaffId> {

    boolean existsByIdEventIdAndIdUserId(UUID eventId, UUID userId);

    void deleteByIdEventIdAndIdUserId(UUID eventId, UUID userId);

    @Query("SELECT es FROM EventStaff es JOIN FETCH es.user u WHERE es.id.eventId = :eventId ORDER BY u.name ASC")
    List<EventStaff> findAllByEventIdWithUser(@Param("eventId") UUID eventId);
}
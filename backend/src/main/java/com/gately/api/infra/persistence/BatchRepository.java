package com.gately.api.infra.persistence;

import com.gately.api.domain.model.Batch;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BatchRepository extends JpaRepository<Batch, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Batch b WHERE b.id = :id")
    Optional<Batch> findByIdWithPessimisticLock(@Param("id") UUID id);

    List<Batch> findAllByEventIdOrderByStartsAtAsc(UUID eventId);

    List<Batch> findAllByEventIdInOrderByStartsAtAsc(Collection<UUID> eventIds);

    @Query("SELECT b FROM Batch b JOIN FETCH b.event e JOIN FETCH e.organizer WHERE b.id = :id")
    Optional<Batch> findByIdWithEvent(@Param("id") UUID id);
}
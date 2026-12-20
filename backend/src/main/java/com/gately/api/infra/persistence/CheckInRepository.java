package com.gately.api.infra.persistence;

import com.gately.api.domain.model.CheckIn;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CheckInRepository extends JpaRepository<CheckIn, UUID> {

    Optional<CheckIn> findByRegistrationId(UUID registrationId);

    boolean existsByRegistrationId(UUID registrationId);

    List<CheckIn> findAllByRegistrationIdIn(Collection<UUID> registrationIds);

    long countByRegistrationBatchEventId(UUID eventId);
}
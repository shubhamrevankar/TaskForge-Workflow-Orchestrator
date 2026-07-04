package com.taskforge.deadletter;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DeadLetterRepository extends JpaRepository<DeadLetterStep, UUID> {
    List<DeadLetterStep> findAllByProjectIdOrderByCreatedAtDesc(UUID projectId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from DeadLetterStep d where d.id = :id")
    Optional<DeadLetterStep> findByIdForUpdate(@Param("id") UUID id);
}

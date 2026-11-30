package com.kiefer.arzttermin.repository;

import com.kiefer.arzttermin.domain.RecurringSlotQuota;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RecurringSlotQuotaRepository extends JpaRepository<RecurringSlotQuota, UUID> {

    @EntityGraph(attributePaths = {"practice", "acceptedBillingTypes", "location", "doctor", "room"})
    List<RecurringSlotQuota> findByPractice_UsernameOrderByCreatedAtDesc(String username);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select quota from RecurringSlotQuota quota where quota.id = :id")
    Optional<RecurringSlotQuota> findByIdForUpdate(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select quota
            from RecurringSlotQuota quota
            where quota.id = :id
              and quota.practice.username = :username
            """)
    Optional<RecurringSlotQuota> findByIdAndPracticeUsernameForUpdate(
            @Param("id") UUID id,
            @Param("username") String username);

    @EntityGraph(attributePaths = {"practice", "acceptedBillingTypes", "location", "doctor", "room"})
    Optional<RecurringSlotQuota> findByPractice_UsernameAndIdempotencyKey(
            String username,
            UUID idempotencyKey);
}

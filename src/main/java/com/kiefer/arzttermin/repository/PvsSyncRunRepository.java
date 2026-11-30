package com.kiefer.arzttermin.repository;

import com.kiefer.arzttermin.domain.PvsSyncRun;
import com.kiefer.arzttermin.domain.PvsSyncRunStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface PvsSyncRunRepository extends JpaRepository<PvsSyncRun, UUID> {

    @EntityGraph(attributePaths = {"integration", "integration.practice"})
    Page<PvsSyncRun> findByIntegration_IdOrderByStartedAtDescIdDesc(
            UUID integrationId, Pageable pageable);

    @EntityGraph(attributePaths = {"integration", "integration.practice"})
    Page<PvsSyncRun> findByIntegration_IdOrderByStartedAtDesc(
            UUID integrationId, Pageable pageable);

    @EntityGraph(attributePaths = {"integration", "integration.practice"})
    Page<PvsSyncRun> findByIntegration_Practice_UsernameOrderByStartedAtDescIdDesc(
            String username, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {"integration", "integration.practice"})
    Optional<PvsSyncRun> findFirstByIntegration_IdAndStatusOrderByStartedAtDesc(
            UUID integrationId, PvsSyncRunStatus status);

    boolean existsByIntegration_IdAndStatus(UUID integrationId, PvsSyncRunStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select run
            from PvsSyncRun run
            join fetch run.integration integration
            join fetch integration.practice
            where run.id = :id
            """)
    Optional<PvsSyncRun> findByIdForUpdate(@Param("id") UUID id);
}

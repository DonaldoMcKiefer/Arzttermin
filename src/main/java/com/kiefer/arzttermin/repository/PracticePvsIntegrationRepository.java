package com.kiefer.arzttermin.repository;

import com.kiefer.arzttermin.domain.PracticePvsIntegration;
import com.kiefer.arzttermin.domain.PvsIntegrationMode;
import com.kiefer.arzttermin.domain.PvsIntegrationStatus;
import com.kiefer.arzttermin.domain.PvsProvider;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PracticePvsIntegrationRepository extends JpaRepository<PracticePvsIntegration, UUID> {

    @EntityGraph(attributePaths = "practice")
    Optional<PracticePvsIntegration> findByPractice_Username(String username);

    boolean existsByPractice_Id(UUID practiceId);

    boolean existsByProviderAndExternalPracticeReferenceAndIdNot(
            PvsProvider provider,
            String externalPracticeReference,
            UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select integration
            from PracticePvsIntegration integration
            join fetch integration.practice
            where integration.practice.username = :username
            """)
    Optional<PracticePvsIntegration> findByPractice_UsernameForUpdate(@Param("username") String username);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select integration
            from PracticePvsIntegration integration
            join fetch integration.practice
            where integration.id = :id
            """)
    Optional<PracticePvsIntegration> findByIdForUpdate(@Param("id") UUID id);

    @EntityGraph(attributePaths = "practice")
    Page<PracticePvsIntegration> findAllByOrderByRequestedAtDescIdDesc(Pageable pageable);

    @EntityGraph(attributePaths = "practice")
    Page<PracticePvsIntegration> findByStatusOrderByRequestedAtAscIdAsc(
            PvsIntegrationStatus status, Pageable pageable);

    @EntityGraph(attributePaths = "practice")
    List<PracticePvsIntegration> findByStatusAndModeOrderByLastSyncStartedAtAsc(
            PvsIntegrationStatus status, PvsIntegrationMode mode);
}

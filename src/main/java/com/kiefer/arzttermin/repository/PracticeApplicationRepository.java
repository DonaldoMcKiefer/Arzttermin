package com.kiefer.arzttermin.repository;

import com.kiefer.arzttermin.domain.PracticeApplication;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface PracticeApplicationRepository extends JpaRepository<PracticeApplication, UUID> {

    List<PracticeApplication> findByStatusOrderBySubmittedAtAsc(PracticeApplication.Status status);

    Optional<PracticeApplication> findFirstByEmailAndPracticeFingerprintAndStatusOrderBySubmittedAtDesc(
            String email, String fingerprint, PracticeApplication.Status status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<PracticeApplication> findByEmailAndStatusIn(String email, Set<PracticeApplication.Status> statuses);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<PracticeApplication> findByConfirmationHash(String confirmationHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select application from PracticeApplication application where application.id = :id")
    Optional<PracticeApplication> findByIdForUpdate(@Param("id") UUID id);
}

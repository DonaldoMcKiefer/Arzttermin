package com.kiefer.arzttermin.repository;

import com.kiefer.arzttermin.domain.Practice;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface PracticeRepository extends JpaRepository<Practice, UUID> {
    @EntityGraph(attributePaths = "treatmentLanguages")
    Optional<Practice> findByUsername(String username);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select practice from Practice practice where practice.username = :username")
    Optional<Practice> findByUsernameForUpdate(@Param("username") String username);
}

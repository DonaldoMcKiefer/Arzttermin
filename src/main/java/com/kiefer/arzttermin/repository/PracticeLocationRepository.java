package com.kiefer.arzttermin.repository;

import com.kiefer.arzttermin.domain.PracticeLocation;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PracticeLocationRepository extends JpaRepository<PracticeLocation, UUID> {

    @EntityGraph(attributePaths = "practice")
    List<PracticeLocation> findByPractice_UsernameOrderByPrimaryLocationDescNameAsc(String username);

    @EntityGraph(attributePaths = "practice")
    List<PracticeLocation> findByPractice_UsernameAndActiveTrueOrderByPrimaryLocationDescNameAsc(String username);

    @EntityGraph(attributePaths = "practice")
    Optional<PracticeLocation> findByIdAndPractice_Username(UUID id, String username);

    Optional<PracticeLocation> findFirstByPractice_IdAndActiveTrueOrderByPrimaryLocationDescNameAsc(UUID practiceId);

    boolean existsByPractice_IdAndNameIgnoreCase(UUID practiceId, String name);

    long countByPractice_Id(UUID practiceId);
}

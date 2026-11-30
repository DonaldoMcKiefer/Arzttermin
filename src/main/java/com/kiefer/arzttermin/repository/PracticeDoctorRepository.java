package com.kiefer.arzttermin.repository;

import com.kiefer.arzttermin.domain.PracticeDoctor;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PracticeDoctorRepository extends JpaRepository<PracticeDoctor, UUID> {

    @EntityGraph(attributePaths = "practice")
    List<PracticeDoctor> findByPractice_UsernameOrderByDisplayNameAsc(String username);

    @EntityGraph(attributePaths = "practice")
    List<PracticeDoctor> findByPractice_UsernameAndActiveTrueOrderByDisplayNameAsc(String username);

    @EntityGraph(attributePaths = "practice")
    Optional<PracticeDoctor> findByIdAndPractice_Username(UUID id, String username);

    Optional<PracticeDoctor> findFirstByPractice_IdAndActiveTrueOrderByDisplayNameAsc(UUID practiceId);

    boolean existsByPractice_IdAndDisplayNameIgnoreCase(UUID practiceId, String displayName);

    long countByPractice_Id(UUID practiceId);
}

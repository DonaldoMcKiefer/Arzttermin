package com.kiefer.arzttermin.repository;

import com.kiefer.arzttermin.domain.PracticeRoom;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PracticeRoomRepository extends JpaRepository<PracticeRoom, UUID> {

    @EntityGraph(attributePaths = {"practice", "location"})
    List<PracticeRoom> findByPractice_UsernameOrderByLocation_NameAscNameAsc(String username);

    @EntityGraph(attributePaths = {"practice", "location"})
    List<PracticeRoom> findByPractice_UsernameAndActiveTrueOrderByLocation_NameAscNameAsc(String username);

    @EntityGraph(attributePaths = {"practice", "location"})
    Optional<PracticeRoom> findByIdAndPractice_Username(UUID id, String username);

    @EntityGraph(attributePaths = {"practice", "location"})
    List<PracticeRoom> findByLocation_IdAndActiveTrueOrderByNameAsc(UUID locationId);

    Optional<PracticeRoom> findFirstByPractice_IdAndActiveTrueOrderByNameAsc(UUID practiceId);

    boolean existsByLocation_IdAndNameIgnoreCase(UUID locationId, String name);

    long countByPractice_Id(UUID practiceId);
}

package com.kiefer.arzttermin.repository;

import com.kiefer.arzttermin.domain.PracticeAppointment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PracticeAppointmentRepository extends JpaRepository<PracticeAppointment, UUID> {

    @EntityGraph(attributePaths = {"practice", "releasedSlot"})
    List<PracticeAppointment> findByPractice_UsernameOrderByStartsAtAsc(String username);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select appointment from PracticeAppointment appointment where appointment.id = :id")
    Optional<PracticeAppointment> findByIdForUpdate(@Param("id") UUID id);
}

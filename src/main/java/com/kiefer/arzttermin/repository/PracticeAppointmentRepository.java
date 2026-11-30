package com.kiefer.arzttermin.repository;

import com.kiefer.arzttermin.domain.PracticeAppointment;
import com.kiefer.arzttermin.domain.PvsProvider;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PracticeAppointmentRepository extends JpaRepository<PracticeAppointment, UUID> {

    @EntityGraph(attributePaths = {"practice", "releasedSlot", "location", "doctor", "room"})
    List<PracticeAppointment> findByPractice_UsernameOrderByStartsAtAsc(String username);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select appointment from PracticeAppointment appointment where appointment.id = :id")
    Optional<PracticeAppointment> findByIdForUpdate(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select appointment
            from PracticeAppointment appointment
            where appointment.practice.id = :practiceId
              and appointment.pvsProvider = :provider
              and appointment.pvsExternalAppointmentId = :externalAppointmentId
            """)
    Optional<PracticeAppointment> findPvsAppointmentForUpdate(
            @Param("practiceId") UUID practiceId,
            @Param("provider") PvsProvider provider,
            @Param("externalAppointmentId") String externalAppointmentId);

    @Query("""
            select appointment
            from PracticeAppointment appointment
            where appointment.practice.username = :username
              and appointment.startsAt >= :fromInclusive
              and appointment.startsAt < :toExclusive
            order by appointment.startsAt
            """)
    List<PracticeAppointment> findByPracticeUsernameAndStartsAtRange(
            @Param("username") String username,
            @Param("fromInclusive") LocalDateTime fromInclusive,
            @Param("toExclusive") LocalDateTime toExclusive);
}

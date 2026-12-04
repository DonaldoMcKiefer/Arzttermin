package com.kiefer.arzttermin.repository;

import com.kiefer.arzttermin.domain.AppointmentSlot;
import com.kiefer.arzttermin.domain.SlotStatus;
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

public interface AppointmentSlotRepository extends JpaRepository<AppointmentSlot, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select slot from AppointmentSlot slot where slot.id = :id")
    Optional<AppointmentSlot> findByIdForUpdate(@Param("id") UUID id);

    @EntityGraph(attributePaths = {"practice", "practice.treatmentLanguages", "acceptedBillingTypes",
            "location", "doctor", "room"})
    List<AppointmentSlot> findByPractice_IdOrderByStartAtDesc(UUID practiceId);

    @EntityGraph(attributePaths = {"practice", "practice.treatmentLanguages", "acceptedBillingTypes",
            "location", "doctor", "room"})
    Optional<AppointmentSlot> findByIdAndPractice_Id(UUID id, UUID practiceId);

    @EntityGraph(attributePaths = {"practice", "practice.treatmentLanguages", "acceptedBillingTypes",
            "location", "doctor", "room"})
    List<AppointmentSlot> findByStatusOrderByStartAtAsc(SlotStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<AppointmentSlot> findByRecurringQuota_Id(UUID recurringQuotaId);

    @Query("""
            select slot
            from AppointmentSlot slot
            where slot.practice.id = :practiceId
              and slot.startAt >= :fromInclusive
              and slot.startAt < :toExclusive
            order by slot.startAt
            """)
    List<AppointmentSlot> findByPracticeIdAndStartAtRange(
            @Param("practiceId") UUID practiceId,
            @Param("fromInclusive") LocalDateTime fromInclusive,
            @Param("toExclusive") LocalDateTime toExclusive);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select slot
            from AppointmentSlot slot
            where slot.practice.id = :practiceId
              and slot.startAt >= :fromInclusive
              and slot.startAt < :toExclusive
            order by slot.startAt
            """)
    List<AppointmentSlot> findByPracticeIdAndStartAtRangeForUpdate(
            @Param("practiceId") UUID practiceId,
            @Param("fromInclusive") LocalDateTime fromInclusive,
            @Param("toExclusive") LocalDateTime toExclusive);
}

package com.kiefer.arzttermin.service.pvs;

import com.kiefer.arzttermin.domain.Practice;
import com.kiefer.arzttermin.domain.PracticeAppointment;
import com.kiefer.arzttermin.domain.PracticeAppointmentStatus;
import com.kiefer.arzttermin.domain.PvsProvider;
import com.kiefer.arzttermin.repository.PracticeAppointmentRepository;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Applies provider snapshots only to appointments owned by the same PVS integration. */
@Component
public class PvsAppointmentReconciler {
    private final PracticeAppointmentRepository appointments;
    private final ZoneId businessZone;

    public PvsAppointmentReconciler(
            PracticeAppointmentRepository appointments,
            java.time.Clock clock) {
        this.appointments = appointments;
        this.businessZone = clock.getZone();
    }

    public PvsReconciliationResult reconcile(
            Practice practice,
            PvsProvider provider,
            Instant fromInclusive,
            Instant untilExclusive,
            List<PvsAppointmentSnapshot> snapshots,
            Instant importedAt) {
        Objects.requireNonNull(practice, "practice");
        if (practice.getId() == null) {
            throw new IllegalArgumentException("A persisted practice is required");
        }
        Objects.requireNonNull(provider, "provider");
        Objects.requireNonNull(fromInclusive, "fromInclusive");
        Objects.requireNonNull(untilExclusive, "untilExclusive");
        Objects.requireNonNull(importedAt, "importedAt");
        List<PvsAppointmentSnapshot> batch = snapshots == null ? List.of() : List.copyOf(snapshots);

        int imported = 0;
        int updated = 0;
        int skipped = 0;
        int conflicts = 0;
        Set<String> seenExternalIds = new HashSet<>();

        for (PvsAppointmentSnapshot snapshot : batch) {
            if (!seenExternalIds.add(snapshot.externalAppointmentId())) {
                skipped++;
                conflicts++;
                continue;
            }
            if (snapshot.startsAt().isBefore(fromInclusive)
                    || !snapshot.startsAt().isBefore(untilExclusive)) {
                skipped++;
                continue;
            }

            PracticeAppointment existing = appointments
                    .findPvsAppointmentForUpdate(
                            practice.getId(), provider, snapshot.externalAppointmentId())
                    .orElse(null);
            if (existing == null) {
                if (snapshot.status() == PvsAppointmentStatus.CANCELLED) {
                    skipped++;
                    continue;
                }
                appointments.save(PracticeAppointment.importedFromPvs(
                        practice,
                        provider,
                        snapshot.externalAppointmentId(),
                        snapshot.specialty(),
                        snapshot.appointmentType(),
                        localStart(snapshot),
                        snapshot.durationMinutes(),
                        PracticeAppointmentStatus.SCHEDULED,
                        importedAt));
                imported++;
                continue;
            }

            if (!existing.isPvsImported()
                    || existing.getPvsProvider() != provider
                    || !existing.getPvsExternalAppointmentId().equals(snapshot.externalAppointmentId())
                    || existing.getStatus() == PracticeAppointmentStatus.RELEASED) {
                skipped++;
                conflicts++;
                continue;
            }
            PracticeAppointmentStatus targetStatus = snapshot.status() == PvsAppointmentStatus.CANCELLED
                    ? PracticeAppointmentStatus.CANCELLED
                    : PracticeAppointmentStatus.SCHEDULED;
            LocalDateTime targetStart = localStart(snapshot);
            boolean changed = existing.getSpecialty() != snapshot.specialty()
                    || existing.getAppointmentType() != snapshot.appointmentType()
                    || !existing.getStartsAt().equals(targetStart)
                    || existing.getDurationMinutes() != snapshot.durationMinutes()
                    || existing.getStatus() != targetStatus;
            existing.applyPvsSnapshot(
                    provider,
                    snapshot.externalAppointmentId(),
                    snapshot.specialty(),
                    snapshot.appointmentType(),
                    targetStart,
                    snapshot.durationMinutes(),
                    targetStatus);
            if (changed) {
                updated++;
            } else {
                skipped++;
            }
        }
        return new PvsReconciliationResult(
                batch.size(), imported, updated, skipped, conflicts);
    }

    private LocalDateTime localStart(PvsAppointmentSnapshot snapshot) {
        return LocalDateTime.ofInstant(snapshot.startsAt(), businessZone);
    }

}

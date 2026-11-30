package com.kiefer.arzttermin.service.pvs;

import com.kiefer.arzttermin.domain.AppointmentSlot;
import com.kiefer.arzttermin.domain.AppointmentType;
import com.kiefer.arzttermin.domain.Practice;
import com.kiefer.arzttermin.domain.PracticeAppointment;
import com.kiefer.arzttermin.domain.PracticeAppointmentStatus;
import com.kiefer.arzttermin.domain.PvsProvider;
import com.kiefer.arzttermin.domain.Specialty;
import com.kiefer.arzttermin.repository.PracticeAppointmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PvsAppointmentReconcilerTest {
    private static final ZoneId ZONE = ZoneId.of("Europe/Zurich");
    private static final Instant NOW = Instant.parse("2026-11-30T10:00:00Z");
    private static final Instant UNTIL = Instant.parse("2027-03-01T10:00:00Z");
    private static final UUID PRACTICE_ID = UUID.randomUUID();

    @Mock
    private PracticeAppointmentRepository appointments;

    private Practice practice;
    private PvsAppointmentReconciler reconciler;

    @BeforeEach
    void setUp() {
        practice = mock(Practice.class);
        when(practice.getId()).thenReturn(PRACTICE_ID);
        reconciler = new PvsAppointmentReconciler(
                appointments, Clock.fixed(NOW, ZONE));
    }

    @Test
    void importsNewSnapshotWithPseudonymousPatientReference() {
        PvsAppointmentSnapshot snapshot = scheduled("external-4711", NOW.plusSeconds(3600));
        when(appointments.findPvsAppointmentForUpdate(
                PRACTICE_ID, PvsProvider.MEDATIXX_HEALTHHUB, "external-4711"))
                .thenReturn(Optional.empty());

        PvsReconciliationResult result = reconciler.reconcile(
                practice, PvsProvider.MEDATIXX_HEALTHHUB,
                NOW, UNTIL, List.of(snapshot), NOW);

        assertThat(result).isEqualTo(new PvsReconciliationResult(1, 1, 0, 0, 0));
        ArgumentCaptor<PracticeAppointment> captor =
                ArgumentCaptor.forClass(PracticeAppointment.class);
        verify(appointments).save(captor.capture());
        PracticeAppointment imported = captor.getValue();
        assertThat(imported.isPvsImported()).isTrue();
        assertThat(imported.getPvsExternalAppointmentId()).isEqualTo("external-4711");
        assertThat(imported.getPatientReference())
                .startsWith("PVS-")
                .doesNotContain("external-4711");
    }

    @Test
    void repeatedSnapshotIsSkippedButChangedAndCancelledSnapshotsUpdate() {
        Instant initialStart = NOW.plusSeconds(3600);
        PracticeAppointment existing = PracticeAppointment.importedFromPvs(
                practice,
                PvsProvider.TOMEDO_PRO,
                "appointment-1",
                Specialty.DERMATOLOGY,
                AppointmentType.CONSULTATION,
                LocalDateTime.ofInstant(initialStart, ZONE),
                20,
                PracticeAppointmentStatus.SCHEDULED,
                NOW.minusSeconds(60));
        when(appointments.findPvsAppointmentForUpdate(
                PRACTICE_ID, PvsProvider.TOMEDO_PRO, "appointment-1"))
                .thenReturn(Optional.of(existing));

        PvsReconciliationResult unchanged = reconciler.reconcile(
                practice, PvsProvider.TOMEDO_PRO, NOW, UNTIL,
                List.of(scheduled("appointment-1", initialStart)), NOW);
        assertThat(unchanged).isEqualTo(new PvsReconciliationResult(1, 0, 0, 1, 0));

        PvsAppointmentSnapshot cancellation = new PvsAppointmentSnapshot(
                "appointment-1", initialStart.plusSeconds(1800), 30,
                Specialty.DERMATOLOGY, AppointmentType.FOLLOW_UP,
                PvsAppointmentStatus.CANCELLED);
        PvsReconciliationResult updated = reconciler.reconcile(
                practice, PvsProvider.TOMEDO_PRO, NOW, UNTIL,
                List.of(cancellation), NOW);

        assertThat(updated).isEqualTo(new PvsReconciliationResult(1, 0, 1, 0, 0));
        assertThat(existing.getStatus()).isEqualTo(PracticeAppointmentStatus.CANCELLED);
        assertThat(existing.getDurationMinutes()).isEqualTo(30);
        verify(appointments, never()).save(any(PracticeAppointment.class));
    }

    @Test
    void duplicatesManualRowsAndReleasedImportsAreNeverOverwritten() {
        PracticeAppointment manual = new PracticeAppointment(
                practice, "LOCAL-1", Specialty.DERMATOLOGY,
                AppointmentType.CONSULTATION,
                LocalDateTime.ofInstant(NOW.plusSeconds(3600), ZONE),
                20, NOW);
        PracticeAppointment released = PracticeAppointment.importedFromPvs(
                practice, PvsProvider.MEDATIXX_HEALTHHUB, "released-1",
                Specialty.DERMATOLOGY, AppointmentType.CONSULTATION,
                LocalDateTime.ofInstant(NOW.plusSeconds(7200), ZONE),
                20, PracticeAppointmentStatus.SCHEDULED, NOW);
        released.markReleased(mock(AppointmentSlot.class));
        when(appointments.findPvsAppointmentForUpdate(
                PRACTICE_ID, PvsProvider.MEDATIXX_HEALTHHUB, "manual-collision"))
                .thenReturn(Optional.of(manual));
        when(appointments.findPvsAppointmentForUpdate(
                PRACTICE_ID, PvsProvider.MEDATIXX_HEALTHHUB, "released-1"))
                .thenReturn(Optional.of(released));

        PvsAppointmentSnapshot duplicate = scheduled("duplicate", NOW.plusSeconds(10_800));
        PvsReconciliationResult result = reconciler.reconcile(
                practice, PvsProvider.MEDATIXX_HEALTHHUB, NOW, UNTIL,
                List.of(
                        scheduled("manual-collision", NOW.plusSeconds(3600)),
                        scheduled("released-1", NOW.plusSeconds(7200)),
                        duplicate,
                        duplicate),
                NOW);

        assertThat(result).isEqualTo(new PvsReconciliationResult(4, 1, 0, 3, 3));
        assertThat(manual.getPatientReference()).isEqualTo("LOCAL-1");
        assertThat(released.getStatus()).isEqualTo(PracticeAppointmentStatus.RELEASED);
    }

    @Test
    void cancelledUnknownAndOutOfWindowSnapshotsAreSkipped() {
        PvsAppointmentSnapshot cancelled = new PvsAppointmentSnapshot(
                "unknown", NOW.plusSeconds(3600), 20,
                Specialty.GENERAL_MEDICINE, AppointmentType.CONSULTATION,
                PvsAppointmentStatus.CANCELLED);
        PvsAppointmentSnapshot outside = scheduled("outside", UNTIL);
        when(appointments.findPvsAppointmentForUpdate(
                PRACTICE_ID, PvsProvider.TOMEDO_PRO, "unknown"))
                .thenReturn(Optional.empty());

        PvsReconciliationResult result = reconciler.reconcile(
                practice, PvsProvider.TOMEDO_PRO, NOW, UNTIL,
                List.of(cancelled, outside), NOW);

        assertThat(result).isEqualTo(new PvsReconciliationResult(2, 0, 0, 2, 0));
        verify(appointments, never()).save(any());
    }

    private static PvsAppointmentSnapshot scheduled(String id, Instant startsAt) {
        return new PvsAppointmentSnapshot(
                id, startsAt, 20,
                Specialty.DERMATOLOGY, AppointmentType.CONSULTATION,
                PvsAppointmentStatus.SCHEDULED);
    }
}

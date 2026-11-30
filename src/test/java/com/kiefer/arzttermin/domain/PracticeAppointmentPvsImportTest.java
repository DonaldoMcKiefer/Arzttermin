package com.kiefer.arzttermin.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PracticeAppointmentPvsImportTest {

    private static final Instant CREATED_AT = Instant.parse("2026-11-30T12:00:00Z");
    private static final LocalDateTime START = LocalDateTime.of(2026, 12, 10, 9, 0);

    @Test
    void importedAppointmentUsesAStablePseudonymAndCanApplyProviderUpdates() {
        Practice practice = practice();
        PracticeAppointment appointment = PracticeAppointment.importedFromPvs(
                practice,
                PvsProvider.MEDATIXX_HEALTHHUB,
                "external-appointment-4711",
                Specialty.DERMATOLOGY,
                AppointmentType.CONSULTATION,
                START,
                20,
                PracticeAppointmentStatus.SCHEDULED,
                CREATED_AT);

        String patientReference = appointment.getPatientReference();
        assertThat(appointment.isPvsImported()).isTrue();
        assertThat(appointment.getPvsProvider()).isEqualTo(PvsProvider.MEDATIXX_HEALTHHUB);
        assertThat(appointment.getPvsExternalAppointmentId()).isEqualTo("external-appointment-4711");
        assertThat(patientReference).startsWith("PVS-").hasSize(16);
        assertThat(patientReference).doesNotContain("4711");

        appointment.applyPvsSnapshot(
                PvsProvider.MEDATIXX_HEALTHHUB,
                "external-appointment-4711",
                Specialty.DERMATOLOGY,
                AppointmentType.FOLLOW_UP,
                START.plusHours(1),
                30,
                PracticeAppointmentStatus.CANCELLED);

        assertThat(appointment.getPatientReference()).isEqualTo(patientReference);
        assertThat(appointment.getAppointmentType()).isEqualTo(AppointmentType.FOLLOW_UP);
        assertThat(appointment.getStartsAt()).isEqualTo(START.plusHours(1));
        assertThat(appointment.getDurationMinutes()).isEqualTo(30);
        assertThat(appointment.getStatus()).isEqualTo(PracticeAppointmentStatus.CANCELLED);
    }

    @Test
    void manualAndReleasedAppointmentsCannotBeOverwrittenAsPvsImports() {
        Practice practice = practice();
        PracticeAppointment manual = new PracticeAppointment(
                practice, "PAT-1", Specialty.DERMATOLOGY, AppointmentType.CONSULTATION,
                START, 20, CREATED_AT);
        assertThatThrownBy(() -> manual.applyPvsSnapshot(
                PvsProvider.TOMEDO_PRO, "external-1", Specialty.DERMATOLOGY,
                AppointmentType.CONSULTATION, START, 20, PracticeAppointmentStatus.SCHEDULED))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("PVS-imported");

        PracticeAppointment imported = PracticeAppointment.importedFromPvs(
                practice, PvsProvider.TOMEDO_PRO, "external-2", Specialty.DERMATOLOGY,
                AppointmentType.CONSULTATION, START, 20,
                PracticeAppointmentStatus.SCHEDULED, CREATED_AT);
        AppointmentSlot slot = new AppointmentSlot(
                practice, Specialty.DERMATOLOGY, AppointmentType.CONSULTATION,
                START, 20, Set.of(BillingType.STATUTORY), true,
                CalendarSource.LOCAL_DEMO, "released-slot", "Kassenleistung", CREATED_AT);
        imported.markReleased(slot);

        assertThatThrownBy(() -> imported.applyPvsSnapshot(
                PvsProvider.TOMEDO_PRO, "external-2", Specialty.DERMATOLOGY,
                AppointmentType.CONSULTATION, START.plusHours(1), 20,
                PracticeAppointmentStatus.CANCELLED))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("released");
    }

    @Test
    void pvsIdentityCannotChangeAndReleasedIsNotAProviderStatus() {
        PracticeAppointment appointment = PracticeAppointment.importedFromPvs(
                practice(), PvsProvider.TOMEDO_PRO, "external-3", Specialty.GENERAL_MEDICINE,
                AppointmentType.CHECKUP, START, 30,
                PracticeAppointmentStatus.SCHEDULED, CREATED_AT);

        assertThatThrownBy(() -> appointment.applyPvsSnapshot(
                PvsProvider.MEDATIXX_HEALTHHUB, "external-3", Specialty.GENERAL_MEDICINE,
                AppointmentType.CHECKUP, START, 30, PracticeAppointmentStatus.SCHEDULED))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("identity");
        assertThatThrownBy(() -> PracticeAppointment.importedFromPvs(
                practice(), PvsProvider.TOMEDO_PRO, "external-4", Specialty.GENERAL_MEDICINE,
                AppointmentType.CHECKUP, START, 30,
                PracticeAppointmentStatus.RELEASED, CREATED_AT))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("released");
    }

    private static Practice practice() {
        return new Practice(
                "praxis.pvs", "PVS-Praxis", "Testweg 1", "10115", "Berlin",
                "+49 30 000000", 52.52, 13.4);
    }
}

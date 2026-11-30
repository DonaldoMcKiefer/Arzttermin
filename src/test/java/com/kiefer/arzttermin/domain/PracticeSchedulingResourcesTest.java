package com.kiefer.arzttermin.domain;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PracticeSchedulingResourcesTest {

    private static final Instant CREATED_AT = Instant.parse("2026-11-30T12:00:00Z");

    @Test
    void recurringQuotaCarriesLocationDoctorAndRoomIntoGeneratedSlots() {
        Practice practice = practice("praxis.resources");
        PracticeLocation location = location(practice, "Hauptstandort");
        PracticeDoctor doctor = new PracticeDoctor(practice, "Dr. Anna Weber");
        PracticeRoom room = new PracticeRoom(practice, location, "Behandlungsraum 2");
        RecurringSlotQuota quota = new RecurringSlotQuota(
                practice, location, doctor, room, UUID.randomUUID(),
                Specialty.DERMATOLOGY, AppointmentType.CONSULTATION, DayOfWeek.MONDAY,
                LocalTime.of(9, 0), 20, 2,
                LocalDate.of(2026, 12, 1), LocalDate.of(2027, 1, 1),
                Set.of(BillingType.STATUTORY), true, "Kassenleistung", CREATED_AT);

        AppointmentSlot slot = AppointmentSlot.fromRecurringQuota(
                quota, LocalDateTime.of(2026, 12, 7, 9, 0), "resource-test", CREATED_AT);

        assertThat(slot.getLocation()).isSameAs(location);
        assertThat(slot.getDoctor()).isSameAs(doctor);
        assertThat(slot.getRoom()).isSameAs(room);
    }

    @Test
    void roomAndEveryScheduleResourceMustBelongToTheSamePracticeAndLocation() {
        Practice first = practice("praxis.first");
        Practice second = practice("praxis.second");
        PracticeLocation firstLocation = location(first, "Mitte");
        PracticeLocation secondLocation = location(second, "Kreuzberg");
        PracticeDoctor foreignDoctor = new PracticeDoctor(second, "Dr. Fremd");

        assertThatThrownBy(() -> new PracticeRoom(first, secondLocation, "Raum X"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("same practice");

        PracticeRoom firstRoom = new PracticeRoom(first, firstLocation, "Raum 1");
        PracticeAppointment appointment = new PracticeAppointment(
                first, firstLocation, null, firstRoom, "PAT-1",
                Specialty.DERMATOLOGY, AppointmentType.CONSULTATION,
                LocalDateTime.of(2026, 12, 7, 9, 0), 20, CREATED_AT);

        assertThatThrownBy(() -> appointment.assignResources(
                firstLocation, foreignDoctor, firstRoom))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("doctor");

        PracticeLocation anotherFirstLocation = location(first, "West");
        assertThatThrownBy(() -> appointment.assignResources(
                anotherFirstLocation, null, firstRoom))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("selected location");
    }

    @Test
    void aRoomSuppliesItsLocationAndLegacyConstructorsRemainUnassigned() {
        Practice practice = practice("praxis.legacy");
        PracticeLocation location = location(practice, "Nord");
        PracticeRoom room = new PracticeRoom(practice, location, "Raum 3");
        PracticeAppointment assigned = new PracticeAppointment(
                practice, null, null, room, "PAT-2",
                Specialty.GENERAL_MEDICINE, AppointmentType.CHECKUP,
                LocalDateTime.of(2026, 12, 8, 10, 0), 30, CREATED_AT);
        PracticeAppointment legacy = new PracticeAppointment(
                practice, "PAT-3", Specialty.GENERAL_MEDICINE, AppointmentType.CHECKUP,
                LocalDateTime.of(2026, 12, 8, 11, 0), 30, CREATED_AT);

        assertThat(assigned.getLocation()).isSameAs(location);
        assertThat(assigned.getRoom()).isSameAs(room);
        assertThat(legacy.getLocation()).isNull();
        assertThat(legacy.getDoctor()).isNull();
        assertThat(legacy.getRoom()).isNull();
    }

    private static Practice practice(String username) {
        return new Practice(username, "Praxis " + username, "Testweg 1", "10115", "Berlin",
                "+49 30 000000", 52.52, 13.4);
    }

    private static PracticeLocation location(Practice practice, String name) {
        return new PracticeLocation(
                practice, name, "Testweg 1", "10115", "Berlin", 52.52, 13.4, false);
    }
}

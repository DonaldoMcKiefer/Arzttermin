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

class RecurringSlotQuotaTest {

    private static final Instant CREATED_AT = Instant.parse("2026-11-30T12:00:00Z");

    @Test
    void createsActiveQuotaAndTracksGenerationResult() {
        RecurringSlotQuota quota = quota(
                LocalTime.of(9, 30),
                20,
                3,
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2027, 3, 1));

        assertThat(quota.getStatus()).isEqualTo(RecurringSlotQuotaStatus.ACTIVE);
        assertThat(quota.getAcceptedBillingTypes())
                .containsExactlyInAnyOrder(BillingType.STATUTORY, BillingType.PRIVATE);
        assertThatThrownBy(() -> quota.getAcceptedBillingTypes().add(BillingType.SELF_PAY))
                .isInstanceOf(UnsupportedOperationException.class);

        quota.markGenerated(27, 4);

        assertThat(quota.getGeneratedSlotCount()).isEqualTo(27);
        assertThat(quota.getSkippedSlotCount()).isEqualTo(4);

        quota.cancel();
        quota.cancel();

        assertThat(quota.getStatus()).isEqualTo(RecurringSlotQuotaStatus.CANCELLED);
    }

    @Test
    void rejectsValidityLongerThanThreeMonths() {
        assertThatThrownBy(() -> quota(
                LocalTime.of(9, 30),
                20,
                3,
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2027, 3, 2)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("three months");
    }

    @Test
    void rejectsSlotBlockCrossingMidnight() {
        assertThatThrownBy(() -> quota(
                LocalTime.of(23, 30),
                20,
                2,
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2027, 1, 1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("same day");
    }

    @Test
    void rejectsInvalidCounters() {
        RecurringSlotQuota quota = quota(
                LocalTime.of(9, 30),
                20,
                3,
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2027, 1, 1));

        assertThatThrownBy(() -> quota.markGenerated(-1, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must not be negative");
        assertThatThrownBy(() -> quota.markGenerated(0, -1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must not be negative");
    }

    @Test
    void createsAppointmentSlotFromQuotaWithoutChangingExistingConstructorContract() {
        RecurringSlotQuota quota = quota(
                LocalTime.of(9, 30),
                20,
                3,
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2027, 1, 1));
        LocalDateTime startAt = LocalDateTime.of(2026, 12, 7, 9, 30);
        Instant slotCreatedAt = CREATED_AT.plusSeconds(60);

        AppointmentSlot slot = AppointmentSlot.fromRecurringQuota(
                quota,
                startAt,
                "quota:test:2026-12-07T09:30",
                slotCreatedAt);

        assertThat(slot.getRecurringQuota()).isSameAs(quota);
        assertThat(slot.getPractice()).isSameAs(quota.getPractice());
        assertThat(slot.getSpecialty()).isEqualTo(quota.getSpecialty());
        assertThat(slot.getAppointmentType()).isEqualTo(quota.getAppointmentType());
        assertThat(slot.getStartAt()).isEqualTo(startAt);
        assertThat(slot.getDurationMinutes()).isEqualTo(quota.getDurationMinutes());
        assertThat(slot.getAcceptedBillingTypes()).containsExactlyInAnyOrderElementsOf(
                quota.getAcceptedBillingTypes());
        assertThat(slot.isAcceptsNewPatients()).isTrue();
        assertThat(slot.getCalendarSource()).isEqualTo(CalendarSource.LOCAL_DEMO);
        assertThat(slot.getTreatmentCostInformation()).isEqualTo("Kassenleistung");
        assertThat(slot.getCreatedAt()).isEqualTo(slotCreatedAt);
        assertThat(slot.getStatus()).isEqualTo(SlotStatus.AVAILABLE);
    }

    @Test
    void unsuccessfulOfferFromCancelledQuotaDoesNotBecomeAvailableAgain() {
        RecurringSlotQuota quota = quota(
                LocalTime.of(9, 30),
                20,
                3,
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2027, 1, 1));
        AppointmentSlot slot = AppointmentSlot.fromRecurringQuota(
                quota,
                LocalDateTime.of(2026, 12, 7, 9, 30),
                "quota:test:cancelled-offer",
                CREATED_AT);
        slot.markOffered();

        quota.cancel();
        slot.releaseAfterUnsuccessfulOffer();

        assertThat(slot.getStatus()).isEqualTo(SlotStatus.CANCELLED);
    }

    private static RecurringSlotQuota quota(
            LocalTime firstStartTime,
            int durationMinutes,
            int slotsPerOccurrence,
            LocalDate validFrom,
            LocalDate validUntil) {
        return new RecurringSlotQuota(
                practice(),
                UUID.fromString("bd84cf4d-f98f-4d4d-a843-12f3f616e528"),
                Specialty.GENERAL_MEDICINE,
                AppointmentType.CONSULTATION,
                DayOfWeek.MONDAY,
                firstStartTime,
                durationMinutes,
                slotsPerOccurrence,
                validFrom,
                validUntil,
                Set.of(BillingType.STATUTORY, BillingType.PRIVATE),
                true,
                " Kassenleistung ",
                CREATED_AT);
    }

    private static Practice practice() {
        return new Practice(
                "praxis-test",
                "Praxis Test",
                "Testweg 1",
                "8000",
                "Zürich",
                "+41 44 000 00 00",
                47.3769,
                8.5417);
    }
}

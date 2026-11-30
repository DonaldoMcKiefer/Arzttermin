package com.kiefer.arzttermin.service.dto;

import com.kiefer.arzttermin.domain.AppointmentType;
import com.kiefer.arzttermin.domain.BillingType;
import com.kiefer.arzttermin.domain.Specialty;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RecurringSlotQuotaCommandTest {

    @Test
    void acceptsTheExactThreeMonthBoundaryAndNormalizesMutableInput() {
        LocalDate validFrom = LocalDate.of(2026, 12, 1);
        HashSet<BillingType> billing = new HashSet<>(Set.of(BillingType.STATUTORY));

        RecurringSlotQuotaCommand command = command(
                LocalTime.of(22, 0, 42, 123), 60, 2,
                validFrom, validFrom.plusMonths(3), billing, "  Standardhinweis  ");
        billing.add(BillingType.PRIVATE);

        assertThat(command.acceptedBillingTypes()).containsExactly(BillingType.STATUTORY);
        assertThat(command.treatmentCostInformation()).isEqualTo("Standardhinweis");
        assertThat(command.firstStartTime()).isEqualTo(LocalTime.of(22, 0));
        assertThat(command.validUntil()).isEqualTo(LocalDate.of(2027, 3, 1));
    }

    @Test
    void rejectsInvalidDatesAndAWindowLongerThanThreeMonths() {
        LocalDate start = LocalDate.of(2026, 12, 1);

        assertThatThrownBy(() -> command(
                LocalTime.of(9, 0), 20, 4,
                start, start.minusDays(1), Set.of(BillingType.STATUTORY), ""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Enddatum");
        assertThatThrownBy(() -> command(
                LocalTime.of(9, 0), 20, 4,
                start, start.plusMonths(3).plusDays(1), Set.of(BillingType.STATUTORY), ""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("drei Monate");
    }

    @Test
    void rejectsInvalidCapacityDurationAndDayOverflow() {
        LocalDate start = LocalDate.of(2026, 12, 1);

        assertThatThrownBy(() -> command(
                LocalTime.of(9, 0), 4, 1,
                start, start.plusWeeks(1), Set.of(BillingType.STATUTORY), ""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Dauer");
        assertThatThrownBy(() -> command(
                LocalTime.of(9, 0), 20, 21,
                start, start.plusWeeks(1), Set.of(BillingType.STATUTORY), ""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Kontingent");
        assertThatThrownBy(() -> command(
                LocalTime.of(23, 30), 20, 2,
                start, start.plusWeeks(1), Set.of(BillingType.STATUTORY), ""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Mitternacht");
    }

    @Test
    void rejectsMissingBillingAndOversizedCostInformation() {
        LocalDate start = LocalDate.of(2026, 12, 1);

        assertThatThrownBy(() -> command(
                LocalTime.of(9, 0), 20, 4,
                start, start.plusWeeks(1), Set.of(), ""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Abrechnungsart");
        assertThatThrownBy(() -> command(
                LocalTime.of(9, 0), 20, 4,
                start, start.plusWeeks(1), Set.of(BillingType.STATUTORY), "x".repeat(301)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("300");
    }

    @Test
    void resultRecordsRejectNegativeCounts() {
        UUID id = UUID.randomUUID();

        assertThatThrownBy(() -> new RecurringSlotQuotaReceipt(id, -1, 0, false))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DeactivateRecurringSlotQuotaResult(id, 0, -1, false))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void conflictDecisionCopiesSlotIdsAndRequiresAnExplicitReplacementTarget() {
        LocalDateTime recurringStartsAt = LocalDateTime.of(2026, 12, 7, 9, 0);
        UUID slotId = UUID.randomUUID();
        HashSet<UUID> mutableSlotIds = new HashSet<>(Set.of(slotId));

        RecurringSlotConflictDecision decision = new RecurringSlotConflictDecision(
                recurringStartsAt,
                RecurringSlotConflictResolution.CANCEL_SINGLE_SLOTS,
                mutableSlotIds);
        mutableSlotIds.clear();

        assertThat(decision.expectedDeletableSlotIds()).containsExactly(slotId);
        assertThatThrownBy(() -> new RecurringSlotConflictDecision(
                recurringStartsAt,
                RecurringSlotConflictResolution.CANCEL_SINGLE_SLOTS,
                Set.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("requires at least one");
        assertThat(new RecurringSlotConflictDecision(
                recurringStartsAt,
                RecurringSlotConflictResolution.SKIP_RECURRING,
                Set.of()).expectedDeletableSlotIds()).isEmpty();
    }

    private RecurringSlotQuotaCommand command(
            LocalTime startTime,
            int durationMinutes,
            int slots,
            LocalDate validFrom,
            LocalDate validUntil,
            Set<BillingType> billing,
            String costInformation) {
        return new RecurringSlotQuotaCommand(
                UUID.randomUUID(),
                Specialty.DERMATOLOGY,
                AppointmentType.SKIN_CANCER_SCREENING,
                DayOfWeek.MONDAY,
                startTime,
                durationMinutes,
                slots,
                validFrom,
                validUntil,
                billing,
                true,
                costInformation);
    }
}

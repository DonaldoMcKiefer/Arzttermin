package com.kiefer.arzttermin.service.dto;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public record RecurringSlotConflictDecision(
        LocalDateTime recurringStartsAt,
        RecurringSlotConflictResolution resolution,
        Set<UUID> expectedDeletableSlotIds
) {
    public RecurringSlotConflictDecision {
        Objects.requireNonNull(recurringStartsAt, "recurringStartsAt");
        Objects.requireNonNull(resolution, "resolution");
        expectedDeletableSlotIds = Set.copyOf(Objects.requireNonNull(
                expectedDeletableSlotIds, "expectedDeletableSlotIds"));
        if (resolution == RecurringSlotConflictResolution.CANCEL_SINGLE_SLOTS
                && expectedDeletableSlotIds.isEmpty()) {
            throw new IllegalArgumentException(
                    "CANCEL_SINGLE_SLOTS requires at least one expected slot id");
        }
    }
}

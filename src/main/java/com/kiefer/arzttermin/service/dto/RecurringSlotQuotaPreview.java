package com.kiefer.arzttermin.service.dto;

import java.util.List;
import java.util.Objects;

public record RecurringSlotQuotaPreview(
        int candidateCount,
        List<RecurringSlotConflictView> conflicts
) {
    public RecurringSlotQuotaPreview {
        if (candidateCount < 0) {
            throw new IllegalArgumentException("candidateCount must not be negative");
        }
        conflicts = List.copyOf(Objects.requireNonNull(conflicts, "conflicts"));
        if (conflicts.size() > candidateCount) {
            throw new IllegalArgumentException("conflicts must not exceed candidateCount");
        }
    }
}

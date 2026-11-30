package com.kiefer.arzttermin.service.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

public record RecurringSlotConflictView(
        LocalDateTime recurringStartsAt,
        int recurringDurationMinutes,
        List<RecurringSlotConflictItemView> existingConflicts,
        boolean replacementAllowed
) {
    public RecurringSlotConflictView {
        Objects.requireNonNull(recurringStartsAt, "recurringStartsAt");
        if (recurringDurationMinutes <= 0) {
            throw new IllegalArgumentException("recurringDurationMinutes must be positive");
        }
        existingConflicts = List.copyOf(Objects.requireNonNull(existingConflicts, "existingConflicts"));
        if (existingConflicts.isEmpty()) {
            throw new IllegalArgumentException("existingConflicts must not be empty");
        }
    }
}

package com.kiefer.arzttermin.service.dto;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

public record RecurringSlotConflictItemView(
        UUID id,
        RecurringSlotConflictKind kind,
        LocalDateTime startsAt,
        int durationMinutes,
        String patientReference,
        boolean deletable
) {
    public RecurringSlotConflictItemView {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(startsAt, "startsAt");
        if (durationMinutes <= 0) {
            throw new IllegalArgumentException("durationMinutes must be positive");
        }
        patientReference = patientReference == null ? "" : patientReference.strip();
    }
}

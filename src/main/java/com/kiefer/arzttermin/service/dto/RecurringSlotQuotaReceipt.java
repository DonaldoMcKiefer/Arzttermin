package com.kiefer.arzttermin.service.dto;

import java.util.Objects;
import java.util.UUID;

public record RecurringSlotQuotaReceipt(
        UUID quotaId,
        int generatedSlots,
        int skippedConflicts,
        boolean alreadyExisted
) {
    public RecurringSlotQuotaReceipt {
        Objects.requireNonNull(quotaId, "quotaId");
        if (generatedSlots < 0 || skippedConflicts < 0) {
            throw new IllegalArgumentException("Slot counts must not be negative");
        }
    }
}

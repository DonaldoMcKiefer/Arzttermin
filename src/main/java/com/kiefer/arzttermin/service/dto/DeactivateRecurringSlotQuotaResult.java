package com.kiefer.arzttermin.service.dto;

import java.util.Objects;
import java.util.UUID;

public record DeactivateRecurringSlotQuotaResult(
        UUID quotaId,
        int cancelledAvailableSlots,
        int preservedOfferedOrBookedSlots,
        boolean alreadyCancelled
) {
    public DeactivateRecurringSlotQuotaResult {
        Objects.requireNonNull(quotaId, "quotaId");
        if (cancelledAvailableSlots < 0 || preservedOfferedOrBookedSlots < 0) {
            throw new IllegalArgumentException("Slot counts must not be negative");
        }
    }
}

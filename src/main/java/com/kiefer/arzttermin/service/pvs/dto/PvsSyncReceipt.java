package com.kiefer.arzttermin.service.pvs.dto;

import com.kiefer.arzttermin.domain.PvsIntegrationMode;
import com.kiefer.arzttermin.domain.PvsProvider;
import com.kiefer.arzttermin.domain.PvsSyncRunStatus;
import com.kiefer.arzttermin.domain.PvsSyncTrigger;

import java.time.Instant;
import java.util.UUID;

public record PvsSyncReceipt(
        UUID runId,
        UUID integrationId,
        PvsProvider provider,
        PvsIntegrationMode mode,
        PvsSyncRunStatus status,
        PvsSyncTrigger trigger,
        Instant windowFrom,
        Instant windowUntil,
        int discoveredCount,
        int importedCount,
        int updatedCount,
        int skippedCount,
        int conflictCount,
        String message,
        Instant startedAt,
        Instant completedAt) {

    public PvsSyncReceipt(
            UUID runId,
            UUID integrationId,
            PvsProvider provider,
            PvsIntegrationMode mode,
            PvsSyncRunStatus status,
            PvsSyncTrigger trigger,
            Instant windowFrom,
            Instant windowUntil,
            int discoveredCount,
            int importedCount,
            int updatedCount,
            int skippedCount,
            String message,
            Instant startedAt,
            Instant completedAt) {
        this(runId, integrationId, provider, mode, status, trigger,
                windowFrom, windowUntil, discoveredCount, importedCount,
                updatedCount, skippedCount, 0, message, startedAt, completedAt);
    }
}

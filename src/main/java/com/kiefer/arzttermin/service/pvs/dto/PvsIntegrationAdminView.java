package com.kiefer.arzttermin.service.pvs.dto;

import com.kiefer.arzttermin.domain.PvsIntegrationMode;
import com.kiefer.arzttermin.domain.PvsIntegrationStatus;
import com.kiefer.arzttermin.domain.PvsProvider;
import com.kiefer.arzttermin.domain.PvsSyncRunStatus;

import java.time.Instant;
import java.util.UUID;

public record PvsIntegrationAdminView(
        UUID id,
        UUID practiceId,
        String practiceUsername,
        String practiceName,
        PvsProvider provider,
        PvsIntegrationStatus status,
        PvsIntegrationMode mode,
        String externalPracticeReference,
        String requestedBy,
        Instant requestedAt,
        String activatedBy,
        Instant activatedAt,
        Instant lastSyncAt,
        PvsSyncRunStatus lastSyncStatus,
        String lastSyncMessage,
        boolean canActivate,
        boolean canSynchronize,
        boolean canSwitchToLive) {

    public PvsIntegrationAdminView(
            UUID id,
            UUID practiceId,
            String practiceUsername,
            String practiceName,
            PvsProvider provider,
            PvsIntegrationStatus status,
            PvsIntegrationMode mode,
            String externalPracticeReference,
            String requestedBy,
            Instant requestedAt,
            String activatedBy,
            Instant activatedAt,
            Instant lastSyncAt,
            PvsSyncRunStatus lastSyncStatus,
            String lastSyncMessage,
            boolean canActivate,
            boolean canSynchronize) {
        this(id, practiceId, practiceUsername, practiceName, provider, status, mode,
                externalPracticeReference, requestedBy, requestedAt, activatedBy, activatedAt,
                lastSyncAt, lastSyncStatus, lastSyncMessage, canActivate, canSynchronize, false);
    }
}

package com.kiefer.arzttermin.service.pvs.dto;

import com.kiefer.arzttermin.domain.PvsIntegrationMode;
import com.kiefer.arzttermin.domain.PvsIntegrationStatus;
import com.kiefer.arzttermin.domain.PvsProvider;
import com.kiefer.arzttermin.domain.PvsSyncRunStatus;

import java.time.Instant;
import java.util.UUID;

public record PvsIntegrationView(
        UUID id,
        PvsProvider provider,
        PvsIntegrationStatus status,
        PvsIntegrationMode mode,
        Instant requestedAt,
        Instant activatedAt,
        Instant lastSyncAt,
        PvsSyncRunStatus lastSyncStatus,
        String lastSyncMessage,
        boolean canRequestActivation,
        boolean canSynchronize) {
}

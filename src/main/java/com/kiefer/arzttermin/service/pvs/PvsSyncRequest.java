package com.kiefer.arzttermin.service.pvs;

import com.kiefer.arzttermin.domain.PvsIntegrationMode;
import com.kiefer.arzttermin.domain.PvsProvider;
import com.kiefer.arzttermin.domain.PvsSyncTrigger;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record PvsSyncRequest(
        UUID integrationId,
        UUID practiceId,
        String practiceUsername,
        String externalPracticeReference,
        PvsProvider provider,
        PvsIntegrationMode mode,
        PvsSyncTrigger trigger,
        Instant fromInclusive,
        Instant untilExclusive,
        Duration timeout) {

    public PvsSyncRequest {
        Objects.requireNonNull(integrationId, "integrationId");
        Objects.requireNonNull(practiceId, "practiceId");
        practiceUsername = requireText(practiceUsername, "practiceUsername");
        externalPracticeReference = normalizeOptional(externalPracticeReference);
        Objects.requireNonNull(provider, "provider");
        Objects.requireNonNull(mode, "mode");
        Objects.requireNonNull(trigger, "trigger");
        Objects.requireNonNull(fromInclusive, "fromInclusive");
        Objects.requireNonNull(untilExclusive, "untilExclusive");
        Objects.requireNonNull(timeout, "timeout");
        if (!untilExclusive.isAfter(fromInclusive)) {
            throw new IllegalArgumentException("untilExclusive must be after fromInclusive");
        }
        if (timeout.isNegative() || timeout.isZero() || timeout.compareTo(Duration.ofMinutes(5)) > 0) {
            throw new IllegalArgumentException("timeout must be between 1 nanosecond and 5 minutes");
        }
    }

    public PvsSyncRequest(
            UUID integrationId,
            UUID practiceId,
            String practiceUsername,
            String externalPracticeReference,
            PvsProvider provider,
            PvsIntegrationMode mode,
            PvsSyncTrigger trigger,
            Instant fromInclusive,
            Instant untilExclusive) {
        this(integrationId, practiceId, practiceUsername, externalPracticeReference,
                provider, mode, trigger, fromInclusive, untilExclusive, Duration.ofSeconds(30));
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value.trim();
    }

    private static String normalizeOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
